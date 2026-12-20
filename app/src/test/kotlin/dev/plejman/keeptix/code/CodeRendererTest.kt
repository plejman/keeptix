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

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeRendererTest {

    private val renderer = CodeRenderer()

    @Test fun `QR code round-trips`() = assertRoundTrip(CodeFormat.QR, "KEEPTIX-QR-Ä-ż-ö-12345")
    @Test fun `Aztec code round-trips`() = assertRoundTrip(CodeFormat.AZTEC, "VR 1234567890 HKI-TPE 2026-12-24")
    @Test fun `PDF417 code round-trips`() = assertRoundTrip(CodeFormat.PDF417, "M1DOE/JOHN EABC123 HELTLLAY 1234 358Y012A0001 100")
    @Test fun `Code 128 round-trips`() = assertRoundTrip(CodeFormat.CODE_128, "FINNKINO-0042-7731")
    @Test fun `EAN-13 round-trips`() = assertRoundTrip(CodeFormat.EAN_13, "6414893400016")
    @Test fun `EAN-8 round-trips`() = assertRoundTrip(CodeFormat.EAN_8, "96385074")

    @Test fun `every supported format is covered by a round-trip test`() {
        assertEquals(
            setOf(CodeFormat.QR, CodeFormat.AZTEC, CodeFormat.PDF417, CodeFormat.CODE_128, CodeFormat.EAN_13, CodeFormat.EAN_8),
            CodeFormat.entries.toSet(),
        )
    }

    private fun assertRoundTrip(format: CodeFormat, payload: String) {
        val matrix = renderer.render(payload, format, width = 800, height = 400)
        val result = MultiFormatReader().decode(
            BinaryBitmap(HybridBinarizer(BitMatrixLuminance(matrix))),
            mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(zxingFormat(format))),
        )
        assertEquals(payload, result.text)
        assertEquals(zxingFormat(format), result.barcodeFormat)
    }

    private fun zxingFormat(format: CodeFormat) = when (format) {
        CodeFormat.QR -> BarcodeFormat.QR_CODE
        CodeFormat.AZTEC -> BarcodeFormat.AZTEC
        CodeFormat.PDF417 -> BarcodeFormat.PDF_417
        CodeFormat.CODE_128 -> BarcodeFormat.CODE_128
        CodeFormat.EAN_13 -> BarcodeFormat.EAN_13
        CodeFormat.EAN_8 -> BarcodeFormat.EAN_8
    }

    /** Black modules become luminance 0, white 255: what a scanner sees on screen. */
    private class BitMatrixLuminance(private val m: BitMatrix) : LuminanceSource(m.width, m.height) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row != null && row.size >= width) row else ByteArray(width)
            for (x in 0 until width) out[x] = if (m.get(x, y)) 0 else 255.toByte()
            return out
        }
        override fun getMatrix(): ByteArray = ByteArray(width * height).also { all ->
            for (y in 0 until height) getRow(y, null).copyInto(all, y * width)
        }
    }
}
