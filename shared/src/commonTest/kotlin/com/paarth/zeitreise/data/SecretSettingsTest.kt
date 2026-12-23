package com.paarth.zeitreise.data

import com.paarth.zeitreise.sync.REFRESH_TOKEN_KEY
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class SecretSettingsTest {

    private val plain = MapSettings()
    private val vault = MapSettings()

    @Test
    fun usesThePlainSettingsWithoutAVault() {
        assertSame(plain, secretSettings(plain, vault = null))
    }

    @Test
    fun movesASessionSavedByAnEarlierVersion() {
        plain.putString(REFRESH_TOKEN_KEY, "token")

        assertEquals("token", secretSettings(plain, vault).getStringOrNull(REFRESH_TOKEN_KEY))
        assertNull(plain.getStringOrNull(REFRESH_TOKEN_KEY))
    }

    @Test
    fun forgetsTheSessionOfAnAppThatWasDeleted() {
        vault.putString(REFRESH_TOKEN_KEY, "token")

        assertNull(secretSettings(plain, vault).getStringOrNull(REFRESH_TOKEN_KEY))
    }

    @Test
    fun keepsTheSessionOnLaterStarts() {
        secretSettings(plain, vault).putString(REFRESH_TOKEN_KEY, "token")

        assertEquals("token", secretSettings(plain, vault).getStringOrNull(REFRESH_TOKEN_KEY))
    }
}
