package com.paarth.zeitreise.data

import com.paarth.zeitreise.ai.USER_GEMINI_KEY
import com.paarth.zeitreise.sync.EMAIL_KEY
import com.paarth.zeitreise.sync.REFRESH_TOKEN_KEY
import com.russhwolf.settings.Settings

/** Settings key set once the secrets of this install are in the vault. */
private const val VAULT_READY_KEY = "vault_ready"

/** Everything that must never leave the device: who is signed in, their session and their Gemini key. */
private val SECRET_KEYS = listOf(EMAIL_KEY, REFRESH_TOKEN_KEY, USER_GEMINI_KEY)

/**
 * The platform's protected storage for secrets, or `null` where the ordinary settings are the best
 * there is: on Android they are private to the app and left out of backups, and browsers offer
 * nothing safer.
 */
internal expect fun platformVault(): Settings?

/**
 * Where secrets are kept: in the [vault] if there is one, else in the [plain] settings.
 *
 * The first time, secrets that an earlier version left in the plain settings move to the vault.
 * Anything already in it is dropped, because the iOS Keychain outlives the app: without this, a
 * reinstalled app would still be signed in.
 */
internal fun secretSettings(plain: Settings, vault: Settings?): Settings {
    if (vault == null) return plain
    if (!plain.getBoolean(VAULT_READY_KEY, defaultValue = false)) {
        SECRET_KEYS.forEach { key ->
            vault.remove(key)
            plain.getStringOrNull(key)?.let { vault.putString(key, it) }
            plain.remove(key)
        }
        plain.putBoolean(VAULT_READY_KEY, true)
    }
    return vault
}
