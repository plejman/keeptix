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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Material's date picker works in UTC midnights; combine with a local wall-clock time. */
internal fun pickedInstant(dateUtcMillis: Long, hour: Int, minute: Int, zone: ZoneId): Instant =
    Instant.ofEpochMilli(dateUtcMillis).atOffset(ZoneOffset.UTC).toLocalDate()
        .atTime(hour, minute).atZone(zone).toInstant()

/** The UTC midnight the date picker needs to show [instant]'s local day. */
internal fun pickerDateMillis(instant: Instant, zone: ZoneId): Long =
    LocalDate.ofInstant(instant, zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Tap → calendar → clock. [value] null = not set; [onClear] null hides the Clear button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(label: String, value: Instant?, initial: Instant?, onChange: (Instant) -> Unit, onClear: (() -> Unit)?) {
    val zone = ZoneId.systemDefault()
    var step by remember { mutableStateOf(Step.NONE) }
    var pickedDate by remember { mutableLongStateOf(0L) }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { step = Step.DATE }, modifier = Modifier.weight(1f)) {
            Text(value?.let { "$label: ${it.display()}" } ?: "$label: tap to pick")
        }
        if (value != null && onClear != null) TextButton(onClick = onClear) { Text("Clear") }
    }

    val seed = value ?: initial
    if (step == Step.DATE) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (seed ?: Instant.now()).let { pickerDateMillis(it, zone) })
        DatePickerDialog(
            onDismissRequest = { step = Step.NONE },
            confirmButton = {
                TextButton(
                    onClick = { state.selectedDateMillis?.let { pickedDate = it; step = Step.TIME } },
                    enabled = state.selectedDateMillis != null,
                ) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = { step = Step.NONE }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (step == Step.TIME) {
        val local = seed?.atZone(zone)
        val state = rememberTimePickerState(initialHour = local?.hour ?: 19, initialMinute = local?.minute ?: 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { step = Step.NONE },
            confirmButton = {
                TextButton(onClick = {
                    onChange(pickedInstant(pickedDate, state.hour, state.minute, zone))
                    step = Step.NONE
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { step = Step.DATE }) { Text("Back") } },
            text = { TimePicker(state) },
        )
    }
}

private enum class Step { NONE, DATE, TIME }
