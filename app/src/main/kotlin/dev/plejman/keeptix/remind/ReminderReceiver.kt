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
package dev.plejman.keeptix.remind

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.plejman.keeptix.retention.Retention
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-checks reminders on the alarm and after events that drop or shift alarms (boot, app update,
 * clock or time-zone change). Exported only for those system broadcasts, which other apps cannot
 * send; a forged intent could at most trigger a harmless re-check.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (intent.action == ACTION_DAILY) {
                    Retention.run(context)
                } else {
                    Reminders.check(context)
                    // Alarms are lost on reboot and app update: re-arm the daily retention run too.
                    if (intent.action != ACTION_ALARM) Retention.scheduleDaily(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ALARM = "dev.plejman.keeptix.REMINDER_ALARM"
        const val ACTION_DAILY = "dev.plejman.keeptix.RETENTION_DAILY"
        private val HANDLED = setOf(
            ACTION_ALARM,
            ACTION_DAILY,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
