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

import dev.plejman.keeptix.vault.Vault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Export and import of the whole vault as one passphrase-sealed file (PRD stories 35–37). */
class Backup(private val crypto: BackupCrypto = BackupCrypto()) {

    suspend fun export(vault: Vault, passphrase: CharArray): ByteArray {
        val plain = BackupFormat.encode(vault.all().first())
        return try {
            withContext(Dispatchers.Default) { crypto.seal(plain, passphrase) }
        } finally {
            plain.fill(0)
        }
    }

    /** Decrypts and checks everything before writing anything; returns how many were added. */
    suspend fun import(vault: Vault, file: ByteArray, passphrase: CharArray): Int {
        val plain = withContext(Dispatchers.Default) { crypto.open(file, passphrase) }
        val reservations = try {
            BackupFormat.decode(plain)
        } finally {
            plain.fill(0)
        }
        return vault.restore(reservations)
    }
}
