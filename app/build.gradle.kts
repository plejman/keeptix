/*
 * Copyright 2026 The Keeptix authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "dev.plejman.keeptix"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.plejman.keeptix"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    // Exported Room schemas let MigrationTestHelper build old database versions on the device.
    sourceSets.getByName("androidTest").assets.directories.add("$projectDir/schemas")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // JUnit Platform: Jazzer fuzz tests are JUnit 5; the JUnit 4 tests run on the vintage engine.
    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

kotlin {
    // Compiler and Android Lint run on this JDK, not the one that started Gradle.
    jvmToolchain(17)
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.compose.bom))
    // One coroutines version for app and tests: the test APK runs against the app's classes.
    implementation(platform(libs.kotlinx.coroutines.bom))
    androidTestImplementation(platform(libs.kotlinx.coroutines.bom))
    // Same for kotlinx-serialization: room-testing's json needs a core at least as new.
    implementation(platform(libs.kotlinx.serialization.bom))
    implementation(libs.kotlinx.serialization.json)
    androidTestImplementation(platform(libs.kotlinx.serialization.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.biometric)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher)
    // Argon2id for the backup passphrase (PRD: BackupCrypto); Android has no built-in Argon2.
    implementation(libs.bouncycastle.prov)

    implementation(libs.zxing.core)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.mlkit.text.recognition)

    testImplementation(libs.junit)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jazzer.junit)
    testRuntimeOnly(libs.junit.vintage.engine)
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.room.testing)
}

// Lock what ships and what tests run on: app/gradle.lockfile is the input for
// OSV-Scanner and makes dependency changes visible in review.
// Refresh with: ./gradlew :app:dependencies --write-locks
configurations.matching { it.name.endsWith("RuntimeClasspath") }.configureEach {
    resolutionStrategy.activateDependencyLocking()
}

// ---------------------------------------------------------------------------
// Security policy checks on the MERGED manifest (PRD story 43, MASVS evidence).
// Every permission must be on this allow-list; INTERNET never is.
// ---------------------------------------------------------------------------

val permissionAllowList = listOf(
    // Declared and used by androidx.core for non-exported dynamic receivers.
    "dev.plejman.keeptix.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
    // App lock (PRD story 27): BiometricPrompt. Normal permission, no data access.
    "android.permission.USE_BIOMETRIC",
    // Pre-event reminders (PRD story 21). Runtime permission; the user can refuse.
    "android.permission.POST_NOTIFICATIONS",
    // Re-arms the next reminder alarm after a reboot; reads nothing.
    "android.permission.RECEIVE_BOOT_COMPLETED",
)

/** Domains of <data-extraction-rules> that must all be excluded. */
val requiredBackupExcludes = listOf(
    "root", "file", "database", "sharedpref", "external",
    "device_root", "device_file", "device_database", "device_sharedpref",
)

abstract class VerifyManifestPolicy : DefaultTask() {
    @get:InputFile abstract val mergedManifest: RegularFileProperty
    @get:InputFile abstract val dataExtractionRules: RegularFileProperty
    @get:Input abstract val allowedPermissions: ListProperty<String>
    @get:Input abstract val backupDomains: ListProperty<String>
    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val androidNs = "http://schemas.android.com/apk/res/android"
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val problems = mutableListOf<String>()

        val manifest = factory.newDocumentBuilder().parse(mergedManifest.get().asFile).documentElement
        val permissionTags = listOf("uses-permission", "uses-permission-sdk-23")
        val requested = permissionTags.flatMap { tag ->
            val nodes = manifest.getElementsByTagName(tag)
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(androidNs, "name") }
        }
        if ("android.permission.INTERNET" in requested) {
            problems += "android.permission.INTERNET is requested: Keeptix must have no network access"
        }
        requested.filter { it !in allowedPermissions.get() && it != "android.permission.INTERNET" }
            .forEach { problems += "permission not on allow-list: $it" }

        val application = manifest.getElementsByTagName("application").item(0) as Element
        if (application.getAttributeNS(androidNs, "allowBackup") != "false") {
            problems += "android:allowBackup must be \"false\""
        }
        if (application.getAttributeNS(androidNs, "dataExtractionRules") != "@xml/data_extraction_rules") {
            problems += "android:dataExtractionRules must be @xml/data_extraction_rules"
        }

        val rules = factory.newDocumentBuilder().parse(dataExtractionRules.get().asFile).documentElement
        for (section in listOf("cloud-backup", "device-transfer")) {
            val node = rules.getElementsByTagName(section).item(0) as Element?
            if (node == null) {
                problems += "data extraction rules: <$section> missing"
                continue
            }
            if (node.getElementsByTagName("include").length > 0) {
                problems += "data extraction rules: <$section> must not <include> anything"
            }
            val excludes = node.getElementsByTagName("exclude")
            val excluded = (0 until excludes.length).map { excludes.item(it) as Element }
                .filter { it.getAttribute("path") == "." }
                .map { it.getAttribute("domain") }
            (backupDomains.get() - excluded.toSet()).forEach {
                problems += "data extraction rules: <$section> does not exclude domain '$it'"
            }
        }

        report.get().asFile.writeText(
            if (problems.isEmpty()) "OK\n" else problems.joinToString("\n", postfix = "\n"),
        )
        if (problems.isNotEmpty()) {
            throw GradleException("Manifest policy violated:\n - " + problems.joinToString("\n - "))
        }
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val verify = tasks.register<VerifyManifestPolicy>("verify${name}ManifestPolicy") {
            group = "verification"
            description = "Fails if the merged ${variant.name} manifest breaks the Keeptix permission/backup policy."
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            dataExtractionRules.set(layout.projectDirectory.file("src/main/res/xml/data_extraction_rules.xml"))
            allowedPermissions.set(permissionAllowList)
            backupDomains.set(requiredBackupExcludes)
            report.set(layout.buildDirectory.file("reports/manifest-policy/${variant.name}.txt"))
        }
        tasks.named("check") { dependsOn(verify) }
    }
}

// ---------------------------------------------------------------------------
// Apache 2.0 header policy: every Kotlin source and build script starts with it.
// ---------------------------------------------------------------------------

abstract class VerifyLicenseHeaders : DefaultTask() {
    @get:InputFiles abstract val sources: ConfigurableFileCollection
    @get:InputFile abstract val header: RegularFileProperty
    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val expected = header.get().asFile.readText().trim()
        val missing = sources.files.filter { !it.readText().trimStart().startsWith(expected) }.sorted()
        report.get().asFile.writeText(missing.joinToString("\n", postfix = "\n"))
        if (missing.isNotEmpty()) {
            throw GradleException("Missing Apache 2.0 header in:\n - " + missing.joinToString("\n - "))
        }
    }
}

val verifyLicenseHeaders = tasks.register<VerifyLicenseHeaders>("verifyLicenseHeaders") {
    group = "verification"
    description = "Fails if a Kotlin source or build script lacks the Apache 2.0 header."
    sources.from(
        fileTree("src") { include("**/*.kt", "**/*.kts") },
        rootProject.fileTree(rootDir) { include("*.kts", "app/*.kts") },
    )
    header.set(rootProject.layout.projectDirectory.file("config/license-header.txt"))
    report.set(layout.buildDirectory.file("reports/license-headers.txt"))
}
tasks.named("check") { dependsOn(verifyLicenseHeaders) }

/** Local CI: build both variants + unit tests + Android Lint + policy checks. */
tasks.register("ci") {
    group = "verification"
    description = "Local CI gate: assemble, unit tests, lint, manifest and license policy."
    dependsOn("assembleDebug", "assembleRelease", "check")
}
