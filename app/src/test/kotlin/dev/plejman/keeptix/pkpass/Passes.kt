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
package dev.plejman.keeptix.pkpass

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builds .pkpass archives in memory, so no real pass (personal data) ever lands in the repo. */
object Passes {

    const val EVENT_JSON = """
    {
      "formatVersion": 1,
      "description": "Example Band Live ticket",
      "organizationName": "Example Tickets",
      "relevantDate": "2027-01-09T20:00+02:00",
      "barcodes": [
        {"format": "PKBarcodeFormatQR", "message": "EXAMPLE-TICKET-0001", "messageEncoding": "iso-8859-1", "altText": "0001"}
      ],
      "eventTicket": {
        "primaryFields": [{"key": "event", "label": "EVENT", "value": "Example Band Live"}],
        "secondaryFields": [{"key": "location", "label": "VENUE", "value": "Sample Arena, Tampere"}],
        "auxiliaryFields": [{"key": "seat", "label": "SEAT", "value": "Row 4, Seat 12"}],
        "backFields": [{"key": "ref", "label": "Booking reference", "value": "KX-4471"}]
      }
    }
    """

    fun zip(vararg entries: Pair<String, ByteArray>, level: Int = 9): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.setLevel(level)
            for ((name, data) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun pass(json: String = EVENT_JSON, vararg extra: Pair<String, ByteArray>): ByteArray =
        zip("pass.json" to json.toByteArray(), "icon.png" to ByteArray(64), *extra)

    /** ZipOutputStream refuses duplicate names, so a decoy entry is renamed in the raw bytes. */
    fun withDuplicatePassJson(): ByteArray {
        val bytes = pass(extra = arrayOf("pass.jsoX" to "{}".toByteArray()))
        val from = "pass.jsoX".toByteArray()
        var i = 0
        while (i <= bytes.size - from.size) {
            if (from.indices.all { bytes[i + it] == from[it] }) bytes[i + from.size - 1] = 'n'.code.toByte()
            i++
        }
        return bytes
    }
}
