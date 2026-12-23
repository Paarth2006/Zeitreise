package com.paarth.zeitreise.sync

import com.paarth.zeitreise.data.ProgressStore
import com.paarth.zeitreise.data.hasUnsyncedChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException

/** How long to wait after a change before syncing, so typing a name sends one request, not one per letter. */
private const val SYNC_DELAY_MILLIS = 2_000L

/** HTTP status Supabase answers with when there were too many tries in a short time. */
private const val TOO_MANY_REQUESTS = 429

/** HTTP statuses Supabase refuses a session with once it was ended elsewhere or has expired. */
private val SESSION_REFUSALS = setOf(400, 401, 403)

/** Whether the user is signed in, which decides what the account section of the About card shows. */
internal sealed interface AccountState {
    /** This build has no Supabase project, so there's nothing to sign in to. */
    data object Unavailable : AccountState

    /** Sync is available, but the user hasn't signed in. */
    data object SignedOut : AccountState

    /** The user is signed in as [email], and their progress follows them to every device. */
    data class SignedIn(val email: String) : AccountState
}

/** Why an account action failed, so the user can be told what to do about it. */
internal enum class AccountFailure {
    /** The device couldn't reach the server. */
    Offline,

    /** The email address isn't valid. */
    BadEmail,

    /** The email or password is wrong. */
    WrongPassword,

    /** Creating an account failed because there's already one for this email. */
    AccountExists,

    /** The password is too short. */
    WeakPassword,

    /** There were too many tries in a short time. */
    TooManyTries,

    /** The session was ended elsewhere or has expired, so the user has to sign in again. */
    SessionEnded,

    /** The server refused for another reason. */
    Rejected,
}

/** How an account action ended. */
internal sealed interface AccountResult {
    /** It worked. */
    data object Done : AccountResult

    /** It failed because of [reason]. */
    data class Failed(val reason: AccountFailure) : AccountResult
}

/** Told about every change to the user's progress, so it can be sent to the cloud. */
internal fun interface SyncTrigger {
    /** Called after the progress on this device changed. */
    fun changed()
}

/** An account with an email and password, which keeps the user's progress the same on all their devices. */
internal interface Account {
    /** Whether the user is signed in. */
    val state: StateFlow<AccountState>

    /** Creates an account for [email] with [password] and signs in to it, then syncs. */
    suspend fun createAccount(email: String, password: String): AccountResult

    /** Signs in to the account for [email], then syncs. */
    suspend fun signIn(email: String, password: String): AccountResult

    /** Signs out of this device at once, even offline. */
    suspend fun signOut()

    /** Deletes the account and the progress saved in it, then signs out. */
    suspend fun deleteAccount(): AccountResult

    /** Merges this device's progress with the cloud's, and saves the result in both places. */
    suspend fun sync(): AccountResult
}

