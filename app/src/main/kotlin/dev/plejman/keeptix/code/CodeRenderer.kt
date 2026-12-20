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
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.ReaderException
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Regenerates a code as a clean black-on-white module matrix (PRD story 13).
 * Pure JVM: the Android bitmap conversion lives in [toBitmap].
 */
class CodeRenderer {

    fun render(payload: String, format: CodeFormat, width: Int, height: Int): BitMatrix {
        val hints = buildMap<EncodeHintType, Any> {
            put(EncodeHintType.CHARACTER_SET, Charsets.UTF_8.name())
            put(EncodeHintType.MARGIN, quietZone(format))
            if (format == CodeFormat.QR) put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
        }
        return MultiFormatWriter().encode(payload, format.zxing, width, height, hints)
    }

    /**
     * True only when [payload] is text and rendering it, then decoding the result, gives
     * back exactly [payload]. Anything else must be shown as the original crop (story 15).
     */
    fun canRegenerate(payload: String?, format: CodeFormat): Boolean {
        if (payload.isNullOrEmpty() || payload.any(::isBinaryMarker)) return false
        val matrix = try {
            render(payload, format, width = 0, height = 0)
        } catch (_: WriterException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }
        val decoded = try {
            MultiFormatReader().decode(
                BinaryBitmap(HybridBinarizer(ModuleLuminance(matrix, scale = 4))),
                mapOf(
                    DecodeHintType.PURE_BARCODE to true,
                    DecodeHintType.CHARACTER_SET to Charsets.UTF_8.name(),
                    DecodeHintType.POSSIBLE_FORMATS to listOf(format.zxing),
                ),
            )
        } catch (_: ReaderException) {
            return false
        }
        return decoded.text == payload && decoded.barcodeFormat == format.zxing
    }

    private fun isBinaryMarker(c: Char) =
        c == '\uFFFD' || (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')

    /** Each module as a [scale]-pixel square, black 0 / white 255. */
    private class ModuleLuminance(private val m: BitMatrix, private val scale: Int) :
        LuminanceSource(m.width * scale, m.height * scale) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row != null && row.size >= width) row else ByteArray(width)
            for (x in 0 until width) out[x] = if (m.get(x / scale, y / scale)) 0 else 255.toByte()
            return out
        }
        override fun getMatrix(): ByteArray = ByteArray(width * height).also { all ->
            for (y in 0 until height) getRow(y, null).copyInto(all, y * width)
        }
    }

    private fun quietZone(format: CodeFormat) = when (format) {
        CodeFormat.QR, CodeFormat.AZTEC, CodeFormat.PDF417 -> 4
        CodeFormat.CODE_128, CodeFormat.EAN_13, CodeFormat.EAN_8 -> 10
    }

    private val CodeFormat.zxing: BarcodeFormat
        get() = when (this) {
            CodeFormat.QR -> BarcodeFormat.QR_CODE
            CodeFormat.AZTEC -> BarcodeFormat.AZTEC
            CodeFormat.PDF417 -> BarcodeFormat.PDF_417
            CodeFormat.CODE_128 -> BarcodeFormat.CODE_128
            CodeFormat.EAN_13 -> BarcodeFormat.EAN_13
            CodeFormat.EAN_8 -> BarcodeFormat.EAN_8
        }
}
