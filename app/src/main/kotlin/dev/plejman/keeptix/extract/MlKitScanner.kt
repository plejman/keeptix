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

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dev.plejman.keeptix.code.CodeFormat
import java.io.ByteArrayOutputStream

/** A shared screenshot or a rendered PDF page. */
class BitmapPage(val bitmap: Bitmap) : Page {
    override val width get() = bitmap.width
    override val height get() = bitmap.height
    override fun cropPng(bounds: Bounds): ByteArray {
        val crop = Bitmap.createBitmap(bitmap, bounds.left, bounds.top, bounds.width, bounds.height)
        return ByteArrayOutputStream().also { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }
}

/** ML Kit barcode scanning with the bundled model: no download, works offline. Call off the main thread. */
class MlKitScanner : BarcodeScanner<BitmapPage>, AutoCloseable {

    private val client = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build(),
    )

    override fun scan(page: BitmapPage): List<Detection> =
        Tasks.await(client.process(InputImage.fromBitmap(page.bitmap, 0))).mapNotNull { b ->
            val box = b.boundingBox ?: return@mapNotNull null
            Detection(
                payload = b.rawValue,
                format = b.format.toCodeFormat(),
                bounds = Bounds(box.left.coerceAtLeast(0), box.top.coerceAtLeast(0), box.right, box.bottom),
            )
        }

    override fun close() = client.close()

    private fun Int.toCodeFormat(): CodeFormat? = when (this) {
        Barcode.FORMAT_QR_CODE -> CodeFormat.QR
        Barcode.FORMAT_AZTEC -> CodeFormat.AZTEC
        Barcode.FORMAT_PDF417 -> CodeFormat.PDF417
        Barcode.FORMAT_CODE_128 -> CodeFormat.CODE_128
        Barcode.FORMAT_EAN_13 -> CodeFormat.EAN_13
        Barcode.FORMAT_EAN_8 -> CodeFormat.EAN_8
        else -> null
    }
}

/** ML Kit Latin text recognition, bundled model (covers EN, FI and PL). Call off the main thread. */
class MlKitTextRecognizer : TextRecognizer<BitmapPage>, AutoCloseable {

    private val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override fun lines(page: BitmapPage): List<TextLine> =
        Tasks.await(client.process(InputImage.fromBitmap(page.bitmap, 0))).textBlocks
            .flatMap { it.lines }
            .map { TextLine(it.text, it.boundingBox?.height() ?: 0) }

    override fun close() = client.close()
}
