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

import java.io.InputStream

class ShareTooLarge(message: String) : Exception(message)

/** Reads at most [maxBytes]; a stream that keeps going is rejected, whatever size it declared. */
fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > maxBytes) throw ShareTooLarge("Shared file is larger than ${maxBytes / (1024 * 1024)} MB")
        out.write(buffer, 0, n)
    }
}

/** Smallest power-of-two `inSampleSize` that brings the decoded image within [maxPixels]. */
fun sampleSize(width: Int, height: Int, maxPixels: Long): Int {
    var sample = 1
    while (width.toLong() / sample * (height.toLong() / sample) > maxPixels) sample *= 2
    return sample
}

fun pagesToScan(pageCount: Int, maxPages: Int): Int = minOf(pageCount, maxPages)
