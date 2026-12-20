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

import dev.plejman.keeptix.vault.Code

enum class CodeView { REGENERATED, ORIGINAL }

/**
 * Renderings the code screen may show, default first. A code that is binary or of an
 * unsupported symbology is never regenerated (story 15); otherwise the original crop,
 * when there is one, is a one-tap fallback (story 14).
 */
fun codeViews(code: Code): List<CodeView> = when {
    code.format == null || code.preferOriginal -> listOfNotNull(CodeView.ORIGINAL.takeIf { code.originalPng != null })
    code.originalPng != null -> listOf(CodeView.REGENERATED, CodeView.ORIGINAL)
    else -> listOf(CodeView.REGENERATED)
}
