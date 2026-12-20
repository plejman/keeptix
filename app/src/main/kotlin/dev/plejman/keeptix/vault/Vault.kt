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
import androidx.room.InvalidationTracker
import androidx.room.Room
import androidx.room.withTransaction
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
        dao.insert(reservation.toEntity(), reservation.codes.mapIndexed { i, c -> c.toEntity(position = i) })

    /** The stored reservation that already holds one of [codes] (same payload and format), story 8. */
    suspend fun findDuplicate(codes: List<Code>): Reservation? =
        codes.firstNotNullOfOrNull { dao.reservationWithCode(it.payload, it.format?.name) }?.let { get(it) }

    /** The stored reservation with this booking number, case and spaces ignored, story 9. */
    suspend fun findByBooking(bookingNumber: String): Reservation? =
        bookingNumber.trim().takeIf { it.isNotEmpty() }?.let { dao.reservationWithBooking(it) }?.let { get(it) }

    /** Appends the [codes] the reservation does not hold yet, keeping its details (story 8). */
    suspend fun merge(id: Long, codes: List<Code>) = dao.append(id, codes.map { it.toEntity(position = 0) })

    /** Replaces details and codes of reservation [id], e.g. a rebooked flight (story 9). */
    /** Replaces details and codes; "keep forever" stays as the user set it. */
    suspend fun update(id: Long, reservation: NewReservation) {
        val keep = dao.get(id)?.reservation?.keepForever ?: false
        dao.replace(
            reservation.toEntity().copy(id = id, keepForever = keep || reservation.keepForever),
            reservation.codes.mapIndexed { i, c -> c.toEntity(position = i) },
        )
    }

    suspend fun get(id: Long): Reservation? = dao.get(id)?.toModel()

    /** Not yet ended (see [effectiveEnd]) or undated, soonest first, undated last. */
    fun upcoming(now: Instant): Flow<List<Reservation>> =
        dao.upcoming(now.toEpochMilli(), NO_END_GRACE.toMillis()).map { rows -> rows.map { it.toModel() } }

    suspend fun delete(id: Long) = dao.delete(id)

    /**
     * Adds restored reservations (from a backup), keeping their retention state. One whose code
     * is already stored, or a code-less one with the same title, start and venue, is skipped,
     * so importing twice adds nothing. Returns how many were added.
     */
    suspend fun restore(reservations: List<Reservation>): Int = db.withTransaction {
        reservations.count { r ->
            val held = if (r.codes.isNotEmpty()) findDuplicate(r.codes) != null else dao.countSame(r.title, r.start?.toEpochMilli(), r.venue) > 0
            if (!held) {
                val entity = NewReservation(r.title, r.start, r.end, r.venue, r.bookingNumber, r.codes, r.source, r.keepForever, r.expires)
                    .toEntity().copy(wipedMillis = r.wipedAt?.toEpochMilli())
                dao.insert(entity, r.codes.mapIndexed { i, c -> c.toEntity(position = i) })
            }
            !held
        }
    }

    /** Every reservation, upcoming and archived, soonest first, undated last. */
    fun all(): Flow<List<Reservation>> = dao.all().map { rows -> rows.map { it.toModel() } }

    /** Removes codes, original crops and the booking number; keeps what, where and when (story 32). */
    suspend fun wipe(id: Long, at: Instant) = dao.wipe(id, at.toEpochMilli())

    suspend fun setKeepForever(id: Long, keep: Boolean) = dao.setKeepForever(id, keep)

    /** Calls [listener] after any write to reservations or codes, from any screen. */
    fun onChanged(listener: () -> Unit) {
        db.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(arrayOf("reservation", "code")) {
                override fun onInvalidated(tables: Set<String>) = listener()
            },
        )
    }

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
    keepForever = keepForever,
    expiresMillis = expires?.toEpochMilli(),
)

private fun Code.toEntity(position: Int) =
    CodeEntity(
        reservationId = 0, position = position, payload = payload, format = format?.name, label = label,
        originalPng = originalPng, preferOriginal = preferOriginal,
    )

private fun ReservationWithCodes.toModel(): Reservation {
    return Reservation(
        id = reservation.id,
        title = reservation.title,
        start = reservation.startMillis?.let(Instant::ofEpochMilli),
        end = reservation.endMillis?.let(Instant::ofEpochMilli),
        venue = reservation.venue,
        bookingNumber = reservation.bookingNumber,
        source = Source.entries.firstOrNull { it.name == reservation.source } ?: Source.UNKNOWN,
        keepForever = reservation.keepForever,
        expires = reservation.expiresMillis?.let(Instant::ofEpochMilli),
        wipedAt = reservation.wipedMillis?.let(Instant::ofEpochMilli),
        codes = codes.sortedWith(compareBy({ it.position }, { it.id })).map {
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
