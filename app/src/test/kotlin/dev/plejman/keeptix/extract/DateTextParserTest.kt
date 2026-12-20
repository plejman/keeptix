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
package dev.plejman.keeptix.extract

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** PRD story 6: dates in EN, FI and PL; ambiguous numeric dates are European and flagged. */
class DateTextParserTest {

    private val parser = DateTextParser(today = LocalDate.of(2026, 12, 20))

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = LocalDateTime.of(y, m, d, h, min)

    private fun check(text: String, start: LocalDateTime, end: LocalDateTime? = null, certain: Boolean = true) =
        assertEquals(text, ParsedWhen(start, end, certain), parser.parse(text))

    @Test fun `numeric dates`() {
        check("24.12.2026 19:30", at(2026, 12, 24, 19, 30))
        check("24.12.26 klo 19.30", at(2026, 12, 24, 19, 30))
        check("2026-12-24 19:30", at(2026, 12, 24, 19, 30))
        check("Date: 24/12/2026 Time: 19:30", at(2026, 12, 24, 19, 30))
        check("12/24/2026 7:30 PM", at(2026, 12, 24, 19, 30))
    }

    @Test fun `ambiguous numeric date is read day-first and flagged`() =
        check("03/04/2027 18:00", at(2027, 4, 3, 18, 0), certain = false)

    @Test fun `dotted dates are always day-first, never ambiguous`() =
        check("03.04.2027 18:00", at(2027, 4, 3, 18, 0))

    @Test fun `missing year means the next such day`() {
        check("ti 24.12. klo 19.30", at(2026, 12, 24, 19, 30))
        check("la 3.1. klo 14.00", at(2027, 1, 3, 14, 0))
    }

    @Test fun `English month names`() {
        check("Thursday 24 December 2026, 7:30 pm", at(2026, 12, 24, 19, 30))
        check("Dec 24, 2026 19:30", at(2026, 12, 24, 19, 30))
        check("Sat, Jan 9 at 12:15 AM", at(2027, 1, 9, 0, 15))
    }

    @Test fun `Finnish month names`() {
        check("torstai 24. joulukuuta 2026 klo 19.30", at(2026, 12, 24, 19, 30))
        check("24. tammikuuta klo 18", at(2027, 1, 24, 18, 0))
    }

    @Test fun `Polish month names`() {
        check("czwartek, 24 grudnia 2026, godz. 19:30", at(2026, 12, 24, 19, 30))
        check("3 stycznia 2027 o 14:00", at(2027, 1, 3, 14, 0))
        check("24 gru 2026 19:30", at(2026, 12, 24, 19, 30))
    }

    @Test fun `time ranges give an end`() {
        check("24.12.2026 19:30–22:10", at(2026, 12, 24, 19, 30), end = at(2026, 12, 24, 22, 10))
        check("24.12.2026 klo 19.30-21.45", at(2026, 12, 24, 19, 30), end = at(2026, 12, 24, 21, 45))
        check("31.12.2026 22:00 - 01:30", at(2026, 12, 31, 22, 0), end = at(2027, 1, 1, 1, 30))
    }

    @Test fun `time on the next line belongs to the date`() =
        check("Näytös 24.12.2026\nklo 19.30\nSali 7", at(2026, 12, 24, 19, 30))

    @Test fun `purchase dates are skipped in favour of the event date`() =
        check("Ostettu 20.12.2026 10:12\nNäytös 24.12.2026 19:30", at(2026, 12, 24, 19, 30))

    @Test fun `two different event dates make the result uncertain`() =
        check("24.12.2026 19:30\n26.12.2026 15:00", at(2026, 12, 24, 19, 30), certain = false)

    @Test fun `a date without a time is midnight and uncertain`() =
        check("Valid until 31.12.2026", at(2026, 12, 31, 0, 0), certain = false)

    @Test fun `text without a date yields nothing`() {
        assertNull(parser.parse("Booking FK-889123, Seat 12, Row 4"))
        assertNull(parser.parse("Price 12.50 €, 2 x 6.25"))
    }
}
