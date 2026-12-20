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
           WHERE startMillis IS NULL OR COALESCE(endMillis, startMillis) >= :nowMillis
           ORDER BY startMillis IS NULL, startMillis, id""",
    )
    fun upcoming(nowMillis: Long): Flow<List<ReservationWithCodes>>

    @Query("DELETE FROM reservation WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    entities = [ReservationEntity::class, CodeEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
internal abstract class VaultDatabase : RoomDatabase() {
    abstract fun reservations(): ReservationDao
}
