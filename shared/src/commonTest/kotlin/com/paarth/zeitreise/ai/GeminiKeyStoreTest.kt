package com.paarth.zeitreise.ai

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class GeminiKeyStoreTest {

    private val settings = MapSettings()

    @Test
    fun usesTheBuiltInKeyUntilTheUserTypesOne() {
        val keys = GeminiKeyStore(settings, builtInKey = "built-in")

        assertEquals("built-in", keys.key)
        assertEquals(GeminiKeySource.BuiltIn, keys.sourceOf(keys.source.value))
    }

    @Test
    fun prefersTheTypedKeyAndTrimsIt() {
        val keys = GeminiKeyStore(settings, builtInKey = "built-in")

        keys.save("  typed-key-1234 ")

        assertEquals("typed-key-1234", keys.key)
        assertEquals(GeminiKeySource.Typed(ending = "1234"), keys.sourceOf(keys.source.value))
    }

    @Test
    fun remembersTheTypedKeyAcrossRestarts() {
        GeminiKeyStore(settings, builtInKey = "").save("typed-key")

        assertEquals("typed-key", GeminiKeyStore(settings, builtInKey = "").key)
    }

    @Test
    fun goesBackToTheBuiltInKeyWhenTheTypedOneIsRemoved() {
        val keys = GeminiKeyStore(settings, builtInKey = "built-in")
        keys.save("typed-key")

        keys.remove()

        assertEquals("built-in", keys.key)
    }

    @Test
    fun hasNoKeyWithoutEitherOne() {
        val keys = GeminiKeyStore(settings, builtInKey = "")

        assertEquals("", keys.key)
        assertEquals(GeminiKeySource.None, keys.sourceOf(keys.source.value))
    }
}
