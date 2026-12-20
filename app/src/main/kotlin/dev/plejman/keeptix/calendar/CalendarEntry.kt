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
package dev.plejman.keeptix.calendar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.effectiveEnd
import java.time.Instant

/**
 * What Keeptix hands to the calendar (PRD stories 23–25): title, time and place, nothing else.
 * No booking number, code, seat, name or link; the code is reached through the reminder or tile.
 */
data class CalendarEntry(val title: String, val start: Instant, val end: Instant, val location: String)

fun calendarEntry(r: Reservation): CalendarEntry? {
    val start = r.start ?: return null
    return CalendarEntry(r.title, start, r.effectiveEnd() ?: start, r.venue)
}

/**
 * Opens the user's calendar app with the entry prefilled; the user picks the calendar and saves
 * there. Keeptix holds no calendar permission, so later edits in Keeptix do not follow (by choice).
 */
fun addToCalendar(context: Context, entry: CalendarEntry) {
    val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, entry.title)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, entry.start.toEpochMilli())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, entry.end.toEpochMilli())
        .putExtra(CalendarContract.Events.EVENT_LOCATION, entry.location)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No calendar app found", Toast.LENGTH_SHORT).show()
    }
}
