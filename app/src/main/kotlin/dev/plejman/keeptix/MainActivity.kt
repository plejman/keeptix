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

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.plejman.keeptix.lock.LockGate
import dev.plejman.keeptix.remind.ReminderSettings
import dev.plejman.keeptix.remind.Reminders
import dev.plejman.keeptix.retention.RetentionSettings
import dev.plejman.keeptix.ui.ArchiveScreen
import dev.plejman.keeptix.ui.CodeScreen
import dev.plejman.keeptix.ui.EntryScreen
import dev.plejman.keeptix.ui.KeeptixTheme
import dev.plejman.keeptix.ui.SettingsScreen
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
        val reminderSettings = ReminderSettings(this)
        val retentionSettings = RetentionSettings(this)
        app.recheckReminders()
        app.runRetention()

        setContent {
            KeeptixTheme {
                LockGate(app.lockSession, this) {
                    // Screen state: null = list, NEW_ENTRY / SETTINGS, otherwise the reservation id on the code screen.
                    var screen by rememberSaveable { mutableStateOf<Long?>(null) }
                    // A code opened from Archive goes back to Archive.
                    var fromArchive by rememberSaveable { mutableStateOf(false) }
                    val back = { screen = if (fromArchive && (screen ?: 0) > 0) ARCHIVE else null; if (screen == null) fromArchive = false }
                    BackHandler(enabled = screen != null) { back() }
                    val policy = remember(screen) { retentionSettings.policy() }
                    when (val current = screen) {
                        null -> UpcomingScreen(
                            vault,
                            rootWarning = app.likelyRooted,
                            onOpen = { screen = it },
                            onAdd = { screen = NEW_ENTRY },
                            onSettings = { screen = SETTINGS },
                            onArchive = { screen = ARCHIVE; fromArchive = true },
                            policy = policy,
                            banner = { NotificationBanner(reminderSettings) },
                        )
                        NEW_ENTRY -> EntryScreen(vault, onDone = { screen = null })
                        SETTINGS -> SettingsScreen(
                            reminderSettings, retentionSettings, vault,
                            onChanged = app::recheckReminders, onRetentionChanged = app::runRetention, onClose = { screen = null },
                        )
                        ARCHIVE -> ArchiveScreen(
                            vault, policy, retentionSettings.wipeAfterDays,
                            onOpen = { screen = it }, onClose = { fromArchive = false; screen = null },
                        )
                        else -> CodeScreen(vault, current, onClose = back)
                    }
                }
            }
        }
    }

    /** Asks for the notification permission only while reminders are on and it is missing. */
    @Composable
    private fun NotificationBanner(settings: ReminderSettings) {
        var granted by remember { mutableStateOf(Reminders.canNotify(this)) }
        var refused by rememberSaveable { mutableStateOf(false) }
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            granted = ok
            refused = !ok
            if (ok) (application as KeeptixApp).recheckReminders()
        }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        DisposableEffect(lifecycle) {
            // Coming back from system settings: the user may have allowed notifications there.
            val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) granted = Reminders.canNotify(this@MainActivity) }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        if (granted || settings.lead == null) return
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Allow notifications for event reminders", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
            TextButton(onClick = {
                if (refused) {
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                } else {
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }) { Text("Allow") }
        }
    }

    private companion object {
        const val NEW_ENTRY = -1L
        const val SETTINGS = -2L
        const val ARCHIVE = -3L
    }
}
