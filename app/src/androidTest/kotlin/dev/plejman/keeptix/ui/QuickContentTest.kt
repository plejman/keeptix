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

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import dev.plejman.keeptix.vault.Reservation
import dev.plejman.keeptix.vault.Source
import java.time.Instant
import java.time.temporal.ChronoUnit.DAYS
import java.time.temporal.ChronoUnit.HOURS
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PRD stories 19, 20: the tile's screen shows the nearest code on top and the rest below. */
@RunWith(AndroidJUnit4::class)
class QuickContentTest {

    @get:Rule val compose = createComposeRule()

    private val now = Instant.parse("2026-12-20T18:00:00Z")

    private fun event(id: Long, title: String, start: Instant?, label: String) =
        Reservation(id, title, start, start?.plus(2, HOURS), "", "", listOf(Code("P-$id", CodeFormat.QR, label)), Source.MANUAL)

    private val upcoming = listOf(
        event(1, "Cinema", now.plus(1, HOURS), "Row 7 seat 1"),
        event(2, "Concert", now.plus(3, DAYS), "Standing"),
        event(3, "Gym card", null, "Member 42"),
    )

    @Test fun nearestCodeIsOnTopAndTheRestBelow() {
        compose.setContent { QuickContent(upcoming, now) }
        compose.onNodeWithTag(QUICK_TOP_TAG).assert(hasAnyDescendant(hasText("Cinema")))
        compose.onNodeWithTag(QUICK_TOP_TAG).assert(hasAnyDescendant(hasText("Row 7 seat 1")))
        compose.onNodeWithText("Concert").assertExists()
        compose.onNodeWithText("Gym card").assertExists()
    }

    @Test fun tappingAnItemBringsItsCodeToTheTop() {
        compose.setContent { QuickContent(upcoming, now) }
        compose.onNodeWithText("Concert").performClick()
        compose.onNodeWithTag(QUICK_TOP_TAG).assert(hasAnyDescendant(hasText("Standing")))
        compose.onNodeWithText("Cinema").assertExists()
    }

    @Test fun aReminderPutsItsOwnEventOnTopEvenIfAnotherIsNearer() {
        compose.setContent { QuickContent(upcoming, now, selectId = 2) }
        compose.onNodeWithTag(QUICK_TOP_TAG).assert(hasAnyDescendant(hasText("Standing")))
        compose.onNodeWithText("Cinema").assertExists()
    }
}
