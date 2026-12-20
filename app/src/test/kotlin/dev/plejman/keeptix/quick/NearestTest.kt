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

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** PRD story 19: the tile opens the nearest event, the earliest-starting one that has not ended. */
class NearestTest {

    private val now = Instant.parse("2026-12-20T18:00:00Z")
    private var nextId = 1L

    private fun event(title: String, startsIn: Duration?, lasts: Duration? = Duration.ofHours(2), codes: Int = 1) = Reservation(
        id = nextId++,
        title = title,
        start = startsIn?.let(now::plus),
        end = startsIn?.let { s -> lasts?.let { now.plus(s).plus(it) } },
        venue = "",
        bookingNumber = "",
        codes = (1..codes).map { Code("$title-$it", CodeFormat.QR, "") },
        source = Source.MANUAL,
    )

    private fun nearestTitle(vararg events: Reservation) = nearest(events.toList(), now)?.title

    @Test fun `the soonest future event is nearest`() =
        assertEquals("Cinema", nearestTitle(event("Concert", Duration.ofDays(2)), event("Cinema", Duration.ofHours(3))))

    @Test fun `an event in progress beats a later one`() =
        assertEquals("Match", nearestTitle(event("Cinema", Duration.ofMinutes(30)), event("Match", Duration.ofMinutes(-60))))

    @Test fun `ended events are skipped`() =
        assertEquals("Cinema", nearestTitle(event("Yesterday", Duration.ofDays(-1)), event("Cinema", Duration.ofHours(1))))

    @Test fun `undated reservations are never nearest`() {
        assertNull(nearestTitle(event("Gym card", null)))
        assertEquals("Cinema", nearestTitle(event("Gym card", null), event("Cinema", Duration.ofDays(30))))
    }

    @Test fun `an event without an end stays nearest for three hours after it starts`() {
        assertEquals("Gig", nearestTitle(event("Gig", Duration.ofMinutes(-170), lasts = null), event("Later", Duration.ofDays(1))))
        assertEquals("Later", nearestTitle(event("Gig", Duration.ofMinutes(-190), lasts = null), event("Later", Duration.ofDays(1))))
    }

    @Test fun `a reservation with several codes counts once`() {
        val group = event("Four seats", Duration.ofHours(1), codes = 4)
        assertEquals(group, nearest(listOf(group, event("Later", Duration.ofDays(1))), now))
    }

    @Test fun `nothing upcoming gives no nearest event`() = assertNull(nearestTitle())
}
