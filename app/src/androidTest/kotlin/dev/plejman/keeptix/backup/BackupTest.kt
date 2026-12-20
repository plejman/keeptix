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

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.NewReservation
import dev.plejman.keeptix.vault.Source
import dev.plejman.keeptix.vault.Vault
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** PRD stories 35, 37: export on one phone, import on a fresh one, nothing lost or doubled. */
@RunWith(AndroidJUnit4::class)
class BackupTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val names = listOf("old-phone", "new-phone").map { "backup-test-$it-${System.nanoTime()}.db" }
    private val oldPhone = Vault.open(context, names[0])
    private val newPhone = Vault.open(context, names[1])
    private val backup = Backup(BackupCrypto(BackupCrypto.Params(memoryKiB = 1024, iterations = 1, parallelism = 1)))
    private val passphrase = "correct horse battery".toCharArray()
    private val t = Instant.parse("2027-01-10T18:00:00Z")

    @After fun cleanUp() {
        oldPhone.close()
        newPhone.close()
        names.forEach(context::deleteDatabase)
    }

    private suspend fun fill() {
        val crop = byteArrayOf(-119, 80, 78, 71, 1, 2, 3)
        oldPhone.save(
            NewReservation(
                "Concert", t, null, "Tampere-talo", "B-77",
                listOf(Code("SEAT-1", CodeFormat.QR, "Row 3", originalPng = crop), Code("SEAT-2", CodeFormat.QR, "Row 3")),
                Source.SHARED, keepForever = true,
            ),
        )
        oldPhone.save(NewReservation("Gym", null, null, "", "", listOf(Code("GYM", CodeFormat.CODE_128, "")), Source.MANUAL, expires = t))
        val old = oldPhone.save(NewReservation("Old show", t.minusSeconds(86_400 * 60), null, "Plevna", "X1", listOf(Code("OLD", CodeFormat.QR, "")), Source.SHARED))
        oldPhone.wipe(old, t)
    }

    private suspend fun Vault.content() = all().first().map { it.copy(id = 0) }.sortedBy { it.title }

    @Test fun exportThenImportOnAFreshPhoneRestoresEverything() = runTest {
        fill()
        val file = backup.export(oldPhone, passphrase)

        assertEquals(3, backup.import(newPhone, file, passphrase))

        assertEquals(oldPhone.content(), newPhone.content())
    }

    @Test fun importingTheSameBackupTwiceAddsNothing() = runTest {
        fill()
        val file = backup.export(oldPhone, passphrase)
        backup.import(newPhone, file, passphrase)

        assertEquals(0, backup.import(newPhone, file, passphrase))

        assertEquals(3, newPhone.all().first().size)
    }

    @Test fun aWrongPassphraseAddsNothing() = runTest {
        fill()
        val file = backup.export(oldPhone, passphrase)

        assertThrows(BackupException.WrongPassphraseOrDamaged::class.java) {
            kotlinx.coroutines.runBlocking { backup.import(newPhone, file, "wrong horse battery".toCharArray()) }
        }

        assertEquals(0, newPhone.all().first().size)
    }
}
