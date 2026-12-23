package com.paarth.zeitreise.sync

import com.russhwolf.settings.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Settings keys for the signed-in session. */
internal const val EMAIL_KEY: String = "account_email"
internal const val REFRESH_TOKEN_KEY: String = "account_refresh_token"

/** Who is signed in on this device, and the token that gets their next session. */
internal class SavedSession(private val secrets: Settings, private val dispatcher: CoroutineDispatcher) {
    // Held for a moment only, so signing out never waits for a slow server.
    private val lock = Mutex()

    /** The email of the signed-in user, or `null` when signed out. */
    fun savedEmail(): String? = secrets.getStringOrNull(EMAIL_KEY)?.takeIf { secrets.hasKey(REFRESH_TOKEN_KEY) }

    /** The token for the next session, or `null` when signed out. */
    suspend fun refreshToken(): String? = use { getStringOrNull(REFRESH_TOKEN_KEY) }

    /** Saves [session] after signing in. */
    suspend fun save(session: AuthSession): Unit = use { put(session) }

    /**
     * Saves [session], which the server gave in exchange for [token], unless the user signed out in
     * the meantime.
     *
     * @return whether it was saved.
     */
    suspend fun replace(token: String, session: AuthSession): Boolean = use {
        (getStringOrNull(REFRESH_TOKEN_KEY) == token).also { isCurrent -> if (isCurrent) put(session) }
    }

    /** Forgets who was signed in. */
    suspend fun forget(): Unit = use {
        remove(EMAIL_KEY)
        remove(REFRESH_TOKEN_KEY)
    }

    private suspend fun <T> use(block: Settings.() -> T): T =
        lock.withLock { withContext(dispatcher) { secrets.block() } }

    private fun Settings.put(session: AuthSession) {
        putString(EMAIL_KEY, session.email)
        putString(REFRESH_TOKEN_KEY, session.refreshToken)
    }
}
