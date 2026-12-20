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

import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.effectiveEnd
import java.time.Duration
import java.time.Instant

/**
 * What happens to past reservations (PRD stories 18, 31–33). Everything is derived from the
 * reservation and the clock, so changed settings apply to old reservations too:
 * - archived [archiveAfter] its end (or its expiry, for an undated pass);
 * - codes, originals and booking number wiped [wipeAfter] later, unless kept forever;
 * - an undated pass without expiry is never archived nor wiped.
 */
class RetentionPolicy(private val archiveAfter: Duration, private val wipeAfter: Duration) {

    fun archivedAt(r: Reservation): Instant? = (r.effectiveEnd() ?: r.expires)?.plus(archiveAfter)

    fun isArchived(r: Reservation, now: Instant): Boolean = archivedAt(r)?.let { !now.isBefore(it) } ?: false

    fun toWipe(reservations: List<Reservation>, now: Instant): List<Reservation> = reservations.filter { r ->
        val archived = archivedAt(r)
        !r.keepForever && r.wipedAt == null && archived != null && !now.isBefore(archived.plus(wipeAfter))
    }
}