/** Keeps the user's progress in a Supabase table and in sync with this device. */
internal class CloudSync(
    private val api: SupabaseApi?,
    private val session: SavedSession,
    private val progress: ProgressStore,
    private val scope: CoroutineScope,
) : Account,
    SyncTrigger {

    // One sync at a time: Supabase replaces the refresh token on each use, so two at once would clash.
    private val lock = Mutex()
    private val changes =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val _state = MutableStateFlow(session.accountState(available = api != null))

    override val state: StateFlow<AccountState> = _state.asStateFlow()

    private val _pulled =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Emits after a sync brought progress from another device onto this one. */
    val pulled: SharedFlow<Unit> = _pulled.asSharedFlow()

    init {
        scope.launch {
            // A newer change restarts the wait, so a burst of changes syncs once.
            changes.collectLatest {
                delay(SYNC_DELAY_MILLIS)
                // Launched apart, so a newer change can't cancel it halfway and lose the session's new token.
                scope.launch { sync() }
            }
        }
        // Picks up what other devices did while the app was closed.
        if (_state.value is AccountState.SignedIn) scope.launch { sync() }
    }

    override fun changed() {
        if (_state.value is AccountState.SignedIn) changes.tryEmit(Unit)
    }

    override suspend fun createAccount(email: String, password: String): AccountResult =
        credentialsProblem(email, password)?.let { AccountResult.Failed(it) }
            ?: start { api -> api.signUp(email.trim(), password) }

    override suspend fun signIn(email: String, password: String): AccountResult =
        credentialsProblem(email, password)?.let { AccountResult.Failed(it) }
            ?: start { api -> api.signIn(email.trim(), password) }

    /** Signs in with the session [signIn] gets, then syncs. */
    private suspend fun start(signIn: suspend (SupabaseApi) -> AuthSession): AccountResult = lock.withLock {
        api.attempt { api ->
            val started = signIn(api)
            session.save(started)
            // On a new sign-in the account's home and name win over the ones this device had.
            progress.use { hasUnsyncedChanges = false }
            _state.value = AccountState.SignedIn(started.email)
            exchange(api, started)
        }
    }

    override suspend fun signOut() {
        val token = session.refreshToken()
        signedOut()
        // Ending the session on the server too is a courtesy, so nobody waits for it.
        if (token != null) scope.launch { lock.withLock { api.attempt { api -> api.signOut(api.refresh(token)) } } }
    }

    override suspend fun deleteAccount(): AccountResult = lock.withLock {
        val result =
            api.attempt { api ->
                // Without a session nothing was deleted, and the user must not be told otherwise.
                api.deleteAccount(refreshedSession(api) ?: throw SessionEndedException())
            }
        // Only forgotten once the server confirmed, so an offline attempt can be tried again.
        if (result == AccountResult.Done) {
            progress.use { disownProgress() }
            signedOut()
        }
        result
    }

    override suspend fun sync(): AccountResult = lock.withLock {
        api.attempt { api ->
            refreshedSession(api)?.let { exchange(api, it) }
        }
    }

    /**
     * A new session from the saved refresh token, or `null` when signed out, also if that happened
     * while the server was answering.
     *
     * @throws SessionEndedException if the server doesn't accept the session any more.
     */
    private suspend fun refreshedSession(api: SupabaseApi): AuthSession? {
        val token = session.refreshToken() ?: return null
        val renewed = try {
            api.refresh(token)
        } catch (refused: SupabaseException) {
            if (!refused.endsSession()) throw refused
            signedOut()
            throw SessionEndedException()
        }
        val stillSignedIn = session.replace(token, renewed)
        // Nobody holds a session that came too late, so it's ended rather than left open.
        if (!stillSignedIn) api.attempt { it.signOut(renewed) }
        return renewed.takeIf { stillSignedIn }
    }

    /** Forgets the session on this device. */
    private suspend fun signedOut() {
        session.forget()
        progress.use { hasUnsyncedChanges = false }
        _state.value = AccountState.SignedOut
    }

    /** Merges this device's progress with the cloud's, and saves the result where it changed. */
    private suspend fun exchange(api: SupabaseApi, session: AuthSession) {
        // Before anything is sent, so progress never reaches an account it doesn't belong to.
        if (progress.use { handProgressTo(session.userId) }) _pulled.tryEmit(Unit)
        val remote = api.loadProgress(session) ?: SyncedProgress()
        val (pending, local, merged) = progress.use {
            val pending = hasUnsyncedChanges
            val local = readProgress()
            val merged = if (pending) local.mergedWith(remote) else remote.mergedWith(local)
            if (merged != local) writeProgress(merged)
            // Cleared with the read, so a change made from here on starts another sync.
            hasUnsyncedChanges = false
            Triple(pending, local, merged)
        }
        // Told after the write, so screens that read the passport again see the new stamps.
        if (merged != local) _pulled.tryEmit(Unit)
        var saved = merged == remote
        try {
            if (!saved) api.saveProgress(session, merged)
            saved = true
        } finally {
            // Otherwise the next sync would let the cloud's older home and name win over the user's change.
            if (pending && !saved) withContext(NonCancellable) { progress.use { hasUnsyncedChanges = true } }
        }
    }
}

/** Runs [block] against this API, turning failures into an [AccountResult]. */
private suspend fun SupabaseApi?.attempt(block: suspend (SupabaseApi) -> Unit): AccountResult {
    val api = this ?: return AccountResult.Failed(AccountFailure.Rejected)
    val failure = try {
        block(api)
        null
    } catch (_: SessionEndedException) {
        AccountFailure.SessionEnded
    } catch (error: SupabaseException) {
        error.failure()
    } catch (_: IOException) {
        AccountFailure.Offline
    } catch (_: IllegalArgumentException) {
        // An answer that couldn't be read. SerializationException extends IllegalArgumentException.
        AccountFailure.Rejected
    }
    return failure?.let { AccountResult.Failed(it) } ?: AccountResult.Done
}

/** Who is signed in according to this session, or [AccountState.Unavailable] when sync isn't [available]. */
private fun SavedSession.accountState(available: Boolean): AccountState = when {
    !available -> AccountState.Unavailable
    else -> savedEmail()?.let(AccountState::SignedIn) ?: AccountState.SignedOut
}

/** The saved session doesn't work any more. */
private class SessionEndedException : IllegalStateException("The session has ended")

/** Whether the server refused the session itself, rather than being unable to answer. */
private fun SupabaseException.endsSession(): Boolean = status in SESSION_REFUSALS

/** What the user can do about this error. */
private fun SupabaseException.failure(): AccountFailure = when {
    status == TOO_MANY_REQUESTS -> AccountFailure.TooManyTries
    errorCode == "invalid_credentials" -> AccountFailure.WrongPassword
    errorCode == "user_already_exists" || errorCode == "email_exists" -> AccountFailure.AccountExists
    errorCode == "weak_password" -> AccountFailure.WeakPassword
    errorCode == "validation_failed" || errorCode == "email_address_invalid" -> AccountFailure.BadEmail
    else -> AccountFailure.Rejected
}
