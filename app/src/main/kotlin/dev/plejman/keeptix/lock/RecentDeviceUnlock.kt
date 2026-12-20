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

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Hardware proof that the owner unlocked the phone (fingerprint, PIN, pattern, password) in the
 * last [WINDOW_SECONDS]: a Keystore key bound to user authentication with that validity can only
 * be used inside the window. System UI always unlocks the phone before a third-party Quick
 * Settings tile opens anything, so the tile uses this to avoid asking for a second fingerprint.
 * Weak biometrics (e.g. 2D face unlock) do not authorize the key; the app then asks itself.
 */
object RecentDeviceUnlock {

    const val WINDOW_SECONDS = 15
    private const val ALIAS = "keeptix_recent_unlock"

    fun proven(): Boolean = try {
        Cipher.getInstance(TRANSFORMATION).init(Cipher.ENCRYPT_MODE, key())
        true
    } catch (e: UserNotAuthenticatedException) {
        false
    } catch (e: KeyPermanentlyInvalidatedException) {
        // Screen lock removed or changed: start over with a fresh key, unproven this time.
        keyStore().deleteEntry(ALIAS)
        false
    } catch (e: GeneralSecurityException) {
        // No secure screen lock (key cannot be created) or a Keystore fault: never a proof.
        false
    } catch (e: IllegalStateException) {
        false
    }

    private fun key(): SecretKey =
        keyStore().getKey(ALIAS, null) as? SecretKey ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setUserAuthenticationRequired(true)
                    .setUserAuthenticationParameters(
                        WINDOW_SECONDS,
                        KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                    )
                    .build(),
            )
            generateKey()
        }

    private fun keyStore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private const val KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
}
