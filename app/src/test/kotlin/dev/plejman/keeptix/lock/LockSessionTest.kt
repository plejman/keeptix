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
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockSessionTest {

    private var now: Duration = 1_000.seconds
    private val clock = { now }
    private fun session() = LockSession(clock)

    @Test fun `a fresh session is locked`() {
        assertFalse(session().isUnlocked())
    }

    @Test fun `authenticating unlocks`() {
        val s = session()
        s.onAuthenticated()
        assertTrue(s.isUnlocked())
    }

    @Test fun `stays unlocked while in the foreground, however long`() {
        val s = session()
        s.onAuthenticated()
        now += 180.minutes
        assertTrue(s.isUnlocked())
    }

    @Test fun `returning just before 5 minutes in the background is still unlocked`() {
        val s = session()
        s.onAuthenticated()
        s.onBackground()
        now += 5.minutes - 1.seconds
        assertTrue(s.isUnlocked())
    }

    @Test fun `returning at 5 minutes in the background is locked`() {
        val s = session()
        s.onAuthenticated()
        s.onBackground()
        now += 5.minutes
        assertFalse(s.isUnlocked())
    }

    @Test fun `once expired it stays locked until the next authentication`() {
        val s = session()
        s.onAuthenticated()
        s.onBackground()
        now += 6.minutes
        s.onForeground()
        assertFalse(s.isUnlocked())
        s.onAuthenticated()
        assertTrue(s.isUnlocked())
    }

    @Test fun `the grace window restarts each time the app goes to the background`() {
        val s = session()
        s.onAuthenticated()
        s.onBackground()
        now += 4.minutes
        s.onForeground()
        now += 10.minutes
        s.onBackground()
        now += 4.minutes
        assertTrue(s.isUnlocked())
    }

    @Test fun `a new process starts locked even inside the grace window`() {
        val first = session()
        first.onAuthenticated()
        first.onBackground()
        now += 1.minutes
        assertFalse(session().isUnlocked())
    }

    @Test fun `explicit lock locks immediately`() {
        val s = session()
        s.onAuthenticated()
        s.lock()
        assertFalse(s.isUnlocked())
    }
}
