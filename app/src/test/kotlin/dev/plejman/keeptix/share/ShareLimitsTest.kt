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
package dev.plejman.keeptix.share

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Untrusted shared input is bounded before anything parses it (PRD ShareReceiver). */
class ShareLimitsTest {

    @Test fun `input within the limit is read whole`() {
        val bytes = ByteArray(1000) { it.toByte() }
        assertArrayEquals(bytes, readLimited(bytes.inputStream(), maxBytes = 1000))
    }

    @Test fun `input over the limit is rejected, even when the sender lies about its size`() {
        assertThrows(ShareTooLarge::class.java) { readLimited(ByteArray(1001).inputStream(), maxBytes = 1000) }
    }

    @Test fun `a phone-sized screenshot is decoded at full resolution`() =
        assertEquals(1, sampleSize(width = 1080, height = 2400, maxPixels = 16_000_000L))

    @Test fun `a long scrolling screenshot keeps full resolution while it fits the pixel budget`() =
        assertEquals(1, sampleSize(width = 1080, height = 12_000, maxPixels = 16_000_000L))

    @Test fun `a huge image is downsampled by powers of two until it fits the pixel budget`() {
        assertEquals(2, sampleSize(width = 8000, height = 6000, maxPixels = 16_000_000L))
        assertEquals(4, sampleSize(width = 16_000, height = 12_000, maxPixels = 16_000_000L))
    }

    @Test fun `only the first pages of a long PDF are scanned`() {
        assertEquals(3, pagesToScan(pageCount = 3, maxPages = 10))
        assertEquals(10, pagesToScan(pageCount = 250, maxPages = 10))
    }
}
