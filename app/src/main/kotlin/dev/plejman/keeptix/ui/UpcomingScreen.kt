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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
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
import androidx.compose.foundation.layout.Box
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Vault
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpcomingScreen(
    vault: Vault,
    rootWarning: Boolean,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit = {},
    banner: @Composable () -> Unit = {},
) {
    val flow = remember(vault) { vault.upcoming(Instant.now()) }
    val reservations by flow.collectAsState(initial = null)

    Scaffold(
        topBar = { TopAppBar(title = { Text("Upcoming") }, actions = { TextButton(onClick = onSettings) { Text("Settings") } }) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = onAdd) { Text("Add manually") } },
    ) { padding ->
        val list = reservations
        Column(Modifier.fillMaxSize().padding(padding)) {
            banner()
            if (rootWarning) {
                Text(
                    "This device looks rooted. Keeptix still works, but apps with root access can read its keys.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(12.dp),
                )
            }
            if (list != null && list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No reservations yet")
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list.orEmpty(), key = { it.id }) { reservation ->
                        ReservationRow(reservation, onClick = { onOpen(reservation.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReservationRow(reservation: Reservation, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = { Text(listOf(reservation.start?.display() ?: "Undated", reservation.venue).filter { it.isNotBlank() }.joinToString(" · ")) },
        trailingContent = { Text(if (reservation.codes.size > 1) "${reservation.codes.size} codes" else reservation.codes.firstOrNull()?.label.orEmpty()) },
    ) { Text(reservation.title) }
}
