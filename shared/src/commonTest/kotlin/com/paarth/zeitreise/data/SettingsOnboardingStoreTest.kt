package com.paarth.zeitreise.data

import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsOnboardingStoreTest {

    @Test
    fun isNotCompleteOnAFreshInstall() = runTest {
        val store = SettingsOnboardingStore(ProgressStore(MapSettings(), StandardTestDispatcher(testScheduler)))

        assertFalse(store.isComplete())
    }

    @Test
    fun remembersCompletionAcrossStoresSharingTheSameSettings() = runTest {
        val settings = MapSettings()
        val progress = ProgressStore(settings, StandardTestDispatcher(testScheduler))

        SettingsOnboardingStore(progress).markComplete()

        assertTrue(SettingsOnboardingStore(progress).isComplete())
    }
}
