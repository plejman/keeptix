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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.plejman.keeptix.remind.ReminderSettings
import dev.plejman.keeptix.retention.RetentionSettings
import dev.plejman.keeptix.vault.Vault

/** Reminder lead time (PRD story 21); later also retention and backup. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: ReminderSettings,
    retention: RetentionSettings,
    vault: Vault,
    onChanged: () -> Unit,
    onRetentionChanged: () -> Unit,
    onClose: () -> Unit,
) {
    var lead by remember { mutableIntStateOf(settings.leadMinutes) }
    var archiveHours by remember { mutableIntStateOf(retention.archiveAfterHours) }
    var wipeDays by remember { mutableIntStateOf(retention.wipeAfterDays) }
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Settings") }, navigationIcon = { TextButton(onClick = onClose) { Text("Back") } })
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reminder before an event", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReminderSettings.LEAD_CHOICES.forEach { minutes ->
                    FilterChip(
                        selected = lead == minutes,
                        onClick = {
                            lead = minutes
                            settings.leadMinutes = minutes
                            onChanged()
                        },
                        label = { Text(if (minutes == 0) "Off" else if (minutes < 60) "$minutes min" else "${minutes / 60} h") },
                    )
                }
            }
            Text(
                "The notification shows the event's title and time only when the phone is unlocked.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Move to Archive after the event", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetentionSettings.ARCHIVE_CHOICES.forEach { hours ->
                    FilterChip(
                        selected = archiveHours == hours,
                        onClick = {
                            archiveHours = hours
                            retention.archiveAfterHours = hours
                            onRetentionChanged()
                        },
                        label = { Text(if (hours == 0) "At the end" else if (hours < 48) "$hours h" else "${hours / 24} days") },
                    )
                }
            }
            Text("Remove codes from archived items after", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetentionSettings.WIPE_CHOICES.forEach { days ->
                    FilterChip(
                        selected = wipeDays == days,
                        onClick = {
                            wipeDays = days
                            retention.wipeAfterDays = days
                            onRetentionChanged()
                        },
                        label = { Text(if (days == 365) "1 year" else "$days days") },
                    )
                }
            }
            Text(
                "Codes, original images and the booking number are removed; title, place and time stay. " +
                    "\"Keep forever\" on a reservation skips this.",
                style = MaterialTheme.typography.bodySmall,
            )
            BackupSection(vault)
        }
    }
}
