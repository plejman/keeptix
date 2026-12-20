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
package dev.plejman.keeptix.backup

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** What goes into the sealed file: every reservation with its codes and original images. */
class BackupFormatTest {

    private val t = Instant.parse("2026-12-25T10:30:00Z")
    private val crop = byteArrayOf(-119, 80, 78, 71, 0, 1, 2, -1)

    private val everything = listOf(
        Reservation(
            id = 0, title = "Dune: Part Three", start = t, end = t.plusSeconds(9000), venue = "Plevna", bookingNumber = "WX9",
            codes = listOf(
                Code("PAYLOAD-1", CodeFormat.QR, "Seat 15", originalPng = crop, preferOriginal = true),
                Code("PAYLOAD-2", null, "Seat 16"),
            ),
            source = Source.PKPASS_UNVERIFIED, keepForever = true,
        ),
        Reservation(0, "Gym", null, null, "", "", emptyList(), Source.MANUAL, expires = t),
        Reservation(0, "Old show", t, null, "Tampere-talo", "", emptyList(), Source.SHARED, wipedAt = t.plusSeconds(60)),
        Reservation(0, "Zażółć \"quoted\" ünïcode", t, null, "", "", emptyList(), Source.UNKNOWN),
    )

    @Test fun `everything survives the round trip`() =
        assertEquals(everything, BackupFormat.decode(BackupFormat.encode(everything)))

    @Test fun `ids are not carried over`() =
        assertEquals(listOf(0L), BackupFormat.decode(BackupFormat.encode(everything.map { it.copy(id = 42) })).map { it.id }.distinct())

    @Test fun `an empty vault round-trips`() = assertEquals(emptyList<Reservation>(), BackupFormat.decode(BackupFormat.encode(emptyList())))

    @Test fun `content that is not a backup payload is refused`() {
        for (junk in listOf("", "{}", "[]", "{\"format\":\"keeptix-backup\",\"version\":1,\"reservations\":[{}]}", "{\"format\":\"other\",\"version\":1,\"reservations\":[]}", "not json")) {
            assertThrows(junk, BackupException::class.java) { BackupFormat.decode(junk.encodeToByteArray()) }
        }
    }

    @Test fun `a newer payload version is refused as such`() {
        val newer = "{\"format\":\"keeptix-backup\",\"version\":2,\"reservations\":[]}".encodeToByteArray()
        assertThrows(BackupException.UnsupportedVersion::class.java) { BackupFormat.decode(newer) }
    }
}
