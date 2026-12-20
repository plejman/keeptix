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
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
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
