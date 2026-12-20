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

package dev.plejman.keeptix.vault

import android.content.Context
import androidx.room.Room
import dev.plejman.keeptix.code.CodeFormat
import java.io.Closeable
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * The only gateway to persistent data (PRD module `Vault`). Everything is stored in a
 * SQLCipher database whose key never touches disk unwrapped (see [DatabaseKey]).
 */
class Vault private constructor(private val db: VaultDatabase) : Closeable {

    private val dao = db.reservations()

    suspend fun save(reservation: NewReservation): Long =
        dao.insert(reservation.toEntity(), listOfNotNull(reservation.code?.toEntity(position = 0)))

    suspend fun get(id: Long): Reservation? = dao.get(id)?.toModel()

    /** Not yet ended (or undated), soonest first, undated last. */
    fun upcoming(now: Instant): Flow<List<Reservation>> =
        dao.upcoming(now.toEpochMilli()).map { rows -> rows.map { it.toModel() } }

    suspend fun delete(id: Long) = dao.delete(id)

    override fun close() = db.close()

    companion object {
        const val DEFAULT_NAME = "keeptix.db"

        init {
            System.loadLibrary("sqlcipher")
        }

        fun open(context: Context, name: String = DEFAULT_NAME): Vault {
            val app = context.applicationContext
            val factory = SupportOpenHelperFactory(rawKeyPassphrase(DatabaseKey(app).get()))
            val db = Room.databaseBuilder(app, VaultDatabase::class.java, name)
                .openHelperFactory(factory)
                .build()
            return Vault(db)
        }

        /** SQLCipher raw-key syntax `x'<hex>'`: the random key is used directly, skipping PBKDF2. */
        private fun rawKeyPassphrase(key: ByteArray): ByteArray =
            ("x'" + key.joinToString("") { "%02x".format(it) } + "'").toByteArray(Charsets.US_ASCII)
                .also { key.fill(0) }
    }
}

private fun NewReservation.toEntity() = ReservationEntity(
    title = title,
    startMillis = start?.toEpochMilli(),
    endMillis = end?.toEpochMilli(),
    venue = venue,
    bookingNumber = bookingNumber,
    source = source.name,
)

private fun Code.toEntity(position: Int) =
    CodeEntity(
        reservationId = 0, position = position, payload = payload, format = format?.name, label = label,
        originalPng = originalPng, preferOriginal = preferOriginal,
    )

private fun ReservationWithCodes.toModel(): Reservation {
    val code = codes.minByOrNull { it.position }
    return Reservation(
        id = reservation.id,
        title = reservation.title,
        start = reservation.startMillis?.let(Instant::ofEpochMilli),
        end = reservation.endMillis?.let(Instant::ofEpochMilli),
        venue = reservation.venue,
        bookingNumber = reservation.bookingNumber,
        source = Source.entries.firstOrNull { it.name == reservation.source } ?: Source.UNKNOWN,
        code = code?.let {
            Code(
                payload = it.payload,
                format = it.format?.let(CodeFormat::valueOf),
                label = it.label,
                originalPng = it.originalPng,
                preferOriginal = it.preferOriginal,
            )
        },
    )
}
