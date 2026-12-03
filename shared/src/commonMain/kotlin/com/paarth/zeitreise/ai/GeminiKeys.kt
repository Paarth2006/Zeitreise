package com.paarth.zeitreise.ai

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings key for the Gemini key the user typed in. It is never synced to an account. */
private const val KEY_USER_GEMINI_KEY = "gemini.userKey"

/** How many characters of a key are shown, so the user can tell which key is in use. */
private const val SHOWN_KEY_CHARACTERS = 4

/** Which Gemini key the guide uses. */
internal sealed interface GeminiKeySource {
    /** No key at all, so the bundled stories and Wikipedia take over. */
    data object None : GeminiKeySource

    /** The key built into this copy of the app from `local.properties`. */
    data object BuiltIn : GeminiKeySource

    /**
     * A key the user typed into the app.
     *
     * @property ending the key's last few characters, to show which key it is.
     */
    data class Typed(val ending: String) : GeminiKeySource
}

/**
 * The Gemini key a user typed into the app, so anyone can try the AI guide without rebuilding it,
 * even on the website. It is kept only on this device and sent only to Google.
 *
 * @param builtInKey the key from `local.properties`, used when the user hasn't typed one.
 */
internal class GeminiKeyStore(private val settings: Settings, private val builtInKey: String) {
    private val typed = MutableStateFlow(settings.getString(KEY_USER_GEMINI_KEY, ""))

    /** The key the guide should use now: the typed one first, then the built-in one. */
    val key: String get() = typed.value.ifBlank { builtInKey }

    /** The key the user typed, or an empty string, as it changes. [sourceOf] tells which key it means. */
    val source: StateFlow<String> = typed.asStateFlow()

    /** Uses [key] from now on. Spaces around it, as pasted keys often have, are dropped. */
    fun save(key: String) {
        val trimmed = key.trim()
        settings.putString(KEY_USER_GEMINI_KEY, trimmed)
        typed.value = trimmed
    }

    /** Forgets the typed key, going back to the built-in one if there is one. */
    fun remove() {
        settings.remove(KEY_USER_GEMINI_KEY)
        typed.value = ""
    }

    /** Which key [typedKey] means, with the built-in key as the fallback. */
    fun sourceOf(typedKey: String): GeminiKeySource = when {
        typedKey.isNotBlank() -> GeminiKeySource.Typed(typedKey.takeLast(SHOWN_KEY_CHARACTERS))
        builtInKey.isNotBlank() -> GeminiKeySource.BuiltIn
        else -> GeminiKeySource.None
    }
}

/**
 * Hands out the AI guide for the key in use, making a new one when the key changes.
 *
 * @param create makes a guide that talks to Gemini with the given key.
 */
internal class GeminiGuides(private val keys: GeminiKeyStore, private val create: (String) -> GeminiGuide) {
    private var current: Pair<String, GeminiGuide>? = null

    /** The guide for the key in use, or `null` without a key. */
    fun current(): GeminiGuide? {
        val key = keys.key
        if (key.isBlank()) return null
        val cached = current?.takeIf { (forKey, _) -> forKey == key }?.second
        return cached ?: create(key).also { current = key to it }
    }
}
