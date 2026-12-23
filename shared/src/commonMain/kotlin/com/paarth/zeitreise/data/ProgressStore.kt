package com.paarth.zeitreise.data

import com.russhwolf.settings.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Settings key set while this device has changes the cloud hasn't seen yet. */
private const val UNSYNCED_KEY = "sync_pending"

/**
 * The only way to the user's saved progress: the passport, the best quiz score and the onboarding.
 * The stores and the sync all go through here, so none of them can overwrite another's change.
 */
internal class ProgressStore(private val settings: Settings, private val dispatcher: CoroutineDispatcher) {
    private val lock = Mutex()

    /** Runs [block] on the saved progress while nothing else reads or writes it. */
    suspend fun <T> use(block: Settings.() -> T): T =
        // Locked before switching threads, so changes are saved in the order they were made.
        lock.withLock { withContext(dispatcher) { settings.block() } }
}

/** Whether this device has changes the cloud hasn't seen yet. */
internal var Settings.hasUnsyncedChanges: Boolean
    get() = getBoolean(UNSYNCED_KEY, defaultValue = false)
    set(value) = putBoolean(UNSYNCED_KEY, value)
