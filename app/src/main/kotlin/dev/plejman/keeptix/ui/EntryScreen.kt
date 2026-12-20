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
import androidx.compose.material3.Checkbox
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
    /** Save over this reservation instead of adding a new one (story 9). */
    updateId: Long? = null,
    onSaved: () -> Unit = {},
) {
    val zone = ZoneId.systemDefault()
    var title by rememberSaveable { mutableStateOf(prefill?.title?.value.orEmpty()) }
    var venue by rememberSaveable { mutableStateOf(prefill?.venue?.value.orEmpty()) }
    var booking by rememberSaveable { mutableStateOf(prefill?.bookingNumber?.value.orEmpty()) }
    val prefillStart = prefill?.time?.start?.atZone(zone)?.toInstant()?.toEpochMilli()
    var startMillis by rememberSaveable { mutableStateOf(prefillStart) }
    var endMillis by rememberSaveable { mutableStateOf(prefill?.time?.end?.atZone(zone)?.toInstant()?.toEpochMilli()) }
    var expiresMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    val start = startMillis?.let(Instant::ofEpochMilli)
    val end = endMillis?.let(Instant::ofEpochMilli)
    var payload by rememberSaveable { mutableStateOf("") }
    val seats = prefill?.seats?.value.orEmpty()
    var label by rememberSaveable { mutableStateOf(seats) }
    var format by rememberSaveable { mutableStateOf(CodeFormat.QR) }
    // One label and one keep/skip switch per found code; ArrayList so the state survives rotation.
    var labels by rememberSaveable { mutableStateOf(ArrayList(found.indices.map { i -> defaultLabel(seats, i, found.size) })) }
    var kept by rememberSaveable { mutableStateOf(ArrayList(found.map { true })) }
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
                Text("No date: kept until it expires or you delete it (season pass, gift card)", style = MaterialTheme.typography.bodySmall)
                DateTimeField(
                    label = "Expires (optional)", value = expiresMillis?.let(Instant::ofEpochMilli), initial = null,
                    onChange = { expiresMillis = it.toEpochMilli() },
                    onClear = { expiresMillis = null },
                )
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
                Field("Code label (seat, passenger…)", label, check = needsCheck(prefill?.seats, label)) { label = it }
            } else {
                FoundCodes(
                    found, labels, kept,
                    checkFirst = found.size == 1 && needsCheck(prefill?.seats, labels[0]),
                    onLabel = { i, v -> labels = ArrayList(labels).also { it[i] = v } },
                    onKeep = { i, v -> kept = ArrayList(kept).also { it[i] = v } },
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val draft = runCatching {
                        val codes = if (found.isEmpty()) {
                            listOfNotNull(payload.trim().takeIf { it.isNotEmpty() }?.let { Code(it, format, label.trim()) })
                        } else {
                            found.indices.filter { kept[it] }.map { i ->
                                found[i].let { Code(it.payload.orEmpty(), it.format, labels[i].trim(), it.originalPng, it.preferOriginal) }
                            }
                        }
                        buildDraft(title, start, end, venue, booking, codes, source, validatePayload = found.isEmpty())
                            .copy(expires = expiresMillis?.takeIf { start == null }?.let(Instant::ofEpochMilli))
                    }
                    draft.fold(
                        onSuccess = { scope.launch { if (updateId != null) vault.update(updateId, it) else vault.save(it); onSaved(); onDone() } },
                        onFailure = { error = it.message },
                    )
                },
            ) { Text("Save") }
        }
    }
}

/** Every code found in the shared item, each with its own label; all kept unless switched off (stories 10, 11). */
@Composable
private fun FoundCodes(
    found: List<DraftCode>,
    labels: List<String>,
    kept: List<Boolean>,
    checkFirst: Boolean,
    onLabel: (Int, String) -> Unit,
    onKeep: (Int, Boolean) -> Unit,
) {
    Text(if (found.size == 1) "Code found" else "${found.size} codes found: all are saved to this reservation")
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(thumb, contentDescription = "Code ${i + 1}", modifier = Modifier.size(88.dp).background(Color.White))
            Column(Modifier.weight(1f)) {
                Field("Label (seat, passenger…)", labels[i], check = i == 0 && checkFirst) { onLabel(i, it) }
                Text(code.format?.name ?: "Original only", style = MaterialTheme.typography.labelMedium)
            }
            if (found.size > 1) Checkbox(checked = kept[i], onCheckedChange = { onKeep(i, it) })
        }
    }
}

/** One code takes the ticket's seat text; several are numbered so each can be told apart. */
internal fun defaultLabel(seats: String, index: Int, count: Int) = when {
    count == 1 -> seats
    seats.isEmpty() -> "Ticket ${index + 1}"
    else -> "$seats · ${index + 1}/$count"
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
    codes: List<Code>,
    source: Source,
    validatePayload: Boolean,
): NewReservation {
    require(title.isNotBlank()) { "Title is required" }
    if (validatePayload) codes.forEach { code ->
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
    return NewReservation(title.trim(), startAt, endAt, venue.trim(), booking.trim(), codes, source)
}
