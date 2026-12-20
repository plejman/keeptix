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
package dev.plejman.keeptix.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.plejman.keeptix.backup.Backup
import dev.plejman.keeptix.backup.BackupException
import dev.plejman.keeptix.vault.Vault
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val MIN_PASSPHRASE = 12

/** Backup export and import (PRD stories 35–37). The file is sealed before it leaves the vault. */
@Composable
fun BackupSection(vault: Vault, backup: Backup = remember { Backup() }) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var sealed by remember { mutableStateOf<ByteArray?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }

    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val bytes = sealed
        if (uri != null && bytes != null) {
            scope.launch {
                status = runCatching { withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) } } }
                    .fold({ "Backup saved" }, { "Could not save the backup" })
            }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importUri = uri
            dialog = Dialog.IMPORT
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Backup", style = MaterialTheme.typography.titleMedium)
        Text(
            "One file with all reservations, codes and original images, encrypted with a passphrase you choose. " +
                "Keeptix never uploads it; you save or share it yourself.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { dialog = Dialog.EXPORT }) { Text("Export backup") }
            OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }) { Text("Import backup") }
        }
        sealed?.let { bytes ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { saveAs.launch(fileName()) }) { Text("Save as file…") }
                OutlinedButton(onClick = { share(context, bytes) }) { Text("Share…") }
            }
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }

    when (dialog) {
        Dialog.EXPORT -> PassphraseDialog(
            title = "Export backup",
            confirmTwice = true,
            onDismiss = { dialog = null },
            onConfirm = { passphrase ->
                dialog = null
                status = "Encrypting…"
                scope.launch {
                    sealed = backup.export(vault, passphrase).also { passphrase.fill(' ') }
                    status = "Backup ready: save it or share it"
                }
            },
        )
        Dialog.IMPORT -> PassphraseDialog(
            title = "Import backup",
            confirmTwice = false,
            onDismiss = { dialog = null },
            onConfirm = { passphrase ->
                dialog = null
                val uri = importUri ?: return@PassphraseDialog
                status = "Decrypting…"
                scope.launch {
                    status = try {
                        val file = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes(MAX_FILE) } }
                        val added = backup.import(vault, file, passphrase)
                        "Imported $added reservation${if (added == 1) "" else "s"}" + if (added == 0) " (all were already here)" else ""
                    } catch (e: BackupException) {
                        e.message
                    } catch (e: java.io.IOException) {
                        "Could not read the file"
                    } finally {
                        passphrase.fill(' ')
                    }
                }
            },
        )
        null -> Unit
    }
}

private enum class Dialog { EXPORT, IMPORT }

private const val MAX_FILE = 256 * 1024 * 1024

/** Reads at most [limit] bytes; a bigger file is not a Keeptix backup (minSdk 31: no readNBytes). */
private fun java.io.InputStream.readBytes(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = read(buffer)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > limit) throw BackupException.NotABackup()
        out.write(buffer, 0, n)
    }
}

private fun fileName() = "keeptix-backup-${LocalDate.now()}.ktxb"

/** Hands the sealed file to another app (e.g. Bitwarden Send) through a read-once content URI. */
private fun share(context: Context, bytes: ByteArray) {
    val dir = File(context.cacheDir, "backup").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, fileName()).apply { writeBytes(bytes) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.backup", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/octet-stream")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Share backup"))
}

@Composable
private fun PassphraseDialog(title: String, confirmTwice: Boolean, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    val ok = if (confirmTwice) first.length >= MIN_PASSPHRASE && first == second else first.isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmTwice) {
                    Text(
                        "If you forget this passphrase, the backup cannot be opened by anyone, including you. " +
                            "Use at least $MIN_PASSPHRASE characters and store it in your password manager.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                PassphraseField("Passphrase", first) { first = it }
                if (confirmTwice) {
                    PassphraseField("Repeat passphrase", second) { second = it }
                    if (second.isNotEmpty() && first != second) Text("The passphrases differ", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onConfirm(first.toCharArray()) }) { Text(if (confirmTwice) "Encrypt" else "Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PassphraseField(label: String, value: String, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(label) },
    singleLine = true,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
)
