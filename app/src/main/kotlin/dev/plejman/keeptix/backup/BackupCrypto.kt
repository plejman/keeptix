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

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

sealed class BackupException(message: String) : Exception(message) {
    class NotABackup : BackupException("This is not a Keeptix backup")
    class UnsupportedVersion(version: Int) : BackupException("This backup was made by a newer Keeptix (format $version)")
    class WrongPassphraseOrDamaged : BackupException("Wrong passphrase, or the file is damaged")
}

/**
 * Backup file format (PRD stories 35–37), version 1:
 *
 * `"KTXB"` | version (1 byte) | Argon2id memory KiB, iterations (2 × int32 BE) | parallelism (1 byte)
 * | salt (16) | GCM nonce (12) | AES-256-GCM ciphertext + 16-byte tag
 *
 * The key is Argon2id(passphrase, salt). The whole header is GCM associated data, so any
 * change to it, like any change to the ciphertext, fails authentication. KDF parameters read
 * from a file are bounded before use, so a crafted file cannot make the phone derive for hours.
 */
class BackupCrypto(private val params: Params = Params()) {

    data class Params(val memoryKiB: Int = 64 * 1024, val iterations: Int = 3, val parallelism: Int = 1)

    fun seal(plaintext: ByteArray, passphrase: CharArray): ByteArray {
        val salt = random(SALT)
        val nonce = random(NONCE)
        val header = ByteBuffer.allocate(HEADER)
            .put(MAGIC).put(VERSION.toByte())
            .putInt(params.memoryKiB).putInt(params.iterations).put(params.parallelism.toByte())
            .put(salt).put(nonce)
            .array()
        val key = derive(passphrase, salt, params)
        try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(header)
            return header + cipher.doFinal(plaintext)
        } finally {
            key.fill(0)
        }
    }

    fun open(file: ByteArray, passphrase: CharArray): ByteArray {
        if (file.size < MAGIC.size + 1 || !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw BackupException.NotABackup()
        val version = file[MAGIC.size].toInt() and 0xFF
        if (version != VERSION) throw BackupException.UnsupportedVersion(version)
        if (file.size < HEADER + TAG_BITS / 8) throw BackupException.NotABackup()

        val buffer = ByteBuffer.wrap(file, MAGIC.size + 1, HEADER - MAGIC.size - 1)
        val stored = Params(memoryKiB = buffer.int, iterations = buffer.int, parallelism = buffer.get().toInt() and 0xFF)
        if (stored.memoryKiB !in MEMORY_KIB || stored.iterations !in ITERATIONS || stored.parallelism !in PARALLELISM) {
            throw BackupException.NotABackup()
        }
        val salt = ByteArray(SALT).also { buffer.get(it) }
        val nonce = ByteArray(NONCE).also { buffer.get(it) }

        val key = derive(passphrase, salt, stored)
        try {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            cipher.updateAAD(file, 0, HEADER)
            return cipher.doFinal(file, HEADER, file.size - HEADER)
        } catch (e: GeneralSecurityException) {
            throw BackupException.WrongPassphraseOrDamaged()
        } finally {
            key.fill(0)
        }
    }

    private fun derive(passphrase: CharArray, salt: ByteArray, p: Params): ByteArray {
        val generator = Argon2BytesGenerator()
        generator.init(
            Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withSalt(salt)
                .withMemoryAsKB(p.memoryKiB)
                .withIterations(p.iterations)
                .withParallelism(p.parallelism)
                .build(),
        )
        return ByteArray(KEY).also { generator.generateBytes(passphrase, it) }
    }

    private fun random(n: Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }

    private companion object {
        val MAGIC = "KTXB".encodeToByteArray()
        const val VERSION = 1
        const val SALT = 16
        const val NONCE = 12
        const val KEY = 32
        const val TAG_BITS = 128
        const val AES_GCM = "AES/GCM/NoPadding"
        val HEADER = MAGIC.size + 1 + 4 + 4 + 1 + SALT + NONCE
        val MEMORY_KIB = 1024..256 * 1024
        val ITERATIONS = 1..10
        val PARALLELISM = 1..4
    }
}
