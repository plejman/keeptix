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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.plejman.keeptix.quick.nearest
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Vault
import java.time.Instant
import kotlinx.coroutines.launch

const val QUICK_TOP_TAG = "quickTop"

/** The Quick Settings tile's screen (PRD stories 19, 20), fed from the vault. */
@Composable
fun QuickScreen(vault: Vault, selectId: Long? = null) {
    val now = remember { Instant.now() }
    val upcoming by remember(vault) { vault.upcoming(now) }.collectAsState(initial = null)
    MaxBrightnessAndScreenOn()
    upcoming?.let { QuickContent(it, now, selectId) }
}

/**
 * [selectId]'s code (a reminder's event) or else the nearest event's code on top, the other
 * upcoming events below; tapping one brings its code up.
 */
@Composable
fun QuickContent(upcoming: List<Reservation>, now: Instant, selectId: Long? = null) {
    var selectedId by rememberSaveable { mutableStateOf(selectId?.takeIf { id -> upcoming.any { it.id == id } } ?: nearest(upcoming, now)?.id) }
    val selected = upcoming.firstOrNull { it.id == selectedId }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxSize()) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
            item(key = "top") {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp).testTag(QUICK_TOP_TAG),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        selected == null -> Text("No upcoming event: pick one below")
                        else -> {
                            Text(selected.title, style = MaterialTheme.typography.titleLarge)
                            if (selected.codes.isEmpty()) Text("No code: show your booking details") else key(selected.id) { CodePager(selected.codes) }
                            selected.start?.let { Text(it.display()) }
                        }
                    }
                }
                HorizontalDivider()
            }
            items(upcoming.filter { it.id != selectedId }, key = { it.id }) { r ->
                ReservationRow(r, onClick = {
                    selectedId = r.id
                    scope.launch { list.animateScrollToItem(0) }
                })
                HorizontalDivider()
            }
        }
    }
}
