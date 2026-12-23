package com.paarth.zeitreise.data

import com.russhwolf.settings.MapSettings
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ResponseCacheTest {

    private val cache = SettingsResponseCache(MapSettings())
    private val facts = ListSerializer(String.serializer())

    @Test
    fun readsBackWhatWasSaved() {
        cache.put("facts.India", """["Many languages."]""")

        assertEquals(listOf("Many languages."), cache.read("facts.India", facts, Json))
    }

    @Test
    fun forgetsAnEntryItCannotRead() {
        cache.put("facts.India", "{broken")

        assertNull(cache.read("facts.India", facts, Json))
        assertNull(cache.get("facts.India"))
    }

    @Test
    fun forgetsAnEntryOfAnotherShape() {
        cache.put("facts.India", """{"facts": 3}""")

        assertNull(cache.read("facts.India", facts, Json))
        assertNull(cache.get("facts.India"))
    }
}
