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

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** PRD stories 35–37: one file, sealed with a passphrase; any change or wrong passphrase is refused. */
class BackupCryptoTest {

    private val crypto = BackupCrypto(BackupCrypto.Params(memoryKiB = 1024, iterations = 1, parallelism = 1))
    private val data = "reservations and original images".encodeToByteArray()
    private val passphrase = "correct horse battery".toCharArray()

    @Test fun `round trip returns the same bytes`() =
        assertArrayEquals(data, crypto.open(crypto.seal(data, passphrase), passphrase))

    @Test fun `the plaintext does not appear in the file`() {
        val sealed = crypto.seal(data, passphrase).decodeToString()
        assertEquals(false, "reservations" in sealed)
    }

    @Test fun `two exports of the same data differ`() =
        assertNotEquals(crypto.seal(data, passphrase).toList(), crypto.seal(data, passphrase).toList())

    @Test fun `a wrong passphrase is refused`() {
        val sealed = crypto.seal(data, passphrase)
        assertThrows(BackupException.WrongPassphraseOrDamaged::class.java) { crypto.open(sealed, "wrong horse battery".toCharArray()) }
    }

    @Test fun `a changed byte anywhere is refused`() {
        val sealed = crypto.seal(data, passphrase)
        for (i in sealed.indices) {
            val tampered = sealed.copyOf().also { it[i] = (it[i].toInt() xor 1).toByte() }
            assertThrows("byte $i", BackupException::class.java) { crypto.open(tampered, passphrase) }
        }
    }

    @Test fun `a truncated file is refused`() {
        val sealed = crypto.seal(data, passphrase)
        for (n in listOf(0, 3, 10, sealed.size - 1)) {
            assertThrows("$n bytes", BackupException::class.java) { crypto.open(sealed.copyOf(n), passphrase) }
        }
    }

    @Test fun `an unknown version is refused as such`() {
        val sealed = crypto.seal(data, passphrase).also { it[4] = 99 }
        assertThrows(BackupException.UnsupportedVersion::class.java) { crypto.open(sealed, passphrase) }
    }

    @Test fun `something that is not a Keeptix backup is refused as such`() {
        assertThrows(BackupException.NotABackup::class.java) { crypto.open("%PDF-1.7 hello world, long enough".encodeToByteArray(), passphrase) }
    }

    @Test fun `absurd KDF parameters in a file are refused before deriving`() {
        val huge = BackupCrypto(BackupCrypto.Params(memoryKiB = 1024, iterations = 1, parallelism = 1)).seal(data, passphrase)
        // memoryKiB field (big-endian int right after magic + version) set to 2^30 KiB
        huge[5] = 0x40; huge[6] = 0; huge[7] = 0; huge[8] = 0
        assertThrows(BackupException.NotABackup::class.java) { crypto.open(huge, passphrase) }
    }
}
