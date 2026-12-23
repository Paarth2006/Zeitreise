package com.paarth.zeitreise.data

/** Settings key for the onboarding flag. */
internal const val ONBOARDING_COMPLETE_KEY = "onboarding_complete"

/** Remembers whether the onboarding was completed, so it is only shown once. */
internal interface OnboardingStore {
    /** Whether the onboarding was finished or skipped before. */
    suspend fun isComplete(): Boolean

    /** Marks the onboarding as done. */
    suspend fun markComplete()
}

/** Saves the flag in the [progress] on this device. */
internal class SettingsOnboardingStore(private val progress: ProgressStore) : OnboardingStore {

    override suspend fun isComplete(): Boolean = progress.use {
        getBoolean(ONBOARDING_COMPLETE_KEY, defaultValue = false)
    }

    override suspend fun markComplete(): Unit = progress.use {
        putBoolean(ONBOARDING_COMPLETE_KEY, true)
        hasUnsyncedChanges = true
    }
}
