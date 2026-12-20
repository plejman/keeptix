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

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import dev.plejman.keeptix.extract.DraftCode
import dev.plejman.keeptix.extract.ExtractedFields
import dev.plejman.keeptix.extract.Field
import java.time.ZoneId
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.code.CodeRenderer
import dev.plejman.keeptix.code.toBitmap
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.NewReservation
import dev.plejman.keeptix.vault.Source
import dev.plejman.keeptix.vault.Vault
import java.time.Instant
import kotlinx.coroutines.launch

/**
 * Manual entry form (PRD story 7), and the review & save screen for a shared item (story 5):
 * with [found] codes the user picks one of them instead of typing a payload.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    vault: Vault,
    onDone: () -> Unit,
    found: List<DraftCode> = emptyList(),
    heading: String = "New reservation",
    notice: String? = null,
    prefill: ExtractedFields? = null,
    source: Source = Source.MANUAL,
    onSaved: () -> Unit = {},
) {
    val zone = ZoneId.systemDefault()
    var title by rememberSaveable { mutableStateOf(prefill?.title?.value.orEmpty()) }
    var venue by rememberSaveable { mutableStateOf(prefill?.venue?.value.orEmpty()) }
    var booking by rememberSaveable { mutableStateOf(prefill?.bookingNumber?.value.orEmpty()) }
    val prefillStart = prefill?.time?.start?.atZone(zone)?.toInstant()?.toEpochMilli()
    var startMillis by rememberSaveable { mutableStateOf(prefillStart) }
    var endMillis by rememberSaveable { mutableStateOf(prefill?.time?.end?.atZone(zone)?.toInstant()?.toEpochMilli()) }
    val start = startMillis?.let(Instant::ofEpochMilli)
    val end = endMillis?.let(Instant::ofEpochMilli)
    var payload by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf(prefill?.seats?.value.orEmpty()) }
    var format by rememberSaveable { mutableStateOf(CodeFormat.QR) }
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(heading) },
                navigationIcon = { TextButton(onClick = onDone) { Text("Cancel") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Field("Title", title, check = needsCheck(prefill?.title, title)) { title = it }
            DateTimeField(
                label = "Starts", value = start, initial = null,
                onChange = { startMillis = it.toEpochMilli() },
                onClear = { startMillis = null; endMillis = null },
            )
            if (prefill?.time?.certain == false && startMillis == prefillStart) CheckHint()
            if (start == null) {
                Text("No date: kept until you delete it (season pass, gift card)", style = MaterialTheme.typography.bodySmall)
            } else {
                DateTimeField(
                    label = "Ends (optional)", value = end, initial = start,
                    onChange = { endMillis = it.toEpochMilli() },
                    onClear = { endMillis = null },
                )
            }
            Field("Venue", venue, check = needsCheck(prefill?.venue, venue)) { venue = it }
            Field("Booking number", booking, check = needsCheck(prefill?.bookingNumber, booking)) { booking = it }
            if (found.isEmpty()) {
                Field("Code payload (empty = no code)", payload) { payload = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodeFormat.entries.forEach { f ->
                        FilterChip(selected = f == format, onClick = { format = f }, label = { Text(f.name) })
                    }
                }
            } else {
                FoundCodes(found, picked) { picked = it }
            }
            Field("Code label (seat, passenger…)", label, check = needsCheck(prefill?.seats, label)) { label = it }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val draft = runCatching {
                        val code = found.getOrNull(picked)?.let {
                            Code(it.payload.orEmpty(), it.format, label.trim(), it.originalPng, it.preferOriginal)
                        } ?: payload.trim().takeIf { it.isNotEmpty() }?.let { Code(it, format, label.trim()) }
                        buildDraft(title, start, end, venue, booking, code, source, validatePayload = found.isEmpty())
                    }
                    draft.fold(
                        onSuccess = { scope.launch { vault.save(it); onSaved(); onDone() } },
                        onFailure = { error = it.message },
                    )
                },
            ) { Text("Save") }
        }
    }
}

/** Thumbnails of the codes found in the shared item; the selected one is saved. */
@Composable
private fun FoundCodes(found: List<DraftCode>, picked: Int, onPick: (Int) -> Unit) {
    Text(if (found.size == 1) "Code found" else "${found.size} codes found: pick one to save")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        found.forEachIndexed { i, code ->
            val thumb = remember(code) {
                val png = code.originalPng
                if (png != null) {
                    BitmapFactory.decodeByteArray(png, 0, png.size).asImageBitmap()
                } else {
                    // A .pkpass carries the payload, not a picture: show the regenerated code.
                    CodeRenderer().render(code.payload.orEmpty(), checkNotNull(code.format), 0, 0).toBitmap().asImageBitmap()
                }
            }
            val border = if (i == picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Column(
                Modifier.border(3.dp, border).clickable { onPick(i) }.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(thumb, contentDescription = "Code ${i + 1}", modifier = Modifier.size(120.dp).background(Color.White))
                Text(code.format?.name ?: "Original only", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** A guessed value the user has not touched yet is highlighted (story 6). */
private fun needsCheck(field: Field<String>?, current: String) = field != null && !field.certain && current == field.value

@Composable
private fun CheckHint() =
    Text("Check this: guessed from the ticket", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)

@Composable
private fun Field(label: String, value: String, check: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange,
        label = { Text(label) },
        singleLine = true,
        supportingText = if (check) ({ CheckHint() }) else null,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun buildDraft(
    title: String,
    startAt: Instant?,
    endAt: Instant?,
    venue: String,
    booking: String,
    code: Code?,
    source: Source,
    validatePayload: Boolean,
): NewReservation {
    require(title.isNotBlank()) { "Title is required" }
    if (validatePayload && code != null) {
        // Typed by hand: it must be a valid payload for the chosen format. Scanned codes
        // are kept as found; the code screen decides whether to regenerate them.
        val format = checkNotNull(code.format) { "Manual entry always picks a format" }
        try {
            CodeRenderer().render(code.payload, format, width = 400, height = 400)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Payload is not a valid ${format.name}: ${e.message}", e)
        }
    }
    require(endAt == null || startAt != null) { "End needs a start" }
    require(endAt == null || !endAt.isBefore(startAt)) { "End is before start" }
    return NewReservation(title.trim(), startAt, endAt, venue.trim(), booking.trim(), code, source)
}
