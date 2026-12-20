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

package dev.plejman.keeptix.vault

import dev.plejman.keeptix.code.CodeFormat
import java.time.Instant

/** One scannable code of a reservation (PRD stories 10–11). */
data class Code(val payload: String, val format: CodeFormat, val label: String)

/** A reservation before it is stored. `start == null` means undated (story 18). */
data class NewReservation(
    val title: String,
    val start: Instant?,
    val end: Instant?,
    val venue: String,
    val bookingNumber: String,
    val code: Code,
)

data class Reservation(
    val id: Long,
    val title: String,
    val start: Instant?,
    val end: Instant?,
    val venue: String,
    val bookingNumber: String,
    val code: Code,
)
