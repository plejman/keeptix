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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.plejman.keeptix.retention.RetentionPolicy
import dev.plejman.keeptix.vault.Vault
import java.time.Instant
import kotlinx.coroutines.flow.map

/** Past reservations, newest first (story 31); their codes go after the wipe period unless kept. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(vault: Vault, policy: RetentionPolicy, wipeAfterDays: Int, onOpen: (Long) -> Unit, onClose: () -> Unit) {
    val now = remember { Instant.now() }
    val archived by remember(vault, policy) {
        vault.all().map { all -> all.filter { policy.isArchived(it, now) }.sortedByDescending { policy.archivedAt(it) } }
    }.collectAsState(initial = null)
    Scaffold(
        topBar = { TopAppBar(title = { Text("Archive") }, navigationIcon = { TextButton(onClick = onClose) { Text("Back") } }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "Codes and booking numbers are removed $wipeAfterDays days after a reservation is archived, unless it is kept forever.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(16.dp),
            )
            val list = archived
            if (list != null && list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nothing archived yet") }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list.orEmpty(), key = { it.id }) { r ->
                        ReservationRow(r, onClick = { onOpen(r.id) }, now = now)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
