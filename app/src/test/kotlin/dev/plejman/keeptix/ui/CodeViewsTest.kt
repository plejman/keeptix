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

import dev.plejman.keeptix.code.CodeFormat
import dev.plejman.keeptix.vault.Code
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which renderings the code screen offers, default first (PRD stories 13–15). */
class CodeViewsTest {

    private val crop = byteArrayOf(1, 2, 3)

    @Test fun `a manually entered code is only regenerated`() =
        assertEquals(listOf(CodeView.REGENERATED), codeViews(Code("4711", CodeFormat.QR, "")))

    @Test fun `a shared regenerable code defaults to regenerated with the original one tap away`() =
        assertEquals(
            listOf(CodeView.REGENERATED, CodeView.ORIGINAL),
            codeViews(Code("4711", CodeFormat.QR, "", originalPng = crop, preferOriginal = false)),
        )

    @Test fun `a code that must not be regenerated offers only the original`() =
        assertEquals(
            listOf(CodeView.ORIGINAL),
            codeViews(Code("#UT01\u0000", CodeFormat.AZTEC, "", originalPng = crop, preferOriginal = true)),
        )

    @Test fun `an unsupported symbology offers only the original`() =
        assertEquals(listOf(CodeView.ORIGINAL), codeViews(Code("X", format = null, label = "", originalPng = crop)))
}
