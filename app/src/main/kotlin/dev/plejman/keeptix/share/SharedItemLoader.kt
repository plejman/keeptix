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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import dev.plejman.keeptix.extract.BitmapPage
import java.io.FileDescriptor

/**
 * Turns a shared `content://` item into pages for [dev.plejman.keeptix.extract.PassExtractor].
 * The type is taken from the bytes, not the sender's MIME claim. Nothing is written to disk:
 * a PDF is handed to [PdfRenderer] through an anonymous memory file.
 */
class SharedItemLoader(private val context: Context) {

    /** The shared file's bytes, capped at [MAX_BYTES]. */
    fun read(uri: Uri): ByteArray =
        context.contentResolver.openInputStream(uri)?.use { readLimited(it, MAX_BYTES) }
            ?: throw UnsupportedShare("Cannot read the shared file")

    /** A .pkpass is a ZIP; the MIME type is not trusted (senders often say octet-stream). */
    fun isZip(bytes: ByteArray) = bytes.startsWith(ZIP_MAGIC)

    fun pages(bytes: ByteArray): List<BitmapPage> =
        if (bytes.startsWith(PDF_MAGIC)) pdfPages(bytes) else listOf(image(bytes))

    private fun image(bytes: ByteArray): BitmapPage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw UnsupportedShare("Not an image or PDF")
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_PIXELS)
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw UnsupportedShare("Image could not be decoded")
        return BitmapPage(bitmap)
    }

    private fun pdfPages(bytes: ByteArray): List<BitmapPage> {
        val fd = memoryFile(bytes)
        return try {
            ParcelFileDescriptor.dup(fd).use { pfd ->
                PdfRenderer(pfd).use { pdf ->
                    (0 until pagesToScan(pdf.pageCount, MAX_PDF_PAGES)).map { index ->
                        pdf.openPage(index).use { page ->
                            val scale = minOf(MAX_PDF_SCALE, PDF_LONG_SIDE_PX.toFloat() / maxOf(page.width, page.height))
                            val bitmap = Bitmap.createBitmap(
                                (page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888,
                            )
                            // PDF pages are transparent; scanners need codes on white.
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            BitmapPage(bitmap)
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            throw UnsupportedShare("Password-protected PDFs are not supported", e)
        } catch (e: java.io.IOException) {
            throw UnsupportedShare("PDF could not be read", e)
        } finally {
            Os.close(fd)
        }
    }

    private fun memoryFile(bytes: ByteArray): FileDescriptor {
        val fd = Os.memfd_create("keeptix-share", 0)
        var written = 0
        while (written < bytes.size) written += Os.write(fd, bytes, written, bytes.size - written)
        Os.lseek(fd, 0, android.system.OsConstants.SEEK_SET)
        return fd
    }

    private fun ByteArray.startsWith(prefix: ByteArray) =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    companion object {
        const val MAX_BYTES = 20 * 1024 * 1024
        const val MAX_PIXELS = 16_000_000L
        const val MAX_PDF_PAGES = 10
        private const val PDF_LONG_SIDE_PX = 2400
        private const val MAX_PDF_SCALE = 4f
        private val PDF_MAGIC = "%PDF".toByteArray(Charsets.US_ASCII)
        private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    }
}

class UnsupportedShare(message: String, cause: Throwable? = null) : Exception(message, cause)
