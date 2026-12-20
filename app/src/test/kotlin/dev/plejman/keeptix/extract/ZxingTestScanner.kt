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

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import dev.plejman.keeptix.code.CodeFormat
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** A shared page on the JVM: a decoded fixture image. */
class ImagePage(val image: BufferedImage) : Page {
    override val width get() = image.width
    override val height get() = image.height
    override fun cropPng(bounds: Bounds): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(image.getSubimage(bounds.left, bounds.top, bounds.width, bounds.height), "png", it)
    }.toByteArray()

    companion object {
        fun fixture(name: String) = ImagePage(
            ImageIO.read(checkNotNull(ImagePage::class.java.getResource("/tickets/$name")) { "missing fixture $name" }),
        )
    }
}

/**
 * Stand-in for ML Kit at the [BarcodeScanner] interface: ZXing reading the fixture pixels,
 * reporting what ML Kit reports (text payload, format or null when unsupported, bounding box).
 */
class ZxingTestScanner : BarcodeScanner<ImagePage> {
    override fun scan(page: ImagePage): List<Detection> = decodeAll(page.image).map { r ->
        val xs = r.resultPoints.map { it.x }
        val ys = r.resultPoints.map { it.y }
        Detection(
            payload = r.text,
            format = r.barcodeFormat.toCodeFormat(),
            bounds = Bounds(xs.min().toInt(), ys.min().toInt(), xs.max().toInt() + 1, ys.max().toInt() + 1),
        )
    }

    private fun BarcodeFormat.toCodeFormat(): CodeFormat? = when (this) {
        BarcodeFormat.QR_CODE -> CodeFormat.QR
        BarcodeFormat.AZTEC -> CodeFormat.AZTEC
        BarcodeFormat.PDF_417 -> CodeFormat.PDF417
        BarcodeFormat.CODE_128 -> CodeFormat.CODE_128
        BarcodeFormat.EAN_13 -> CodeFormat.EAN_13
        BarcodeFormat.EAN_8 -> CodeFormat.EAN_8
        else -> null
    }

    companion object {
        fun decodeAll(image: BufferedImage): List<com.google.zxing.Result> {
            val pixels = image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
            val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels)))
            return try {
                GenericMultipleBarcodeReader(MultiFormatReader())
                    .decodeMultiple(bitmap, mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.CHARACTER_SET to "ISO-8859-1"))
                    .toList()
            } catch (_: NotFoundException) {
                emptyList()
            }
        }

        fun decodeAll(png: ByteArray): List<com.google.zxing.Result> = decodeAll(ImageIO.read(png.inputStream()))
    }
}
