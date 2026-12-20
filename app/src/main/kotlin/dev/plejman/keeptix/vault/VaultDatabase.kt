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

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "reservation")
internal data class ReservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startMillis: Long?,
    val endMillis: Long?,
    val venue: String,
    val bookingNumber: String,
    /** [Source] name. */
    @ColumnInfo(defaultValue = "UNKNOWN") val source: String,
    @ColumnInfo(defaultValue = "0") val keepForever: Boolean = false,
    val expiresMillis: Long? = null,
    val wipedMillis: Long? = null,
)

@Entity(
    tableName = "code",
    foreignKeys = [
        ForeignKey(
            entity = ReservationEntity::class,
            parentColumns = ["id"],
            childColumns = ["reservationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reservationId")],
)
internal data class CodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reservationId: Long,
    val position: Int,
    val payload: String,
    /** [dev.plejman.keeptix.code.CodeFormat] name; null = shown only as the original. */
    val format: String?,
    val label: String,
    val originalPng: ByteArray? = null,
    @ColumnInfo(defaultValue = "0") val preferOriginal: Boolean = false,
)

internal data class ReservationWithCodes(
    @Embedded val reservation: ReservationEntity,
    @Relation(parentColumn = "id", entityColumn = "reservationId") val codes: List<CodeEntity>,
)

@Dao
internal interface ReservationDao {
    @Insert suspend fun insert(reservation: ReservationEntity): Long
    @Insert suspend fun insert(code: CodeEntity): Long

    @Transaction
    suspend fun insert(reservation: ReservationEntity, codes: List<CodeEntity>): Long {
        val id = insert(reservation)
        codes.forEach { insert(it.copy(reservationId = id)) }
        return id
    }

    @Transaction
    @Query("SELECT * FROM reservation WHERE id = :id")
    suspend fun get(id: Long): ReservationWithCodes?

    @Transaction
    @Query(
        """SELECT * FROM reservation
           WHERE startMillis IS NULL OR COALESCE(endMillis, startMillis + :noEndGraceMillis) >= :nowMillis
           ORDER BY startMillis IS NULL, startMillis, id""",
    )
    fun upcoming(nowMillis: Long, noEndGraceMillis: Long): Flow<List<ReservationWithCodes>>

    @Query("DELETE FROM reservation WHERE id = :id")
    suspend fun delete(id: Long)

    /** `IS` so a null format (original-only code) matches null. */
    @Query("SELECT reservationId FROM code WHERE payload = :payload AND format IS :format ORDER BY reservationId LIMIT 1")
    suspend fun reservationWithCode(payload: String, format: String?): Long?

    @Query("SELECT id FROM reservation WHERE bookingNumber <> '' AND UPPER(TRIM(bookingNumber)) = UPPER(:bookingNumber) ORDER BY id LIMIT 1")
    suspend fun reservationWithBooking(bookingNumber: String): Long?

    @Query("SELECT * FROM code WHERE reservationId = :id")
    suspend fun codesOf(id: Long): List<CodeEntity>

    @Query("DELETE FROM code WHERE reservationId = :id")
    suspend fun deleteCodes(id: Long)

    @Transaction
    @Query("SELECT * FROM reservation ORDER BY startMillis IS NULL, startMillis, id")
    fun all(): Flow<List<ReservationWithCodes>>

    @Query(
        "SELECT COUNT(*) FROM reservation WHERE title = :title AND startMillis IS :startMillis AND venue = :venue",
    )
    suspend fun countSame(title: String, startMillis: Long?, venue: String): Int

    @Query("UPDATE reservation SET keepForever = :keep WHERE id = :id")
    suspend fun setKeepForever(id: Long, keep: Boolean)

    @Query("UPDATE reservation SET bookingNumber = '', wipedMillis = :atMillis WHERE id = :id")
    suspend fun markWiped(id: Long, atMillis: Long)

    /** Codes and their original crops go; title, venue and times stay (story 32). */
    @Transaction
    suspend fun wipe(id: Long, atMillis: Long) {
        deleteCodes(id)
        markWiped(id, atMillis)
    }

    @Update suspend fun update(reservation: ReservationEntity)

    /** Adds [codes] not already held (same payload and format) after the existing ones. */
    @Transaction
    suspend fun append(id: Long, codes: List<CodeEntity>) {
        val held = codesOf(id)
        var next = (held.maxOfOrNull { it.position } ?: -1) + 1
        codes.filter { c -> held.none { it.payload == c.payload && it.format == c.format } }
            .distinctBy { it.payload to it.format }
            .forEach { insert(it.copy(reservationId = id, position = next++)) }
    }

    @Transaction
    suspend fun replace(reservation: ReservationEntity, codes: List<CodeEntity>) {
        update(reservation)
        deleteCodes(reservation.id)
        codes.forEach { insert(it.copy(reservationId = reservation.id)) }
    }
}

@Database(
    entities = [ReservationEntity::class, CodeEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
internal abstract class VaultDatabase : RoomDatabase() {
    abstract fun reservations(): ReservationDao
}
