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

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.plejman.keeptix.KeeptixApp
import dev.plejman.keeptix.R
import dev.plejman.keeptix.quick.QuickCodeActivity
import dev.plejman.keeptix.vault.Reservation
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Posts due reminders and sets one alarm for the next (PRD story 21). Called on every vault
 * change, on the alarm, after boot, time or time-zone changes and when settings change; each
 * call recomputes everything from the vault, so edits and deletes need no bookkeeping.
 */
object Reminders {

    const val EXTRA_OPEN_ID = "dev.plejman.keeptix.OPEN_ID"
    private const val CHANNEL = "reminders"
    private val lock = Mutex()

    suspend fun check(context: Context, now: Instant = Instant.now()) = lock.withLock {
        val app = context.applicationContext as KeeptixApp
        val settings = ReminderSettings(app)
        val plan = ReminderPlan(settings.lead)
        val upcoming = app.vault.upcoming(now).first()
        val notified = settings.notified()
        val seen = upcoming.map(plan::key).filter { settings.hash(it) in notified }.toSet()

        val due = plan.due(upcoming, seen, now)
        if (due.isNotEmpty() && canNotify(app)) {
            ensureChannel(app)
            val manager = app.getSystemService(NotificationManager::class.java)
            due.forEach { manager.notify(it.id.toInt(), notification(app, it)) }
        }
        // Marked even when notifications are blocked: a late permission must not replay old reminders.
        settings.markNotified(due.map(plan::key), keep = upcoming.map(plan::key))
        schedule(app, plan.next(upcoming, seen + due.map(plan::key), now))
    }

    fun canNotify(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Inexact but allowed while idle: no special permission; may fire a few minutes late in Doze. */
    private fun schedule(context: Context, at: Instant?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ALARM),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) alarms.cancel(intent) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)
    }

    private fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Event reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Title and time once unlocked; the lock screen gets the generic public version (story 22). */
    private fun notification(context: Context, r: Reservation): Notification {
        val open = PendingIntent.getActivity(
            context, r.id.toInt(),
            // The tile's screen with this reservation on top: not exported, so it may accept a
            // fresh device unlock (the lock screen asks first) without opening that to other apps.
            Intent(context, QuickCodeActivity::class.java)
                .putExtra(EXTRA_OPEN_ID, r.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val public = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_ticket)
            .setContentTitle("Keeptix")
            .setContentText("Upcoming event")
            .build()
        val time = r.start?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("HH:mm")).orEmpty()
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_ticket)
            .setContentTitle(r.title)
            .setContentText("Starts at $time · tap to show the code")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
    }
}
