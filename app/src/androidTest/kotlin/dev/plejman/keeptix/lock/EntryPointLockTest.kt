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

package dev.plejman.keeptix.lock

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PRD story 28: no entry point bypasses the lock. Every activity (exported ones, and those
 * only the app itself starts, like the tile's), launched cold without authentication, must
 * show the lock screen and never app content.
 */
@RunWith(AndroidJUnit4::class)
class EntryPointLockTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    // Added only to debug builds by ui-tooling and ui-test-manifest; absent from the
    // release manifest, where MainActivity is the sole exported activity.
    private val debugOnlyTooling = setOf(
        "androidx.compose.ui.tooling.PreviewActivity",
        "androidx.activity.ComponentActivity",
    )

    @Test fun everyActivityShowsTheLockAndNoContent() {
        val activities = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong()))
            .activities.orEmpty()
            // Exported library activities would still be caught by the first clause; non-exported
            // library ones (e.g. Play services' GoogleApiActivity via ML Kit) show no app data.
            .filter { it.name !in debugOnlyTooling && (it.exported || it.name.startsWith(context.packageName)) }
        assertTrue("expected the main, share and tile activities", activities.size >= 3)

        for (activity in activities) {
            val intent = Intent().setComponent(ComponentName(context, activity.name))
            ActivityScenario.launch<android.app.Activity>(intent).use {
                compose.waitForIdle()
                compose.onNodeWithTag(LOCK_SCREEN_TAG).assertExists("${activity.name}: lock screen missing")
                compose.onNodeWithTag(CONTENT_TAG).assertDoesNotExist()
            }
        }
    }
}
