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

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.code.CodeRenderer
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.NewReservation
import dev.plejman.keeptix.vault.Vault
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlinx.coroutines.launch

/** Manual entry form (PRD story 7). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(vault: Vault, onDone: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var venue by rememberSaveable { mutableStateOf("") }
    var booking by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf("") }
    var end by rememberSaveable { mutableStateOf("") }
    var payload by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf(CodeFormat.QR) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New reservation") },
                navigationIcon = { TextButton(onClick = onDone) { Text("Cancel") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Field("Title", title) { title = it }
            Field("Start (yyyy-MM-dd HH:mm, empty = undated)", start) { start = it }
            Field("End (optional)", end) { end = it }
            Field("Venue", venue) { venue = it }
            Field("Booking number", booking) { booking = it }
            Field("Code payload", payload) { payload = it }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodeFormat.entries.forEach { f ->
                    FilterChip(selected = f == format, onClick = { format = f }, label = { Text(f.name) })
                }
            }
            Field("Code label (seat, passenger…)", label) { label = it }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val draft = runCatching {
                        buildDraft(title, start, end, venue, booking, Code(payload.trim(), format, label.trim()))
                    }
                    draft.fold(
                        onSuccess = { scope.launch { vault.save(it); onDone() } },
                        onFailure = { error = it.message },
                    )
                },
            ) { Text("Save") }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

private fun buildDraft(
    title: String,
    start: String,
    end: String,
    venue: String,
    booking: String,
    code: Code,
): NewReservation {
    require(title.isNotBlank()) { "Title is required" }
    require(code.payload.isNotEmpty()) { "Code payload is required" }
    try {
        CodeRenderer().render(code.payload, code.format, width = 400, height = 400)
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("Payload is not a valid ${code.format.name}: ${e.message}", e)
    }
    val startAt = parseTime(start, "Start")
    val endAt = parseTime(end, "End")
    require(endAt == null || startAt != null) { "End needs a start" }
    require(endAt == null || !endAt.isBefore(startAt)) { "End is before start" }
    return NewReservation(title.trim(), startAt, endAt, venue.trim(), booking.trim(), code)
}

private fun parseTime(text: String, field: String): Instant? {
    if (text.isBlank()) return null
    return try {
        LocalDateTime.parse(text.trim(), dateTimeFormat).atZone(ZoneId.systemDefault()).toInstant()
    } catch (_: DateTimeParseException) {
        throw IllegalArgumentException("$field must look like 2026-12-24 18:30")
    }
}
