package com.paarth.zeitreise.data

import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsQuizStoreTest {

    @Test
    fun startsWithNoBestScore() = runTest {
        val store = SettingsQuizStore(ProgressStore(MapSettings(), StandardTestDispatcher(testScheduler)))

        assertEquals(0, store.bestScore())
    }

    @Test
    fun remembersTheBestScoreAcrossStoresSharingTheSameSettings() = runTest {
        val settings = MapSettings()
        val progress = ProgressStore(settings, StandardTestDispatcher(testScheduler))

        SettingsQuizStore(progress).saveBestScore(7)

        assertEquals(7, SettingsQuizStore(progress).bestScore())
    }

    @Test
    fun neverReplacesABetterScoreThatASyncBrought() = runTest {
        val store = SettingsQuizStore(ProgressStore(MapSettings(), StandardTestDispatcher(testScheduler)))
        store.saveBestScore(9)

        store.saveBestScore(7)

        assertEquals(9, store.bestScore())
    }
}
