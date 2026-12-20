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

import android.content.Intent
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

const val LOCK_SCREEN_TAG = "keeptix-lock-screen"
const val CONTENT_TAG = "keeptix-content"

private const val AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

/**
 * Central gate (PRD stories 27–28): [content] is composed only while [session] is
 * unlocked. Every activity hosts its UI inside this gate, so no entry point
 * (launcher, tile, notification, share sheet) can show data without unlocking.
 *
 * [recentDeviceUnlock] lets an entry point accept proof that the owner has just unlocked the
 * phone (see [RecentDeviceUnlock]); only the Quick Settings tile passes it.
 */
@Composable
fun LockGate(
    session: LockSession,
    activity: FragmentActivity,
    recentDeviceUnlock: () -> Boolean = { false },
    content: @Composable () -> Unit,
) {
    fun sessionCounts() = session.isUnlocked() || recentDeviceUnlock().also { if (it) session.onAuthenticated() }
    var unlocked by remember { mutableStateOf(sessionCounts()) }
    // Incremented on every start while locked: re-shows the prompt after the user leaves and returns.
    var promptRequest by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                unlocked = sessionCounts()
                if (!unlocked) promptRequest++
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    if (unlocked) {
        Box(Modifier.fillMaxSize().testTag(CONTENT_TAG)) { content() }
        return
    }

    val canAuthenticate = BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    val prompt = remember(activity) {
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    session.onAuthenticated()
                    unlocked = true
                }
            },
        )
    }
    val promptInfo = remember {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Keeptix")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
    }
    LaunchedEffect(promptRequest) {
        if (canAuthenticate && promptRequest > 0) prompt.authenticate(promptInfo)
    }

    LockScreen(
        canAuthenticate = canAuthenticate,
        onUnlock = { prompt.authenticate(promptInfo) },
        onOpenSecuritySettings = { activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) },
    )
}

@Composable
private fun LockScreen(canAuthenticate: Boolean, onUnlock: () -> Unit, onOpenSecuritySettings: () -> Unit) {
    Surface(Modifier.fillMaxSize().testTag(LOCK_SCREEN_TAG)) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Keeptix is locked", style = MaterialTheme.typography.headlineSmall)
                if (canAuthenticate) {
                    Button(onClick = onUnlock) { Text("Unlock") }
                } else {
                    Text(
                        "Set up a screen lock (PIN, pattern, password or fingerprint) to use Keeptix.",
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onOpenSecuritySettings) { Text("Open security settings") }
                }
            }
        }
    }
}
