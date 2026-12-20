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
package dev.plejman.keeptix.backup

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/**
 * The plaintext inside a backup (sealed by [BackupCrypto]): JSON with every reservation, its
 * codes and their original images (Base64). Ids are not carried; import assigns new ones.
 */
object BackupFormat {

    private const val FORMAT = "keeptix-backup"
    private const val VERSION = 1

    fun encode(reservations: List<Reservation>): ByteArray = buildJsonObject {
        put("format", FORMAT)
        put("version", VERSION)
        put("reservations", buildJsonArray { reservations.forEach { add(it.toJson()) } })
    }.toString().encodeToByteArray()

    fun decode(bytes: ByteArray): List<Reservation> {
        val root = try {
            Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)).jsonObject
        } catch (e: SerializationException) {
            throw BackupException.NotABackup()
        } catch (e: IllegalArgumentException) {
            throw BackupException.NotABackup()
        } catch (e: CharacterCodingException) {
            throw BackupException.NotABackup()
        }
        return try {
            if (root.str("format") != FORMAT) throw BackupException.NotABackup()
            val version = root.getValue("version").jsonPrimitive.int
            if (version != VERSION) throw BackupException.UnsupportedVersion(version)
            root.getValue("reservations").jsonArray.map { it.jsonObject.toReservation() }
        } catch (e: NoSuchElementException) {
            throw BackupException.NotABackup()
        } catch (e: IllegalArgumentException) {
            throw BackupException.NotABackup()
        }
    }

    private fun Reservation.toJson() = buildJsonObject {
        put("title", title)
        put("start", start?.toEpochMilli())
        put("end", end?.toEpochMilli())
        put("venue", venue)
        put("bookingNumber", bookingNumber)
        put("source", source.name)
        put("keepForever", keepForever)
        put("expires", expires?.toEpochMilli())
        put("wipedAt", wipedAt?.toEpochMilli())
        put(
            "codes",
            buildJsonArray {
                codes.forEach { c ->
                    add(
                        buildJsonObject {
                            put("payload", c.payload)
                            put("format", c.format?.name)
                            put("label", c.label)
                            put("preferOriginal", c.preferOriginal)
                            put("original", c.originalPng?.let { Base64.getEncoder().encodeToString(it) })
                        },
                    )
                }
            },
        )
    }

    private fun JsonObject.toReservation() = Reservation(
        id = 0,
        title = str("title") ?: throw BackupException.NotABackup(),
        start = instant("start"),
        end = instant("end"),
        venue = str("venue").orEmpty(),
        bookingNumber = str("bookingNumber").orEmpty(),
        codes = (get("codes") as? JsonArray).orEmpty().map { it.jsonObject.toCode() },
        source = Source.entries.firstOrNull { it.name == str("source") } ?: Source.UNKNOWN,
        keepForever = get("keepForever")?.jsonPrimitive?.boolean ?: false,
        expires = instant("expires"),
        wipedAt = instant("wipedAt"),
    )

    private fun JsonObject.toCode() = Code(
        payload = str("payload") ?: throw BackupException.NotABackup(),
        format = CodeFormat.entries.firstOrNull { it.name == str("format") },
        label = str("label").orEmpty(),
        originalPng = str("original")?.let { Base64.getDecoder().decode(it) },
        preferOriginal = get("preferOriginal")?.jsonPrimitive?.boolean ?: false,
    )

    private fun JsonObject.str(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.instant(key: String): Instant? =
        get(key)?.takeUnless { it is JsonNull }?.jsonPrimitive?.long?.let(Instant::ofEpochMilli)

}
