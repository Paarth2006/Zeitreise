package com.paarth.zeitreise.data

import com.russhwolf.settings.Settings
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

/**
 * Caches network responses on the device, so opening a place again needs no request and doesn't use
 * up the AI quota.
 */
internal interface ResponseCache {
    /** The text saved under [key], or `null`. */
    fun get(key: String): String?

    /** Saves [value] under [key]. */
    fun put(key: String, value: String)

    /** Forgets what is saved under [key]. */
    fun remove(key: String)
}

/**
 * The value saved under [key], or `null`. An entry that can't be read, such as one written by another
 * version of the app, is forgotten, so it's loaded again instead of failing every time.
 */
internal fun <T> ResponseCache.read(key: String, deserializer: DeserializationStrategy<T>, json: Json): T? =
    get(key)?.let { text ->
        try {
            json.decodeFromString(deserializer, text)
        } catch (_: IllegalArgumentException) {
            // SerializationException extends IllegalArgumentException.
            remove(key)
            null
        }
    }

/** Stores the cache in the platform's key-value storage. */
internal class SettingsResponseCache(private val settings: Settings) : ResponseCache {
    override fun get(key: String): String? = settings.getStringOrNull("$KEY_PREFIX$key")

    override fun put(key: String, value: String) {
        settings.putString("$KEY_PREFIX$key", value)
    }

    override fun remove(key: String) {
        settings.remove("$KEY_PREFIX$key")
    }

    private companion object {
        /** Prefix that keeps these keys separate from other settings. */
        const val KEY_PREFIX = "cache."
    }
}
