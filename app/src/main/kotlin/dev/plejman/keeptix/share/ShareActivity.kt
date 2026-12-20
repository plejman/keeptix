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
package dev.plejman.keeptix.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.plejman.keeptix.KeeptixApp
import dev.plejman.keeptix.extract.BitmapPage
import dev.plejman.keeptix.extract.Draft
import dev.plejman.keeptix.extract.MlKitScanner
import dev.plejman.keeptix.extract.MlKitTextRecognizer
import dev.plejman.keeptix.extract.PassExtractor
import dev.plejman.keeptix.lock.LockGate
import dev.plejman.keeptix.pkpass.PkpassParser
import dev.plejman.keeptix.pkpass.PkpassRejected
import dev.plejman.keeptix.ui.EntryScreen
import dev.plejman.keeptix.ui.KeeptixTheme
import dev.plejman.keeptix.ui.defaultLabel
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Vault
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Share-sheet entry for screenshots and PDF tickets (PRD stories 1, 2, 5). Exported, so it
 * sits behind the same [LockGate] as the launcher (story 28): nothing is read before unlock.
 */
class ShareActivity : FragmentActivity() {

    private sealed interface State {
        data object Working : State
        class Failed(val message: String) : State
        class Ready(val draft: Draft, val match: Match = Match.None) : State
    }

    /** What the vault already holds for a shared item, asked about before review (stories 8, 9). */
    private sealed interface Match {
        data object None : Match
        class Duplicate(val existing: Reservation, val newCodes: List<Code>) : Match
        class SameBooking(val existing: Reservation) : Match
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val app = application as KeeptixApp
        val uri = sharedUri(intent)
        val text = sharedText(intent)

