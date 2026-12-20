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

package dev.plejman.keeptix.lock

import android.os.Build
import java.io.File

/**
 * Cheap root heuristics for a non-blocking warning (PRD story 29). Not a security
 * control: a determined user hides root easily, and Keeptix does not try to stop them.
 */
object RootSignals {
    private val suPaths = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sbin/su",
        "/vendor/bin/su", "/su/bin/su", "/data/local/bin/su", "/data/local/xbin/su",
        "/data/adb/magisk", "/system/app/Superuser.apk",
    )

    fun isLikelyRooted(): Boolean =
        Build.TAGS?.contains("test-keys") == true || suPaths.any { File(it).exists() }
}
