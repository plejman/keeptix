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

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.plejman.keeptix.calendar.addToCalendar
import dev.plejman.keeptix.calendar.calendarEntry
import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.code.CodeRenderer
import dev.plejman.keeptix.code.toBitmap
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Vault
import kotlinx.coroutines.launch

/** Full-brightness, screen-on, regenerated code (PRD stories 13, 16, 17). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeScreen(vault: Vault, id: Long, onClose: () -> Unit) {
    var reservation by remember { mutableStateOf<Reservation?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(id) { reservation = vault.get(id) ?: run { onClose(); null } }
    MaxBrightnessAndScreenOn()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(reservation?.title.orEmpty()) },
                navigationIcon = { TextButton(onClick = onClose) { Text("Back") } },
                actions = { TextButton(onClick = { scope.launch { vault.delete(id); onClose() } }) { Text("Delete") } },
            )
        },
    ) { padding ->
        val r = reservation ?: return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                r.wipedAt != null -> Text("Codes and booking number removed ${r.wipedAt.display()} (retention)")
                r.codes.isEmpty() -> Text("No code: show your booking details")
                else -> CodePager(r.codes)
            }
            listOfNotNull(r.start?.display(), r.venue, r.bookingNumber.takeIf { it.isNotBlank() }?.let { "Booking $it" })
                .filter { it.isNotBlank() }
                .forEach { Text(it) }
            calendarEntry(r)?.let { entry ->
                val context = LocalContext.current
                OutlinedButton(onClick = { addToCalendar(context, entry) }) { Text("Add to calendar") }
            }
            r.expires?.let { Text("Expires ${it.display()}") }
            if (r.wipedAt == null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Keep forever")
                    Switch(
                        checked = r.keepForever,
                        onCheckedChange = { keep ->
                            reservation = r.copy(keepForever = keep)
                            scope.launch { vault.setKeepForever(id, keep) }
                        },
                    )
                }
            }
            r.source.description?.let {
                Text("Source: $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

const val CODE_PAGER_TAG = "codePager"

/** One page per code, swiped left/right, "2/4" above (stories 11, 12); the original is one tap away (14). */
@Composable
fun CodePager(codes: List<Code>) {
    val pager = rememberPagerState { codes.size }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (codes.size > 1) Text("${pager.currentPage + 1}/${codes.size}", style = MaterialTheme.typography.titleMedium)
        HorizontalPager(pager, Modifier.testTag(CODE_PAGER_TAG), pageSpacing = 16.dp) { page ->
            CodePage(codes[page])
        }
    }
}

@Composable
private fun CodePage(code: Code) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val views = codeViews(code)
        var shown by remember(code) { mutableStateOf(views.firstOrNull()) }
        when (shown) {
            CodeView.REGENERATED -> CodeImage(code.payload, checkNotNull(code.format))
            CodeView.ORIGINAL -> OriginalImage(checkNotNull(code.originalPng))
            null -> Text("This code cannot be shown")
        }
        if (views.size > 1) {
            TextButton(onClick = { shown = views[(views.indexOf(shown) + 1) % views.size] }) {
                Text(if (shown == CodeView.ORIGINAL) "Show regenerated code" else "Show original")
            }
        }
        code.label.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun CodeImage(payload: String, format: CodeFormat) {
    val twoDimensional = format == CodeFormat.QR || format == CodeFormat.AZTEC
    val ratio = when {
        twoDimensional -> 1f
        format == CodeFormat.PDF417 -> 2.5f
        else -> 3f
    }
    val bitmap = remember(payload, format) {
        // Render at module resolution (width/height 0 = minimal size) and scale with
        // nearest-neighbour filtering so every module edge stays sharp.
        CodeRenderer().render(payload, format, width = 0, height = 0).toBitmap().asImageBitmap()
    }
    Image(
        bitmap = bitmap,
        contentDescription = "${format.name} code",
        contentScale = ContentScale.FillBounds,
        filterQuality = FilterQuality.None,
        modifier = Modifier.fillMaxWidth().aspectRatio(ratio).background(Color.White),
    )
}

/** The code exactly as cropped from the shared ticket, scaled without smoothing. */
@Composable
private fun OriginalImage(png: ByteArray) {
    val bitmap = remember(png) { BitmapFactory.decodeByteArray(png, 0, png.size).asImageBitmap() }
    Image(
        bitmap = bitmap,
        contentDescription = "Original code",
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
        modifier = Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height).background(Color.White),
    )
}

@Composable
internal fun MaxBrightnessAndScreenOn() {
    val window = (LocalContext.current as Activity).window
    val view = LocalView.current
    DisposableEffect(window) {
        val previous = window.attributes.screenBrightness
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        view.keepScreenOn = true
        onDispose {
            window.attributes = window.attributes.apply { screenBrightness = previous }
            view.keepScreenOn = false
        }
    }
}
