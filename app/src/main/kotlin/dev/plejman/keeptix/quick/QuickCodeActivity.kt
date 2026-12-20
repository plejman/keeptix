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
package dev.plejman.keeptix.quick

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import dev.plejman.keeptix.KeeptixApp
import dev.plejman.keeptix.lock.LockGate
import dev.plejman.keeptix.lock.RecentDeviceUnlock
import dev.plejman.keeptix.remind.Reminders
import dev.plejman.keeptix.ui.KeeptixTheme
import dev.plejman.keeptix.ui.QuickScreen

/**
 * The tile's and the reminder's screen (PRD stories 19, 21, 28). System UI unlocks the phone before opening it, so a
 * hardware-proven unlock in the last few seconds counts and the owner is asked only once;
 * otherwise the usual app lock applies. Nothing here leads into the rest of the app.
 */
class QuickCodeActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val app = application as KeeptixApp
        val openId = intent.getLongExtra(Reminders.EXTRA_OPEN_ID, -1L).takeIf { it > 0 }

        setContent {
            KeeptixTheme {
                LockGate(app.lockSession, this, recentDeviceUnlock = RecentDeviceUnlock::proven) {
                    QuickScreen(app.vault, selectId = openId)
                }
            }
        }
    }
}
