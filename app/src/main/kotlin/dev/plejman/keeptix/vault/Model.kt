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
import java.time.Duration
import java.time.Instant

/**
 * One scannable code of a reservation (PRD stories 10–11). [format] is null for a symbology
 * Keeptix cannot regenerate; then [originalPng] is the only way to show it (stories 14–15).
 */
data class Code(
    val payload: String,
    val format: CodeFormat?,
    val label: String,
    /** The code as cropped from the shared item, PNG; stored only inside the encrypted vault. */
    val originalPng: ByteArray? = null,
    val preferOriginal: Boolean = false,
) {
    override fun equals(other: Any?) = other is Code && payload == other.payload && format == other.format &&
        label == other.label && preferOriginal == other.preferOriginal &&
        (originalPng?.contentEquals(other.originalPng) ?: (other.originalPng == null))

    override fun hashCode() = listOf(payload, format, label, preferOriginal, originalPng?.contentHashCode()).hashCode()

    override fun toString() = "Code(format=$format, label=$label, originalPng=${originalPng?.size} B, preferOriginal=$preferOriginal)"
}

/** A reservation before it is stored. `start == null` means undated (story 18). */
/** Where a reservation came from; shown on the code screen. */
enum class Source(val description: String?) {
    /** Saved before the source was recorded (vault version 2 and older). */
    UNKNOWN(null),
    MANUAL("Typed in"),
    SHARED("Shared file or text"),
    /** Apple's signature is not checked (PRD: out of scope), so the pass could be forged. */
    PKPASS_UNVERIFIED(".pkpass, unverified"),
}

data class NewReservation(
    val title: String,
    val start: Instant?,
    val end: Instant?,
    val venue: String,
    val bookingNumber: String,
    /** In display order: seats, legs, passengers (stories 10, 11); empty for e.g. a restaurant table (story 3). */
    val codes: List<Code>,
    val source: Source,
    /** Never wipe codes after the event (story 33). */
    val keepForever: Boolean = false,
    /** For undated passes: archived after this, like an end (story 18). */
    val expires: Instant? = null,
)

data class Reservation(
    val id: Long,
    val title: String,
    val start: Instant?,
    val end: Instant?,
    val venue: String,
    val bookingNumber: String,
    val codes: List<Code>,
    val source: Source,
    val keepForever: Boolean = false,
    val expires: Instant? = null,
    /** When codes, originals and booking number were removed by retention; null = intact (story 32). */
    val wipedAt: Instant? = null,
)

/** A ticket rarely states when it ends: without an end, an event counts as running this long after it starts. */
val NO_END_GRACE: Duration = Duration.ofHours(3)

/** When the reservation stops being upcoming; null for undated ones, which never end on their own. */
fun Reservation.effectiveEnd(): Instant? = end ?: start?.plus(NO_END_GRACE)
