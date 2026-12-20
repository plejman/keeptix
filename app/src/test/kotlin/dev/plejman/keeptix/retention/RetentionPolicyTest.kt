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

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD stories 18, 31–33: archive 24 h after the end, wipe 30 days later, unless kept or undated. */
class RetentionPolicyTest {

    private val end = Instant.parse("2026-12-25T13:00:00Z")
    private val policy = RetentionPolicy(archiveAfter = Duration.ofHours(24), wipeAfter = Duration.ofDays(30))
    private val archivedAt = end.plus(Duration.ofHours(24))
    private val wipeAt = archivedAt.plus(Duration.ofDays(30))

    private fun ticket(
        start: Instant? = end.minus(Duration.ofHours(2)),
        endAt: Instant? = end,
        keepForever: Boolean = false,
        expires: Instant? = null,
        wipedAt: Instant? = null,
    ) = Reservation(
        1, "Cinema", start, endAt, "Plevna", "WX9", listOf(Code("P", CodeFormat.QR, "")), Source.SHARED,
        keepForever = keepForever, expires = expires, wipedAt = wipedAt,
    )

    private fun wipes(r: Reservation, now: Instant) = policy.toWipe(listOf(r), now).isNotEmpty()

    @Test fun `a reservation is archived 24 h after it ends`() {
        assertFalse(policy.isArchived(ticket(), end.plus(Duration.ofHours(23))))
        assertTrue(policy.isArchived(ticket(), archivedAt))
    }

    @Test fun `without an end the grace counts before the 24 h`() {
        val noEnd = ticket(endAt = null)
        assertFalse(policy.isArchived(noEnd, end.plus(Duration.ofHours(24))))
        assertTrue(policy.isArchived(noEnd, end.minus(Duration.ofHours(2)).plus(Duration.ofHours(27))))
    }

    @Test fun `codes are wiped 30 days after archiving, not before`() {
        assertFalse(wipes(ticket(), wipeAt.minusSeconds(1)))
        assertTrue(wipes(ticket(), wipeAt))
    }

    @Test fun `an undated pass without expiry is never archived nor wiped`() {
        val gym = ticket(start = null, endAt = null)
        val years = end.plus(Duration.ofDays(3650))
        assertFalse(policy.isArchived(gym, years))
        assertFalse(wipes(gym, years))
    }

    @Test fun `an undated pass with an expiry follows it like an end`() {
        val voucher = ticket(start = null, endAt = null, expires = end)
        assertFalse(policy.isArchived(voucher, end))
        assertTrue(policy.isArchived(voucher, archivedAt))
        assertTrue(wipes(voucher, wipeAt))
    }

    @Test fun `keep forever is archived but never wiped, even when switched on late`() {
        val kept = ticket(keepForever = true)
        assertTrue(policy.isArchived(kept, wipeAt))
        assertFalse(wipes(kept, wipeAt.plus(Duration.ofDays(3650))))
    }

    @Test fun `a wiped reservation is not wiped again`() =
        assertFalse(wipes(ticket(wipedAt = wipeAt), wipeAt.plus(Duration.ofDays(1))))

    @Test fun `a shorter wipe period applies to reservations already archived`() {
        val now = archivedAt.plus(Duration.ofDays(10))
        assertFalse(wipes(ticket(), now))
        assertTrue(RetentionPolicy(Duration.ofHours(24), Duration.ofDays(7)).toWipe(listOf(ticket()), now).isNotEmpty())
    }

    @Test fun `only the due reservations are returned`() {
        val due = ticket()
        val fresh = ticket(endAt = wipeAt).copy(id = 2, start = wipeAt.minus(Duration.ofHours(1)))
        assertEquals(listOf(1L), policy.toWipe(listOf(due, fresh), wipeAt).map { it.id })
    }
}
