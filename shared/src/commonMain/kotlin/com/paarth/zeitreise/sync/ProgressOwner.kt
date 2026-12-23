package com.paarth.zeitreise.sync

import com.russhwolf.settings.Settings
import kotlinx.serialization.json.Json

/** Settings key for the account the progress on this device belongs to. */
private const val OWNER_KEY = "progress_owner"

/** Prefix of the settings keys for progress put aside while another account uses this device. */
private const val ASIDE_KEY_PREFIX = "progress_aside."

private val ASIDE_JSON = Json { ignoreUnknownKeys = true }

/**
 * Makes the account [userId] the owner of the progress on this device, so two people who share a
 * device never end up in each other's passports. Progress of another account is put aside until that
 * account signs in again. Progress made before anyone signed in goes to the first account that does.
 *
 * @return `true` if another account's progress was swapped out.
 */
internal fun Settings.handProgressTo(userId: String): Boolean {
    val owner = getStringOrNull(OWNER_KEY)
    if (owner == userId) return false
    if (owner != null) {
        val previous = readProgress()
        putString("$ASIDE_KEY_PREFIX$owner", ASIDE_JSON.encodeToString(SyncedProgress.serializer(), previous))
        val own = takeAside(userId) ?: SyncedProgress()
        // The onboarding explains the app on this device, whoever is signed in.
        writeProgress(own.copy(onboardingDone = own.onboardingDone || previous.onboardingDone))
    }
    putString(OWNER_KEY, userId)
    return owner != null
}

/** Leaves the progress on this device without an owner, once its account is deleted. */
internal fun Settings.disownProgress() {
    remove(OWNER_KEY)
}

/** Takes back the progress put aside for [userId], or `null` if there is none that can be read. */
private fun Settings.takeAside(userId: String): SyncedProgress? {
    val key = "$ASIDE_KEY_PREFIX$userId"
    val saved = getStringOrNull(key) ?: return null
    remove(key)
    return try {
        ASIDE_JSON.decodeFromString(SyncedProgress.serializer(), saved)
    } catch (_: IllegalArgumentException) {
        // The account's copy in the cloud still has it.
        null
    }
}
