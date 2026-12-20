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
package dev.plejman.keeptix.extract

import dev.plejman.keeptix.code.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassExtractorTest {

    private val extractor = PassExtractor(ZxingTestScanner())

    private fun extract(vararg fixtures: String) = extractor.extract(fixtures.map(ImagePage::fixture))

    @Test fun `a screenshot with one QR code yields that code, regenerable`() {
        val code = extract("cinema-single-qr.png").codes.single()

        assertEquals(Fixtures.CINEMA_QR, code.payload)
        assertEquals(CodeFormat.QR, code.format)
        assertFalse(code.preferOriginal)
    }

    @Test fun `a binary rail ticket keeps its code but shows the original`() {
        val code = extract("rail-binary-aztec.png").codes.single()

        assertEquals(CodeFormat.AZTEC, code.format)
        assertTrue(code.preferOriginal)
    }

    @Test fun `a symbology Keeptix cannot regenerate is kept as the original`() {
        val code = extract("event-code39.png").codes.single()

        assertNull(code.format)
        assertEquals(Fixtures.EVENT_CODE39, code.payload)
        assertTrue(code.preferOriginal)
    }

    @Test fun `an item without codes yields an empty draft for manual entry`() =
        assertTrue(extract("no-code.png").codes.isEmpty())

    @Test fun `the same code on two PDF pages is listed once`() {
        val codes = extract("concert-page-1.png", "concert-page-2.png").codes

        assertEquals(listOf(Fixtures.CONCERT_PDF417), codes.map { it.payload })
    }

    @Test fun `several codes on one page come in reading order`() =
        assertEquals(Fixtures.FOUR_SEATS, extract("cinema-four-seats.png").codes.map { it.payload })

    @Test fun `each original crop scans on its own to the same payload`() {
        for (fixture in listOf("cinema-single-qr.png", "cinema-four-seats.png", "rail-binary-aztec.png", "concert-page-1.png")) {
            for (code in extract(fixture).codes) {
                val decoded = ZxingTestScanner.decodeAll(code.originalPng).map { it.text }
                assertEquals("$fixture crop", listOf(code.payload), decoded)
            }
        }
    }
}
