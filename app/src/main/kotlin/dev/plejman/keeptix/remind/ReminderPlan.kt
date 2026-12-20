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
import java.time.Duration
import java.time.Instant

/**
 * When to remind (PRD story 21): [lead] before each dated event, from then until it starts.
 * A reminder is identified by reservation and start ([key]), so moving an event reminds again
 * while a reminder already shown never repeats. [lead] null = reminders off.
 */
class ReminderPlan(private val lead: Duration?) {

    fun key(reservation: Reservation) = "${reservation.id}@${reservation.start?.toEpochMilli()}"

    /** Reservations to notify about now. */
    fun due(reservations: List<Reservation>, notified: Set<String>, now: Instant): List<Reservation> =
        pending(reservations, notified).filter { (r, at) -> !now.isBefore(at) && now.isBefore(r.start) }.map { it.first }

    /** When the next reminder falls due, strictly after [now]; null if none. */
    fun next(reservations: List<Reservation>, notified: Set<String>, now: Instant): Instant? =
        pending(reservations, notified).map { it.second }.filter { it.isAfter(now) }.minOrNull()

    private fun pending(reservations: List<Reservation>, notified: Set<String>): List<Pair<Reservation, Instant>> {
        val lead = lead ?: return emptyList()
        return reservations.mapNotNull { r -> r.start?.let { r to it.minus(lead) } }.filter { (r, _) -> key(r) !in notified }
    }
}
