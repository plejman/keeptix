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

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Reservations saved by older versions survive each upgrade unchanged. */
@RunWith(AndroidJUnit4::class)
class VaultMigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VaultDatabase::class.java)

    @Test fun version1CodesMigrateWithoutOriginalAndRegenerated() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL("INSERT INTO reservation (id, title, startMillis, endMillis, venue, bookingNumber) VALUES (1, 'Gym', NULL, NULL, '', '')")
            db.execSQL("INSERT INTO code (id, reservationId, position, payload, format, label) VALUES (1, 1, 0, 'GYM-4711', 'QR', 'Card')")
        }

        helper.runMigrationsAndValidate(dbName, 2, true).use { db ->
            db.query("SELECT payload, format, label, originalPng IS NULL, preferOriginal FROM code").use { c ->
                c.moveToFirst()
                assertEquals(listOf("GYM-4711", "QR", "Card", "1", "0"), (0 until 5).map(c::getString))
            }
        }
    }

    @Test fun version2ReservationsMigrateWithUnknownSource() {
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL("INSERT INTO reservation (id, title, startMillis, endMillis, venue, bookingNumber) VALUES (1, 'Gym', NULL, NULL, '', '')")
        }

        helper.runMigrationsAndValidate(dbName, 3, true).use { db ->
            db.query("SELECT title, source FROM reservation").use { c ->
                c.moveToFirst()
                assertEquals(listOf("Gym", "UNKNOWN"), (0 until 2).map(c::getString))
            }
        }
    }

    @Test fun version3ReservationsMigrateNotKeptUndatedAndIntact() {
        helper.createDatabase(dbName, 3).use { db ->
            db.execSQL("INSERT INTO reservation (id, title, startMillis, endMillis, venue, bookingNumber, source) VALUES (1, 'Gym', NULL, NULL, '', 'B1', 'MANUAL')")
        }

        helper.runMigrationsAndValidate(dbName, 4, true).use { db ->
            db.query("SELECT keepForever, expiresMillis IS NULL, wipedMillis IS NULL, bookingNumber FROM reservation").use { c ->
                c.moveToFirst()
                assertEquals(listOf("0", "1", "1", "B1"), (0 until 4).map(c::getString))
            }
        }
    }
}
