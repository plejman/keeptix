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

package dev.plejman.keeptix

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dev.plejman.keeptix.lock.LockSession
import dev.plejman.keeptix.lock.RootSignals
import dev.plejman.keeptix.vault.Vault
import kotlin.time.Duration.Companion.milliseconds

class KeeptixApp : Application() {
    val vault: Vault by lazy { Vault.open(this) }

    /** Monotonic clock: changing the wall-clock time cannot extend the unlock window. */
    val lockSession = LockSession(clock = { SystemClock.elapsedRealtime().milliseconds })

    val likelyRooted: Boolean by lazy { RootSignals.isLikelyRooted() }

    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = lockSession.onForeground()
            override fun onStop(owner: LifecycleOwner) = lockSession.onBackground()
        })
    }
}
