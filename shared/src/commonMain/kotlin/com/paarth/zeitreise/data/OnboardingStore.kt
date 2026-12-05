package com.paarth.zeitreise.data

import com.russhwolf.settings.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Settings key for the onboarding flag. */
internal const val ONBOARDING_COMPLETE_KEY = "onboarding_complete"

/** Remembers whether the onboarding was completed, so it is only shown once. */
internal interface OnboardingStore {
    /** Whether the onboarding was finished or skipped before. */
    suspend fun isComplete(): Boolean

    /** Marks the onboarding as done. */
    suspend fun markComplete()
}

/** Saves the flag in the platform's key-value storage (SharedPreferences, NSUserDefaults or localStorage). */
internal class SettingsOnboardingStore(private val settings: Settings, private val dispatcher: CoroutineDispatcher) :
    OnboardingStore {

    override suspend fun isComplete(): Boolean = withContext(dispatcher) {
        settings.getBoolean(ONBOARDING_COMPLETE_KEY, defaultValue = false)
    }

    override suspend fun markComplete(): Unit = withContext(dispatcher) {
        settings.putBoolean(ONBOARDING_COMPLETE_KEY, true)
    }
}
