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

package dev.plejman.keeptix

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import dev.plejman.keeptix.lock.LockGate
import dev.plejman.keeptix.ui.CodeScreen
import dev.plejman.keeptix.ui.EntryScreen
import dev.plejman.keeptix.ui.UpcomingScreen

/** FragmentActivity: BiometricPrompt needs it. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Every Keeptix screen shows personal data: block screenshots and the recents
        // thumbnail for the whole activity (PRD story 17).
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val app = application as KeeptixApp
        val vault = app.vault

        setContent {
            val context = LocalContext.current
            val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = colors) {
                LockGate(app.lockSession, this) {
                    // Screen state: null = list, -1 = new entry, otherwise the reservation id on the code screen.
                    var screen by rememberSaveable { mutableStateOf<Long?>(null) }
                    BackHandler(enabled = screen != null) { screen = null }
                    when (val current = screen) {
                        null -> UpcomingScreen(
                            vault,
                            rootWarning = app.likelyRooted,
                            onOpen = { screen = it },
                            onAdd = { screen = NEW_ENTRY },
                        )
                        NEW_ENTRY -> EntryScreen(vault, onDone = { screen = null })
                        else -> CodeScreen(vault, current, onClose = { screen = null })
                    }
                }
            }
        }
    }

    private companion object {
        const val NEW_ENTRY = -1L
    }
}