        setContent {
            KeeptixTheme {
                LockGate(app.lockSession, this) {
                    val state by produceState<State>(State.Working, uri, text) {
                        val extracted = when {
                            uri != null -> extract(uri)
                            text != null -> State.Ready(PassExtractor<BitmapPage>(scanner = { emptyList() }, today = LocalDate.now()).extractText(text))
                            else -> State.Failed("Nothing was shared")
                        }
                        value = if (extracted is State.Ready) State.Ready(extracted.draft, app.vault.match(extracted.draft)) else extracted
                    }
                    when (val s = state) {
                        State.Working -> Centered { CircularProgressIndicator(); Text("Looking for codes…") }
                        is State.Failed -> Centered {
                            Text(s.message, color = MaterialTheme.colorScheme.error)
                            Button(onClick = ::finish) { Text("Close") }
                        }
                        is State.Ready -> {
                            var reviewing by remember(s) { mutableStateOf(s.match == Match.None) }
                            var updateId by remember(s) { mutableStateOf<Long?>(null) }
                            if (!reviewing) {
                                MatchPrompt(
                                    s.match,
                                    onMerge = { d -> merge(app.vault, d) },
                                    onUpdate = { id -> updateId = id; reviewing = true },
                                    onSaveNew = { reviewing = true },
                                    onCancel = ::finish,
                                )
                            } else {
                                EntryScreen(
                                    vault = app.vault,
                                    found = s.draft.codes,
                                    prefill = s.draft.fields,
                                    source = s.draft.source,
                                    updateId = updateId,
                                    heading = if (updateId != null) "Review & update" else "Review & save",
                                    notice = if (s.draft.codes.isEmpty()) "No code found: type it in, or save without one." else null,
                                    onDone = ::finish,
                                    onSaved = {
                                        Toast.makeText(this, if (updateId != null) "Updated in Keeptix" else "Saved to Keeptix", Toast.LENGTH_SHORT).show()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun merge(vault: Vault, duplicate: Match.Duplicate) {
        lifecycleScope.launch {
            vault.merge(duplicate.existing.id, duplicate.newCodes)
            Toast.makeText(this@ShareActivity, "Added to ${duplicate.existing.title}", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    /** Same code first (it is the same ticket), then the same booking number (a rebooking). */
    private suspend fun Vault.match(draft: Draft): Match {
        val seats = draft.fields.seats?.value.orEmpty()
        val codes = draft.codes.mapIndexedNotNull { i, c ->
            c.payload?.let { Code(it, c.format, defaultLabel(seats, i, draft.codes.size), c.originalPng, c.preferOriginal) }
        }
        findDuplicate(codes)?.let { existing ->
            val held = existing.codes.map { it.payload to it.format }.toSet()
            return Match.Duplicate(existing, codes.filter { (it.payload to it.format) !in held })
        }
        draft.fields.bookingNumber?.value?.let { findByBooking(it) }?.let { return Match.SameBooking(it) }
        return Match.None
    }

    @Composable
    private fun MatchPrompt(
        match: Match,
        onMerge: (Match.Duplicate) -> Unit,
        onUpdate: (Long) -> Unit,
        onSaveNew: () -> Unit,
        onCancel: () -> Unit,
    ) = Centered {
        when (match) {
            is Match.Duplicate -> {
                Text("Already saved as “${match.existing.title}”", style = MaterialTheme.typography.titleMedium)
                if (match.newCodes.isEmpty()) {
                    Text("Every code in this item is already there.")
                    Button(onClick = onCancel) { Text("Close") }
                } else {
                    Text("This item has ${match.newCodes.size} more code(s).")
                    Button(onClick = { onMerge(match) }) { Text("Add them to it") }
                }
                TextButton(onClick = onSaveNew) { Text("Keep both") }
            }
            is Match.SameBooking -> {
                Text("Booking ${match.existing.bookingNumber} is saved as “${match.existing.title}”", style = MaterialTheme.typography.titleMedium)
                Text("Update it with this item, e.g. after a rebooking?")
                Button(onClick = { onUpdate(match.existing.id) }) { Text("Update existing") }
                TextButton(onClick = onSaveNew) { Text("Save as new") }
            }
            Match.None -> Unit
        }
        TextButton(onClick = onCancel) { Text("Cancel") }
    }

    private suspend fun extract(uri: Uri): State = withContext(Dispatchers.Default) {
        try {
            val loader = SharedItemLoader(this@ShareActivity)
            val bytes = loader.read(uri)
            if (loader.isZip(bytes)) return@withContext State.Ready(PkpassParser().parse(bytes))
            val pages = loader.pages(bytes)
            try {
                MlKitScanner().use { scanner ->
                    MlKitTextRecognizer().use { recognizer ->
                        State.Ready(PassExtractor(scanner, recognizer, today = LocalDate.now()).extract(pages))
                    }
                }
            } finally {
                pages.forEach { it.bitmap.recycle() }
            }
        } catch (e: ShareTooLarge) {
            State.Failed(e.message.orEmpty())
        } catch (e: UnsupportedShare) {
            State.Failed(e.message.orEmpty())
        } catch (e: PkpassRejected) {
            State.Failed(e.message.orEmpty())
        } catch (e: SecurityException) {
            State.Failed("Keeptix was not allowed to read the shared file")
        } catch (e: Exception) {
            // ML Kit or rendering failures must not take the app down: say so instead.
            State.Failed("Keeptix could not read this item")
        }
    }

    /** Shared plain text (story 3), capped like files are. */
    private fun sharedText(intent: Intent?): String? =
        intent?.takeIf { it.action == Intent.ACTION_SEND && it.type == "text/plain" }
            ?.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.take(MAX_TEXT_CHARS)?.takeIf { it.isNotBlank() }

    private fun sharedUri(intent: Intent?): Uri? =
        intent?.takeIf { it.action == Intent.ACTION_SEND }
            ?.let { IntentCompat.getParcelableExtra(it, Intent.EXTRA_STREAM, Uri::class.java) }
}

private const val MAX_TEXT_CHARS = 100_000

@Composable
private fun Centered(content: @Composable () -> Unit) {
    // Surface sets the theme's background and content colour; without it text is black on dark.
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) { content() }
    }
}
