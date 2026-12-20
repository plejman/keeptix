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
package dev.plejman.keeptix.retention

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import dev.plejman.keeptix.KeeptixApp
import dev.plejman.keeptix.remind.ReminderReceiver
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first

/** Retention periods (PRD stories 31, 32), adjustable in Settings. */
class RetentionSettings(context: Context) {

    private val prefs = context.getSharedPreferences("retention", Context.MODE_PRIVATE)

    var archiveAfterHours: Int
        get() = prefs.getInt(ARCHIVE, 24)
        set(value) = prefs.edit { putInt(ARCHIVE, value) }

    var wipeAfterDays: Int
        get() = prefs.getInt(WIPE, 30)
        set(value) = prefs.edit { putInt(WIPE, value) }

    fun policy() = RetentionPolicy(Duration.ofHours(archiveAfterHours.toLong()), Duration.ofDays(wipeAfterDays.toLong()))

    companion object {
        val ARCHIVE_CHOICES = listOf(0, 24, 72)
        val WIPE_CHOICES = listOf(7, 30, 90, 365)
        private const val ARCHIVE = "archiveAfterHours"
        private const val WIPE = "wipeAfterDays"
    }
}

/**
 * Applies [RetentionPolicy]: wipes what is due. Runs when the app starts and once a day on an
 * inexact alarm (no WorkManager: it would add wake-lock, foreground-service and network-state
 * permissions to an app built without network access).
 */
object Retention {

    suspend fun run(context: Context, now: Instant = Instant.now()) {
        val app = context.applicationContext as KeeptixApp
        val policy = RetentionSettings(app).policy()
        policy.toWipe(app.vault.all().first(), now).forEach { app.vault.wipe(it.id, now) }
    }

    /** Idempotent: re-registering replaces the same daily alarm. */
    fun scheduleDaily(context: Context) {
        val intent = PendingIntent.getBroadcast(
            context, 1, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DAILY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        context.getSystemService(AlarmManager::class.java).setInexactRepeating(
            AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_HOUR, AlarmManager.INTERVAL_DAY, intent,
        )
    }
}
