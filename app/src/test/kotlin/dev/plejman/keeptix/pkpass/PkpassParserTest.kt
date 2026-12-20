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
package dev.plejman.keeptix.pkpass

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.extract.Field
import dev.plejman.keeptix.extract.ParsedWhen
import dev.plejman.keeptix.vault.Source
import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD story 4: a .pkpass imports code, title, date and venue exactly, without OCR. */
class PkpassParserTest {

    private val parser = PkpassParser()

    @Test fun `an event pass imports its code and fields exactly`() {
        val draft = parser.parse(Passes.pass())
        assertEquals(listOf("EXAMPLE-TICKET-0001" to CodeFormat.QR), draft.codes.map { it.payload to it.format })
        assertEquals(Source.PKPASS_UNVERIFIED, draft.source)
        with(draft.fields) {
            assertEquals(Field("Example Band Live", true), title)
            assertEquals(Field("Sample Arena, Tampere", true), venue)
            assertEquals(Field("KX-4471", true), bookingNumber)
            assertEquals(Field("Row 4, Seat 12", true), seats)
            assertEquals(ParsedWhen(LocalDateTime.of(2027, 1, 9, 20, 0), null, true), time)
        }
    }

    private fun rejected(archive: ByteArray, reason: String) {
        val e = assertThrows(PkpassRejected::class.java) { parser.parse(archive) }
        assertTrue("'${e.message}' should mention '$reason'", e.message!!.contains(reason, ignoreCase = true))
    }

    @Test fun `a zip bomb is rejected`() =
        rejected(Passes.pass(extra = arrayOf("strip.png" to ByteArray(15 * 1024 * 1024))), "compress")

    @Test fun `a path traversal entry is rejected`() {
        rejected(Passes.pass(extra = arrayOf("../evil.sh" to ByteArray(4))), "path")
        rejected(Passes.pass(extra = arrayOf("/etc/evil" to ByteArray(4))), "path")
        rejected(Passes.pass(extra = arrayOf("en.lproj\\..\\evil" to ByteArray(4))), "path")
    }

    @Test fun `an oversized entry is rejected`() =
        rejected(Passes.pass(extra = arrayOf("big.png" to Random(1).nextBytes(6 * 1024 * 1024))), "too large")

    @Test fun `too many entries are rejected`() =
        rejected(Passes.pass(extra = Array(300) { "f$it.png" to ByteArray(1) }), "too many")

    @Test fun `malformed json is rejected`() {
        rejected(Passes.pass(json = """{"description": "x",}"""), "json")
        rejected(Passes.pass(json = """["not", "an", "object"]"""), "json")
    }

    @Test fun `a second pass json is rejected`() =
        rejected(Passes.withDuplicatePassJson(), "pass.json")

    @Test fun `bytes that are not a zip are rejected`() =
        rejected("%PDF-1.7 not a pass".toByteArray(), "not a .pkpass")
}
