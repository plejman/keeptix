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

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.extract.Draft
import dev.plejman.keeptix.extract.DraftCode
import dev.plejman.keeptix.extract.ExtractedFields
import dev.plejman.keeptix.extract.Field
import dev.plejman.keeptix.extract.ParsedWhen
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import dev.plejman.keeptix.vault.Source
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A .pkpass the app refuses to import; [message] is shown to the user. */
class PkpassRejected(message: String) : Exception(message)

/**
 * Reads an Apple Wallet pass (PRD story 4). The archive comes from an untrusted share, so it is
 * read defensively; the Apple signature is not verified, the source is shown as unverified.
 */
class PkpassParser(private val limits: Limits = Limits()) {

    /** Real passes are a few hundred kB in a few dozen files (images per screen density, localizations). */
    data class Limits(
        val maxArchiveBytes: Long = 20L * 1024 * 1024,
        val maxEntries: Int = 200,
        val maxEntryBytes: Long = 5L * 1024 * 1024,
        val maxTotalBytes: Long = 20L * 1024 * 1024,
        val maxPassJsonBytes: Long = 1024 * 1024,
        /** Inflated bytes per archive byte; real passes are PNGs and JSON, far below this. */
        val maxRatio: Long = 100,
    )

    fun parse(archive: ByteArray): Draft {
        val pass = parseJson(passJson(archive))
        val style = STYLES.firstNotNullOfOrNull { pass[it] as? JsonObject }
        val fields = style?.let { s -> FIELD_GROUPS.flatMap { (s[it] as? JsonArray).orEmpty() } }
            .orEmpty().filterIsInstance<JsonObject>()
        val primary = (style?.get("primaryFields") as? JsonArray)?.firstOrNull() as? JsonObject

        fun field(pattern: Regex) = fields.firstOrNull { f ->
            pattern.containsMatchIn(f.text("key").orEmpty()) || pattern.containsMatchIn(f.text("label").orEmpty())
        }?.text("value")?.let { Field(it, true) }

        val title = (if (pass["eventTicket"] != null) primary?.text("value") else null)
            ?: pass.text("description") ?: pass.text("organizationName")
        return Draft(
            codes = codes(pass),
            fields = ExtractedFields(
                title = title?.let { Field(it, true) },
                venue = field(VENUE),
                bookingNumber = field(BOOKING),
                time = pass.text("relevantDate")?.let(::parseDate)?.let { ParsedWhen(it, null, true) },
                seats = field(SEAT),
            ),
            source = Source.PKPASS_UNVERIFIED,
        )
    }

    /**
     * Streams every entry through a byte counter: header sizes are attacker-controlled, so only
     * bytes actually inflated count. Nothing is written to disk; names are still checked so a
     * hostile archive is refused rather than half-read.
     */
    private fun passJson(archive: ByteArray): ByteArray {
        if (archive.size > limits.maxArchiveBytes) throw PkpassRejected("The .pkpass is too large")
        var passJson: ByteArray? = null
        var entries = 0
        var total = 0L
        try {
            ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
                val buffer = ByteArray(8192)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++entries > limits.maxEntries) throw PkpassRejected("The .pkpass has too many files")
                    if (!SAFE_NAME.matches(entry.name) || entry.name.split('/').any { it == ".." || it == "." }) {
                        throw PkpassRejected("The .pkpass contains an unsafe file path")
                    }
                    val isPassJson = entry.name == "pass.json"
                    if (isPassJson && passJson != null) throw PkpassRejected("The .pkpass has more than one pass.json")
                    val kept = if (isPassJson) ByteArrayOutputStream() else null
                    var size = 0L
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        size += n
                        total += n
                        if (size > limits.maxEntryBytes) throw PkpassRejected("A file in the .pkpass is too large")
                        if (total > limits.maxTotalBytes || total > maxOf(archive.size.toLong() * limits.maxRatio, RATIO_FLOOR)) {
                            throw PkpassRejected("The .pkpass is compressed suspiciously well (zip bomb?)")
                        }
                        if (kept != null && size > limits.maxPassJsonBytes) throw PkpassRejected("pass.json is too large")
                        kept?.write(buffer, 0, n)
                    }
                    if (kept != null) passJson = kept.toByteArray()
                }
            }
        } catch (e: ZipException) {
            // Android also refuses "../" names here (zip path validation, targetSdk 34+).
            throw PkpassRejected("Not a .pkpass: the archive is damaged or unsafe")
        } catch (e: IOException) {
            throw PkpassRejected("Not a .pkpass: the archive could not be read")
        } catch (e: IllegalArgumentException) {
            // ZipInputStream throws this for an entry name that is not valid UTF-8 (found by Jazzer).
            throw PkpassRejected("Not a .pkpass: the archive has an unreadable file name")
        }
        return passJson ?: throw PkpassRejected("Not a .pkpass: pass.json is missing")
    }

    private fun parseJson(bytes: ByteArray): JsonObject = try {
        Json.parseToJsonElement(bytes.decodeToString()) as? JsonObject
    } catch (e: SerializationException) {
        null
    } ?: throw PkpassRejected("Not a .pkpass: pass.json is not valid JSON")

    private fun codes(pass: JsonObject): List<DraftCode> {
        val barcodes = (pass["barcodes"] as? JsonArray)?.filterIsInstance<JsonObject>()
            ?: listOfNotNull(pass["barcode"] as? JsonObject)
        return barcodes.mapNotNull { b ->
            val message = b.text("message") ?: return@mapNotNull null
            DraftCode(message, FORMATS[b.text("format")], originalPng = null, preferOriginal = false)
        }.distinctBy { it.payload to it.format }
    }

    private fun parseDate(text: String) = try {
        OffsetDateTime.parse(text, W3C_DATE).toLocalDateTime()
    } catch (e: DateTimeParseException) {
        null
    }

    private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.ifEmpty { null }

    private companion object {
        /** Relative, forward slashes, printable: "en.lproj/pass.strings", "icon@2x.png". */
        val SAFE_NAME = Regex("""[A-Za-z0-9._@+ -]+(?:/[A-Za-z0-9._@+ -]+)*""")
        /** Below this, any ratio is fine: tiny archives of tiny files are not bombs. */
        const val RATIO_FLOOR = 1024L * 1024
        val STYLES = listOf("eventTicket", "boardingPass", "coupon", "storeCard", "generic")
        val FIELD_GROUPS = listOf("headerFields", "primaryFields", "secondaryFields", "auxiliaryFields", "backFields")
        val FORMATS = mapOf(
            "PKBarcodeFormatQR" to CodeFormat.QR,
            "PKBarcodeFormatPDF417" to CodeFormat.PDF417,
            "PKBarcodeFormatAztec" to CodeFormat.AZTEC,
            "PKBarcodeFormatCode128" to CodeFormat.CODE_128,
        )
        /** Apple allows "2027-01-09T20:00+02:00" (no seconds) as well as full ISO 8601. */
        val W3C_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm[:ss[.SSS]]XXX")
        val I = setOf(RegexOption.IGNORE_CASE)
        val VENUE = Regex("""venue|location|theat|cinema|arena|address|tapahtumapaikka|lokalizacja""", I)
        val BOOKING = Regex("""booking|reference|confirmation|order|pnr|varaus|tilaus|rezerwac""", I)
        val SEAT = Regex("""seat|row|rivi|istuin|(?<!tapahtuma)paik|miejsc|rząd""", I)
    }
}
