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
import dev.plejman.keeptix.code.CodeRenderer
import dev.plejman.keeptix.vault.Source
import java.time.LocalDate

/** Pixel rectangle on a page; [right] and [bottom] are exclusive. */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/** One page of a shared item (a screenshot, or a rendered PDF page). */
interface Page {
    val width: Int
    val height: Int
    /** The [bounds] region as PNG bytes. */
    fun cropPng(bounds: Bounds): ByteArray
}

/** A code found by a scanner. [format] is null when Keeptix cannot regenerate that symbology. */
data class Detection(val payload: String?, val format: CodeFormat?, val bounds: Bounds)

/** On-device barcode detection (ML Kit in the app, a fake in JVM tests). Blocking. */
fun interface BarcodeScanner<P : Page> {
    fun scan(page: P): List<Detection>
}

class DraftCode(
    val payload: String?,
    val format: CodeFormat?,
    /** PNG of the code as it appeared in the shared item; null when the item carried no image (.pkpass). */
    val originalPng: ByteArray?,
    /** Show [originalPng] instead of a regenerated code (story 15). */
    val preferOriginal: Boolean,
)

/** On-device text recognition (ML Kit in the app, a fake in JVM tests). Blocking. */
fun interface TextRecognizer<P : Page> {
    fun lines(page: P): List<TextLine>
}

class Draft(val codes: List<DraftCode>, val fields: ExtractedFields, val source: Source = Source.SHARED)

/** Turns shared pages into a draft for the review screen (PRD stories 1, 2, 5, 15). */
class PassExtractor<P : Page>(
    private val scanner: BarcodeScanner<P>,
    private val recognizer: TextRecognizer<P> = TextRecognizer { emptyList() },
    today: LocalDate,
    private val renderer: CodeRenderer = CodeRenderer(),
) {
    private val fields = FieldExtractor(DateTextParser(today))

    /** Shared plain text, e.g. a booking confirmation e-mail (story 3). */
    fun extractText(text: String): Draft = Draft(emptyList(), fields.extract(text.lines().map { TextLine(it) }))

    fun extract(pages: List<P>): Draft {
        val seen = mutableSetOf<Pair<String, CodeFormat?>>()
        val codes = pages.flatMap { page ->
            readingOrder(scanner.scan(page))
                // A PDF often repeats the ticket's code on a receipt page: keep the first.
                .filter { d -> d.payload == null || seen.add(d.payload to d.format) }
                .map { d ->
                    DraftCode(
                        payload = d.payload,
                        format = d.format,
                        originalPng = page.cropPng(withQuietZone(d.bounds, page)),
                        preferOriginal = d.format == null || !renderer.canRegenerate(d.payload, d.format),
                    )
                }
        }
        return Draft(codes, fields.extract(pages.flatMap(recognizer::lines)))
    }

    /** Rows top to bottom, left to right within a row (seats 1-4 laid out in a grid). */
    private fun readingOrder(detections: List<Detection>): List<Detection> {
        val rows = mutableListOf<MutableList<Detection>>()
        for (d in detections.sortedBy { it.bounds.top }) {
            val row = rows.lastOrNull()
            val rowMid = row?.let { r -> r.minOf { it.bounds.top } + r.minOf { it.bounds.height } / 2 }
            if (row != null && rowMid != null && d.bounds.top < rowMid) row += d else rows += mutableListOf(d)
        }
        return rows.flatMap { row -> row.sortedBy { it.bounds.left } }
    }

    /**
     * Scanners report tight (or finder-pattern) boxes; a crop without a quiet zone does not
     * scan. Pad by a share of the code's size, clamped to the page.
     */
    private fun withQuietZone(b: Bounds, page: Page): Bounds {
        val pad = maxOf(b.width, b.height) * QUIET_ZONE_SHARE / 100 + MIN_PAD_PX
        return Bounds(
            left = (b.left - pad).coerceAtLeast(0),
            top = (b.top - pad).coerceAtLeast(0),
            right = (b.right + pad).coerceAtMost(page.width),
            bottom = (b.bottom + pad).coerceAtMost(page.height),
        )
    }

    private companion object {
        const val QUIET_ZONE_SHARE = 20
        const val MIN_PAD_PX = 16
    }
}
