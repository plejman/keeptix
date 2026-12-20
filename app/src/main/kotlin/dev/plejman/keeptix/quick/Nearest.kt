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

import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.effectiveEnd
import java.time.Instant

/**
 * The event the Quick Settings tile opens (PRD story 19): the earliest-starting reservation that
 * has not ended. Undated ones (gift cards, season passes) are never "nearest".
 */
fun nearest(reservations: List<Reservation>, now: Instant): Reservation? =
    reservations
        .filter { r -> r.start != null && !r.effectiveEnd()!!.isBefore(now) }
        .minWithOrNull(compareBy<Reservation>({ it.start }, { it.id }))
