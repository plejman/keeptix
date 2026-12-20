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

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * In-memory unlock state (PRD story 27): once authenticated the app stays unlocked while
 * in the foreground and for [grace] after it goes to the background. Nothing is
 * persisted, so a new process always starts locked.
 *
 * [clock] must be monotonic (e.g. `SystemClock.elapsedRealtime`), so changing the
 * wall-clock time cannot extend the window.
 */
class LockSession(
    private val clock: () -> Duration,
    private val grace: Duration = 5.minutes,
) {
    private var authenticated = false
    private var backgroundSince: Duration? = null

    @Synchronized
    fun isUnlocked(): Boolean {
        val since = backgroundSince
        if (authenticated && since != null && clock() - since >= grace) authenticated = false
        return authenticated
    }

    @Synchronized
    fun onAuthenticated() {
        authenticated = true
        backgroundSince = null
    }

    @Synchronized
    fun onBackground() {
        if (backgroundSince == null) backgroundSince = clock()
    }

    @Synchronized
    fun onForeground() {
        isUnlocked()
        backgroundSince = null
    }

    @Synchronized
    fun lock() {
        authenticated = false
        backgroundSince = null
    }
}
