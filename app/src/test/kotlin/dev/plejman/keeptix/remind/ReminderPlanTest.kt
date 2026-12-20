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

import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** PRD story 21: a notification shortly before each dated event, never twice, never late. */
class ReminderPlanTest {

    private val start = Instant.parse("2026-12-24T17:30:00Z")
    private val plan = ReminderPlan(lead = Duration.ofMinutes(30))

    private fun event(id: Long, at: Instant? = start) = Reservation(id, "Event $id", at, null, "", "", emptyList(), Source.MANUAL)

    private fun dueIds(now: Instant, vararg events: Reservation, notified: Set<String> = emptySet()) =
        plan.due(events.toList(), notified, now).map { it.id }

    @Test fun `an event is due from lead time before its start until it starts`() {
        assertEquals(emptyList<Long>(), dueIds(start.minusSeconds(31 * 60), event(1)))
        assertEquals(listOf(1L), dueIds(start.minusSeconds(30 * 60), event(1)))
        assertEquals(listOf(1L), dueIds(start.minusSeconds(60), event(1)))
        assertEquals("too late once started", emptyList<Long>(), dueIds(start, event(1)))
    }

    @Test fun `an event saved inside its lead time is due at once`() =
        assertEquals(listOf(1L), dueIds(start.minusSeconds(10 * 60), event(1)))

    @Test fun `a notified event is not due again`() {
        val notified = setOf(plan.key(event(1)))
        assertEquals(emptyList<Long>(), dueIds(start.minusSeconds(60), event(1), notified = notified))
    }

    @Test fun `moving an event's start makes it due again`() {
        val notified = setOf(plan.key(event(1)))
        val moved = event(1, start.plusSeconds(15 * 60))
        assertEquals(listOf(1L), dueIds(start.minusSeconds(60), moved, notified = notified))
    }

    @Test fun `undated reservations get no reminder`() =
        assertEquals(emptyList<Long>(), dueIds(start.minusSeconds(60), event(1, at = null)))

    @Test fun `next is the earliest pending reminder still ahead`() {
        val now = start.minus(Duration.ofDays(1))
        val later = event(2, start.plus(Duration.ofDays(2)))
        assertEquals(start.minusSeconds(30 * 60), plan.next(listOf(later, event(1)), emptySet(), now))
        assertEquals(
            "a notified event no longer sets the alarm",
            start.plus(Duration.ofDays(2)).minusSeconds(30 * 60),
            plan.next(listOf(later, event(1)), setOf(plan.key(event(1))), now),
        )
    }

    @Test fun `next ignores events already started or due`() {
        val now = start.minusSeconds(60)
        assertNull("event 1 is due now, not later", plan.next(listOf(event(1)), emptySet(), now))
    }

    @Test fun `reminders off plans nothing`() {
        val off = ReminderPlan(lead = null)
        assertEquals(emptyList<Reservation>(), off.due(listOf(event(1)), emptySet(), start.minusSeconds(60)))
        assertNull(off.next(listOf(event(1)), emptySet(), start.minus(Duration.ofDays(1))))
    }
}
