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

package dev.plejman.keeptix.code

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD story 15: never show a regenerated code that could differ from the original. */
class CodeRegenerationTest {

    private val renderer = CodeRenderer()

    @Test fun `plain text QR can be regenerated`() =
        assertTrue(renderer.canRegenerate("https://example.invalid/t/4711", CodeFormat.QR))

    @Test fun `non-ASCII text Aztec can be regenerated`() =
        assertTrue(renderer.canRegenerate("Tampere–Helsinki Ä Ö ż", CodeFormat.AZTEC))

    @Test fun `missing payload falls back to the original`() =
        assertFalse(renderer.canRegenerate(null, CodeFormat.QR))

    @Test fun `binary payload such as a compressed rail ticket falls back to the original`() {
        // UIC 918.3 tickets start with "#UT" followed by zlib-compressed bytes.
        val binary = "#UT01" + String(byteArrayOf(0x78, 0x9C.toByte(), 0x00, 0x01, 0x1F, 0x7F), Charsets.ISO_8859_1)
        assertFalse(renderer.canRegenerate(binary, CodeFormat.AZTEC))
    }

    @Test fun `payload containing a replacement character falls back to the original`() =
        assertFalse(renderer.canRegenerate("TICKET-�-12", CodeFormat.QR))

    @Test fun `payload the format cannot encode falls back to the original`() =
        assertFalse(renderer.canRegenerate("6414893400012", CodeFormat.EAN_13)) // wrong check digit

    @Test fun `payload that decodes back differently falls back to the original`() =
        assertFalse(renderer.canRegenerate("641489340001", CodeFormat.EAN_13)) // writer appends a check digit

    @Test fun `text beyond what Code 128 encodes falls back to the original`() =
        assertFalse(renderer.canRegenerate("BILET-Żółw", CodeFormat.CODE_128))
}
