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

import android.content.Context
import androidx.core.content.edit
import java.security.MessageDigest
import java.time.Duration

/**
 * Reminder preferences. Not personal data, except which reminders were shown: those keys
 * (reservation id + start time) are stored only as hashes, so the file reveals no event times.
 */
class ReminderSettings(context: Context) {

    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    /** Minutes before an event; 0 = reminders off. */
    var leadMinutes: Int
        get() = prefs.getInt(LEAD, DEFAULT_LEAD_MINUTES)
        set(value) = prefs.edit { putInt(LEAD, value) }

    val lead: Duration? get() = leadMinutes.takeIf { it > 0 }?.let { Duration.ofMinutes(it.toLong()) }

    /** Hashes of shown reminders; [keep] prunes those whose reservation or start no longer exists. */
    fun notified(): Set<String> = prefs.getStringSet(NOTIFIED, emptySet()).orEmpty()

    fun markNotified(keys: Collection<String>, keep: Collection<String>) {
        val stillValid = keep.map(::hash).toSet()
        prefs.edit { putStringSet(NOTIFIED, (notified() intersect stillValid) + keys.map(::hash)) }
    }

    fun hash(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        const val DEFAULT_LEAD_MINUTES = 30
        val LEAD_CHOICES = listOf(0, 15, 30, 60, 120)
        private const val LEAD = "leadMinutes"
        private const val NOTIFIED = "notified"
    }
}
