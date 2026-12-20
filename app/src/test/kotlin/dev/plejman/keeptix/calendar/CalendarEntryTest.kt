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

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Instant
import java.time.temporal.ChronoUnit.HOURS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** PRD stories 23–25: a plain planning entry with title, time and place only. */
class CalendarEntryTest {

    private val start = Instant.parse("2026-12-25T10:30:00Z")
    private val cinema = Reservation(
        id = 7, title = "Dune: Part Three", start = start, end = start.plus(3, HOURS),
        venue = "Plevna Tampere", bookingNumber = "WX9QK47",
        codes = listOf(Code("SECRET-PAYLOAD-4711", CodeFormat.QR, "Rivi 11, Paikat 15-16")), source = Source.SHARED,
    )

    @Test fun `title, time and place are copied`() =
        assertEquals(
            CalendarEntry("Dune: Part Three", start, start.plus(3, HOURS), "Plevna Tampere"),
            calendarEntry(cinema),
        )

    @Test fun `no booking number, code or seat reaches the calendar`() {
        val text = calendarEntry(cinema).toString()
        for (secret in listOf("WX9QK47", "SECRET-PAYLOAD-4711", "Rivi 11")) assertFalse(secret, secret in text)
    }

    @Test fun `without an end the entry lasts the usual grace`() =
        assertEquals(start.plus(3, HOURS), calendarEntry(cinema.copy(end = null))?.end)

    @Test fun `an undated reservation has no calendar entry`() = assertNull(calendarEntry(cinema.copy(start = null)))
}
