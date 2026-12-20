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
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.plejman.keeptix.code.CodeFormat
import java.time.Instant
import java.time.temporal.ChronoUnit.DAYS
import java.time.temporal.ChronoUnit.HOURS
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VaultTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "vault-test-${System.nanoTime()}.db"
    private val now = Instant.parse("2026-12-20T12:00:00Z")
    private lateinit var vault: Vault

    @Before fun open() {
        vault = Vault.open(context, dbName)
    }

    @After fun cleanUp() {
        vault.close()
        context.deleteDatabase(dbName)
    }

    private fun cinema(start: Instant? = now.plus(2, DAYS), payload: String = "FINNKINO-SECRET-4711") = NewReservation(
        title = "Avatar 4",
        start = start,
        end = start?.plus(3, HOURS),
        venue = "Finnkino Plevna, Tampere",
        bookingNumber = "FK-889123",
        codes = listOf(
            Code(payload = payload, format = CodeFormat.QR, label = "Row 7 seat 12"),
            Code(payload = "$payload-B", format = CodeFormat.QR, label = "Row 7 seat 13"),
        ),
        source = Source.MANUAL,
    )

    @Test fun savedReservationReadsBackIdentical() = runTest {
        val draft = cinema()
        val id = vault.save(draft)

        val stored = vault.get(id)!!

        assertEquals(id, stored.id)
        assertEquals(draft, stored.toDraft())
    }

    @Test fun codesReadBackInTheirOrder() = runTest {
        val seats = (1..4).map { Code("SEAT-$it", CodeFormat.QR, "Seat $it") }
        val id = vault.save(cinema().copy(codes = seats))
        assertEquals(seats, vault.get(id)!!.codes)
    }

    @Test fun aSharedCodeFindsTheReservationThatHoldsIt() = runTest {
        val id = vault.save(cinema())
        val other = vault.save(cinema(payload = "OTHER-1").copy(bookingNumber = "X-1"))

        assertEquals(id, vault.findDuplicate(listOf(Code("NEW", CodeFormat.QR, ""), Code("FINNKINO-SECRET-4711-B", CodeFormat.QR, "")))?.id)
        assertEquals(other, vault.findDuplicate(listOf(Code("OTHER-1", CodeFormat.QR, "")))?.id)
        assertNull("same payload, other format", vault.findDuplicate(listOf(Code("OTHER-1", CodeFormat.AZTEC, ""))))
        assertNull(vault.findDuplicate(emptyList()))
    }

    @Test fun mergeAddsOnlyMissingCodesAndKeepsDetails() = runTest {
        val id = vault.save(cinema())
        val before = vault.get(id)!!
        val incoming = listOf(Code("FINNKINO-SECRET-4711", CodeFormat.QR, "dup"), Code("SEAT-14", CodeFormat.QR, "Row 7 seat 14"))

        vault.merge(id, incoming)

        val after = vault.get(id)!!
        assertEquals(before.codes + incoming[1], after.codes)
        assertEquals(before.copy(codes = after.codes), after)
    }

    @Test fun bookingNumberFindsTheReservationIgnoringCaseAndSpaces() = runTest {
        val id = vault.save(cinema())
        assertEquals(id, vault.findByBooking(" fk-889123 ")?.id)
        assertNull(vault.findByBooking("FK-000000"))
        vault.save(cinema().copy(bookingNumber = ""))
        assertNull("a blank booking number never matches", vault.findByBooking(""))
    }

    @Test fun updateReplacesDetailsAndCodesInPlace() = runTest {
        val id = vault.save(cinema())
        val rebooked = cinema(start = now.plus(5, DAYS), payload = "REBOOKED-1").copy(venue = "Finnkino Tennispalatsi", source = Source.SHARED)

        vault.update(id, rebooked)

        assertEquals(rebooked, vault.get(id)!!.toDraft())
        assertEquals(1, vault.upcoming(now).first().size)
    }

    @Test fun reservationSurvivesReopeningTheVault() = runTest {
        val id = vault.save(cinema())
        vault.close()

        vault = Vault.open(context, dbName)

        assertEquals(cinema(), vault.get(id)!!.toDraft())
    }

    @Test fun deletedReservationIsGone() = runTest {
        val id = vault.save(cinema())

        vault.delete(id)

        assertNull(vault.get(id))
        assertEquals(emptyList<Reservation>(), vault.upcoming(now).first())
    }

    @Test fun upcomingListsFutureByStartThenUndatedAndSkipsEnded() = runTest {
        vault.save(cinema(start = now.minus(1, DAYS)).copy(title = "Ended yesterday"))
        vault.save(cinema(start = null).copy(title = "Gym card"))
        vault.save(cinema(start = now.plus(5, DAYS)).copy(title = "Later"))
        vault.save(cinema(start = now.minus(1, HOURS)).copy(title = "Running now"))
        vault.save(cinema(start = now.plus(1, DAYS)).copy(title = "Tomorrow"))

        val titles = vault.upcoming(now).first().map { it.title }

        assertEquals(listOf("Running now", "Tomorrow", "Later", "Gym card"), titles)
    }

    @Test fun anEventWithoutEndStaysUpcomingForTheGracePeriod() = runTest {
        vault.save(cinema(start = now.minus(1, HOURS)).copy(title = "Gig, no end", end = null))
        vault.save(cinema(start = now.minus(4, HOURS)).copy(title = "Old gig, no end", end = null))

        assertEquals(listOf("Gig, no end"), vault.upcoming(now).first().map { it.title })
    }

    @Test fun wipeRemovesCodesAndBookingButKeepsTheLightHistory() = runTest {
        val crop = byteArrayOf(1, 2, 3)
        val id = vault.save(cinema().copy(codes = listOf(Code("SECRET", CodeFormat.QR, "seat", originalPng = crop))))
        val before = vault.get(id)!!

        vault.wipe(id, now)

        val after = vault.get(id)!!
        assertEquals(emptyList<Code>(), after.codes)
        assertEquals("", after.bookingNumber)
        assertEquals(listOf(before.title, before.venue), listOf(after.title, after.venue))
        assertEquals(listOf(before.start, before.end), listOf(after.start, after.end))
        assertEquals(now, after.wipedAt)
        assertNull(vault.findDuplicate(listOf(Code("SECRET", CodeFormat.QR, ""))))
    }

    @Test fun keepForeverAndExpiryReadBack() = runTest {
        val expires = now.plus(90, DAYS)
        val id = vault.save(cinema(start = null).copy(title = "Voucher", expires = expires))
        assertEquals(expires, vault.get(id)!!.expires)

        vault.setKeepForever(id, true)
        vault.update(id, cinema(start = null).copy(title = "Voucher", expires = expires))

        assertEquals(true, vault.get(id)!!.keepForever)
        assertEquals(listOf("Voucher"), vault.all().first().map { it.title })
    }

    @Test fun databaseFileCannotBeOpenedWithoutTheKey() = runTest {
        vault.save(cinema())
        vault.close()
        val file = context.getDatabasePath(dbName)

        assertThrows(SQLiteException::class.java) {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use {
                it.rawQuery("SELECT count(*) FROM sqlite_master", null).use { c -> c.moveToFirst() }
            }
        }
        vault = Vault.open(context, dbName)
    }

    @Test fun originalCropAndUnsupportedFormatReadBackIdentical() = runTest {
        val crop = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47) + "crop-pixels".toByteArray()
        val draft = cinema().copy(codes = listOf(Code("ARENA-990142", format = null, label = "", originalPng = crop, preferOriginal = true)))

        val stored = vault.get(vault.save(draft))!!

        assertEquals(draft, stored.toDraft())
    }

    @Test fun unverifiedPkpassSourceReadsBack() = runTest {
        val id = vault.save(cinema().copy(source = Source.PKPASS_UNVERIFIED))
        assertEquals(Source.PKPASS_UNVERIFIED, vault.get(id)?.source)
    }

    @Test fun reservationWithoutCodeReadsBack() = runTest {
        val draft = cinema().copy(title = "Table for two", codes = emptyList())

        assertEquals(draft, vault.get(vault.save(draft))!!.toDraft())
    }

    @Test fun originalCropIsNotStoredInPlaintext() = runTest {
        val canary = "CROP-CANARY-0xBADC0DE".toByteArray()
        vault.save(cinema().copy(codes = listOf(Code("X", CodeFormat.QR, "", originalPng = canary, preferOriginal = false))))
        vault.close()

        val bytes = context.getDatabasePath(dbName).readBytes()

        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("CROP-CANARY-0xBADC0DE"))
        vault = Vault.open(context, dbName)
    }

    @Test fun codePayloadIsNotStoredInPlaintext() = runTest {
        vault.save(cinema(payload = "PLAINTEXT-CANARY-0xC0FFEE"))
        vault.close()

        val bytes = context.getDatabasePath(dbName).readBytes()

        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("PLAINTEXT-CANARY-0xC0FFEE"))
        vault = Vault.open(context, dbName)
    }
}

private fun Reservation.toDraft() = NewReservation(title, start, end, venue, bookingNumber, codes, source)
