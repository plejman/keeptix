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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** PRD stories 11, 12: swipe between the codes of one reservation, each with its label. */
@RunWith(AndroidJUnit4::class)
class CodePagerTest {

    @get:Rule val compose = createComposeRule()

    private val seats = (1..3).map { Code("SEAT-$it", CodeFormat.QR, "Row 7 seat $it") }

    @Test fun swipingMovesToTheNextCodeAndItsLabel() {
        compose.setContent { CodePager(seats) }
        compose.onNodeWithText("1/3").assertIsDisplayed()
        compose.onNodeWithText("Row 7 seat 1").assertIsDisplayed()

        compose.onNodeWithTag(CODE_PAGER_TAG).performTouchInput { swipeLeft() }
        compose.waitForIdle()

        compose.onNodeWithText("2/3").assertIsDisplayed()
        compose.onNodeWithText("Row 7 seat 2").assertIsDisplayed()
    }

    @Test fun aSingleCodeShowsNoCounter() {
        compose.setContent { CodePager(seats.take(1)) }
        compose.onNodeWithText("Row 7 seat 1").assertIsDisplayed()
        compose.onNodeWithText("1/1").assertDoesNotExist()
    }
}
