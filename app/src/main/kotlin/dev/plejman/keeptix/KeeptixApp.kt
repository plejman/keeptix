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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dev.plejman.keeptix.lock.LockSession
import dev.plejman.keeptix.lock.RootSignals
import dev.plejman.keeptix.remind.Reminders
import dev.plejman.keeptix.retention.Retention
import dev.plejman.keeptix.vault.Vault
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KeeptixApp : Application() {
    /** Outlives screens: reminder re-checks started by vault changes finish even if the UI closes. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val vault: Vault by lazy {
        Vault.open(this).also { v -> v.onChanged { recheckReminders() } }
    }

    fun recheckReminders() {
        appScope.launch { Reminders.check(this@KeeptixApp) }
    }

    /** On app start and settings change; the daily alarm covers the days the app stays closed. */
    fun runRetention() {
        Retention.scheduleDaily(this)
        appScope.launch { Retention.run(this@KeeptixApp) }
    }

    /** Monotonic clock: changing the wall-clock time cannot extend the unlock window. */
    val lockSession = LockSession(clock = { SystemClock.elapsedRealtime().milliseconds })

    val likelyRooted: Boolean by lazy { RootSignals.isLikelyRooted() }

    override fun onCreate() {
        super.onCreate()
        // Locking the phone ends the Keeptix session at once: no 5-minute grace for whoever
        // picks up a just-locked phone. Tile and reminder entries accept a fresh device unlock.
        ContextCompat.registerReceiver(
            this,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = lockSession.lock()
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = lockSession.onForeground()
            override fun onStop(owner: LifecycleOwner) = lockSession.onBackground()
        })
    }
}
