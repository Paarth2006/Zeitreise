package com.paarth.zeitreise.sync

import com.paarth.zeitreise.data.ProgressStore
import com.paarth.zeitreise.data.hasUnsyncedChanges
import com.russhwolf.settings.MapSettings
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** India, Germany and Japan, by the Wikidata items the passport files them under. */
private const val INDIA = "Q668"
private const val GERMANY = "Q183"
private const val JAPAN = "Q17"

/** A second account on the same device. */
private const val GRACE = "grace@example.com"
private const val GRACE_PASSWORD = "cobol-1959"

/** Longer than the wait before a sync, in milliseconds. */
private const val SETTLE_MILLIS = 5_000L

/** A slow session refresh, and a moment after the wait before a sync that falls inside it, in milliseconds. */
private const val SLOW_REFRESH_MILLIS = 1_000L
private const val DURING_SYNC_MILLIS = 2_500L

@OptIn(ExperimentalCoroutinesApi::class)
class CloudSyncTest {

    private val server = FakeSupabase()
    private val device = MapSettings()

    private fun TestScope.cloudSync(available: Boolean = true): CloudSync {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return CloudSync(
            api = server.api(dispatcher).takeIf { available },
            session = SavedSession(device, dispatcher),
            progress = ProgressStore(device, dispatcher),
            scope = backgroundScope,
        )
    }

    /** Lets the sync's background work run, which `advanceUntilIdle` leaves out. */
    private fun TestScope.settle() {
        advanceTimeBy(SETTLE_MILLIS)
        runCurrent()
    }

    /** Saves [progress] on the device and tells the sync, as the passport does after a change. */
    private fun CloudSync.change(progress: SyncedProgress) {
        device.writeProgress(progress)
        device.hasUnsyncedChanges = true
        changed()
    }

    private suspend fun CloudSync.signedIn() = signIn(ADA, ADA_PASSWORD)

    @Test
    fun isUnavailableWithoutAProject() = runTest {
        assertEquals(AccountState.Unavailable, cloudSync(available = false).state.value)
    }

    @Test
    fun startsSignedOut() = runTest {
        assertEquals(AccountState.SignedOut, cloudSync().state.value)
    }

    @Test
    fun signsInWithTheRightPassword() = runTest {
        val sync = cloudSync()

        assertEquals(AccountResult.Done, sync.signIn(" $ADA ", ADA_PASSWORD))
        assertEquals(AccountState.SignedIn(ADA), sync.state.value)
    }

    @Test
    fun refusesAWrongPassword() = runTest {
        val sync = cloudSync()

        assertEquals(AccountResult.Failed(AccountFailure.WrongPassword), sync.signIn(ADA, "difference-engine"))
        assertEquals(AccountState.SignedOut, sync.state.value)
    }

    @Test
    fun createsAnAccountAndSignsInToIt() = runTest {
        val sync = cloudSync()

        assertEquals(AccountResult.Done, sync.createAccount(GRACE, GRACE_PASSWORD))
        assertEquals(AccountState.SignedIn(GRACE), sync.state.value)
    }

    @Test
    fun saysSoWhenTheAccountAlreadyExists() = runTest {
        assertEquals(AccountResult.Failed(AccountFailure.AccountExists), cloudSync().createAccount(ADA, "new-password"))
    }

    @Test
    fun saysSoWhenThePasswordIsTooShort() = runTest {
        assertEquals(
            AccountResult.Failed(AccountFailure.WeakPassword),
            cloudSync().createAccount("grace@example.com", "abc"),
        )
    }

    @Test
    fun refusesAnInvalidEmailWithoutAskingTheServer() = runTest {
        assertEquals(AccountResult.Failed(AccountFailure.BadEmail), cloudSync().createAccount("ada", "analytical"))
        assertEquals(emptyList(), server.requests)
    }

    @Test
    fun refusesAShortPasswordWithoutAskingTheServer() = runTest {
        assertEquals(AccountResult.Failed(AccountFailure.WeakPassword), cloudSync().signIn(ADA, "abc"))
        assertEquals(emptyList(), server.requests)
    }

    @Test
    fun saysSoWhenTheServerCannotBeReached() = runTest {
        server.unreachable = true

        assertEquals(AccountResult.Failed(AccountFailure.Offline), cloudSync().signedIn())
    }

    @Test
    fun saysSoAfterTooManyTries() = runTest {
        server.signInStatus = HttpStatusCode.TooManyRequests

        assertEquals(AccountResult.Failed(AccountFailure.TooManyTries), cloudSync().signedIn())
    }

    @Test
    fun signingInOnANewDeviceBringsTheAccountsProgressAndAddsTheDevicesStamps() = runTest {
        server.progress = SyncedProgress(stamps = listOf(INDIA), home = INDIA, holder = "Ada", bestQuizScore = 8)
        device.writeProgress(SyncedProgress(stamps = listOf(GERMANY), home = GERMANY, bestQuizScore = 3))

        cloudSync().signedIn()

        val expected = SyncedProgress(stamps = listOf(INDIA, GERMANY), home = INDIA, holder = "Ada", bestQuizScore = 8)
        assertEquals(expected, device.readProgress())
        assertEquals(expected, server.progress)
    }

    @Test
    fun sendsAChangeMadeOnThisDeviceAfterAShortWait() = runTest {
        server.progress = SyncedProgress(stamps = listOf(INDIA), home = INDIA)
        val sync = cloudSync()
        sync.signedIn()

        sync.change(device.readProgress().copy(stamps = listOf(INDIA, JAPAN), home = JAPAN))
        settle()

        assertEquals(SyncedProgress(stamps = listOf(INDIA, JAPAN), home = JAPAN), server.progress)
    }

    @Test
    fun picksUpWhatAnotherDeviceSavedWhenTheAppStarts() = runTest {
        cloudSync().signedIn()
        server.progress = SyncedProgress(stamps = listOf(GERMANY))

        cloudSync()
        settle()

        assertEquals(listOf(GERMANY), device.readProgress().stamps)
    }

    @Test
    fun tellsThePassportWhenASyncBringsNewStamps() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        val pulls = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sync.pulled.toList(pulls) }
        server.progress = SyncedProgress(stamps = listOf(GERMANY, JAPAN))

        sync.sync()

        assertEquals(1, pulls.size)
    }

    @Test
    fun staysQuietWhenASyncBringsNothingNew() = runTest {
        server.progress = SyncedProgress(stamps = listOf(INDIA))
        val sync = cloudSync()
        sync.signedIn()
        val pulls = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sync.pulled.toList(pulls) }

        sync.sync()

        assertEquals(0, pulls.size)
    }

    @Test
    fun signsOutWhenTheSessionWasEndedElsewhere() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.refreshStatus = HttpStatusCode.Unauthorized

        assertEquals(AccountResult.Failed(AccountFailure.SessionEnded), sync.sync())
        assertEquals(AccountState.SignedOut, sync.state.value)
    }

    @Test
    fun staysSignedInWhenTheServerIsTooBusyToRefreshTheSession() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.refreshStatus = HttpStatusCode.TooManyRequests

        assertEquals(AccountResult.Failed(AccountFailure.TooManyTries), sync.sync())
        assertEquals(AccountState.SignedIn(ADA), sync.state.value)
    }

    @Test
    fun sendsAChangeAgainWhenSavingItFailed() = runTest {
        server.progress = SyncedProgress(home = INDIA)
        val sync = cloudSync()
        sync.signedIn()
        server.savingFails = true
        sync.change(device.readProgress().copy(home = JAPAN))
        settle()

        server.savingFails = false
        sync.sync()

        assertEquals(JAPAN, device.readProgress().home)
        assertEquals(JAPAN, server.progress?.home)
    }

    @Test
    fun staysSignedInWhenAChangeIsMadeDuringASync() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.refreshMillis = SLOW_REFRESH_MILLIS
        sync.change(SyncedProgress(stamps = listOf(INDIA)))
        // Past the wait before a sync, so the first sync is waiting for its new session.
        advanceTimeBy(DURING_SYNC_MILLIS)

        sync.change(SyncedProgress(stamps = listOf(INDIA, JAPAN)))
        settle()
        settle()

        assertEquals(AccountState.SignedIn(ADA), sync.state.value)
        assertEquals(listOf(INDIA, JAPAN), server.progress?.stamps)
    }

    @Test
    fun signingOutKeepsTheProgressOnTheDevice() = runTest {
        server.progress = SyncedProgress(stamps = listOf(INDIA))
        val sync = cloudSync()
        sync.signedIn()

        sync.signOut()

        assertEquals(AccountState.SignedOut, sync.state.value)
        assertEquals(listOf(INDIA), device.readProgress().stamps)
    }

    @Test
    fun deletesTheAccountButKeepsTheProgressOnTheDevice() = runTest {
        server.progress = SyncedProgress(stamps = listOf(INDIA))
        val sync = cloudSync()
        sync.signedIn()

        assertEquals(AccountResult.Done, sync.deleteAccount())

        assertEquals(AccountState.SignedOut, sync.state.value)
        assertNull(server.progress)
        assertTrue(ADA !in server.accounts)
        assertEquals(listOf(INDIA), device.readProgress().stamps)
    }

    @Test
    fun staysSignedInWhenTheAccountCannotBeDeletedOffline() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.unreachable = true

        assertEquals(AccountResult.Failed(AccountFailure.Offline), sync.deleteAccount())
        assertEquals(AccountState.SignedIn(ADA), sync.state.value)
    }

    @Test
    fun ignoresChangesWhileSignedOut() = runTest {
        cloudSync().changed()
        settle()

        assertNull(server.progress)
        assertEquals(emptyList(), server.requests)
    }

    @Test
    fun sendsTheProjectKeyAndTheUsersTokenToTheDatabase() = runTest {
        cloudSync().signedIn()

        val read = server.requests.first { it.url.encodedPath == "/rest/v1/progress" }
        assertEquals(FakeSupabase.PROJECT_KEY, read.headers["apikey"])
        assertEquals("Bearer access-1", read.headers["Authorization"])
    }

    @Test
    fun keepsTheProgressOfTwoAccountsOnOneDeviceApart() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        sync.change(SyncedProgress(stamps = listOf(INDIA), home = INDIA, holder = "Ada", onboardingDone = true))
        settle()
        sync.signOut()

        sync.createAccount(GRACE, GRACE_PASSWORD)

        assertEquals(SyncedProgress(onboardingDone = true), device.readProgress())
        assertEquals(SyncedProgress(onboardingDone = true), server.progressOf(GRACE))
        assertEquals(listOf(INDIA), server.progressOf(ADA)?.stamps)
    }

    @Test
    fun givesAnAccountBackTheStampsItNeverGotToSend() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.unreachable = true
        sync.change(SyncedProgress(stamps = listOf(JAPAN)))
        settle()
        sync.signOut()
        server.unreachable = false
        sync.createAccount(GRACE, GRACE_PASSWORD)
        sync.signOut()

        sync.signedIn()

        assertEquals(listOf(JAPAN), device.readProgress().stamps)
        assertEquals(listOf(JAPAN), server.progressOf(ADA)?.stamps)
        assertEquals(emptyList(), server.progressOf(GRACE)?.stamps.orEmpty())
    }

    @Test
    fun tellsThePassportWhenAnotherAccountTakesOver() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        sync.change(SyncedProgress(stamps = listOf(INDIA)))
        settle()
        sync.signOut()
        val pulls = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sync.pulled.toList(pulls) }

        sync.createAccount(GRACE, GRACE_PASSWORD)

        assertEquals(1, pulls.size)
    }

    @Test
    fun keepsTheProgressOfASessionFromBeforeAccountsWereKeptApart() = runTest {
        cloudSync().signedIn()
        // Versions up to 1.0.1 saved the session, but not whose progress it was.
        device.remove("progress_owner")
        device.writeProgress(SyncedProgress(stamps = listOf(INDIA), home = INDIA))
        device.hasUnsyncedChanges = true

        val updated = cloudSync()
        settle()

        assertEquals(AccountState.SignedIn(ADA), updated.state.value)
        assertEquals(SyncedProgress(stamps = listOf(INDIA), home = INDIA), device.readProgress())
        assertEquals(SyncedProgress(stamps = listOf(INDIA), home = INDIA), server.progress)
    }

    @Test
    fun aDeletedAccountsProgressGoesToTheNextAccount() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        sync.change(SyncedProgress(stamps = listOf(INDIA)))
        settle()
        sync.deleteAccount()

        sync.createAccount(GRACE, GRACE_PASSWORD)

        assertEquals(listOf(INDIA), server.progressOf(GRACE)?.stamps)
    }

    @Test
    fun staysSignedInWhenTheServerMerelyCannotAnswer() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.refreshStatus = HttpStatusCode.NotFound

        assertEquals(AccountResult.Failed(AccountFailure.Rejected), sync.sync())
        assertEquals(AccountState.SignedIn(ADA), sync.state.value)
    }

    @Test
    fun signsOutAtOnceWhileASyncHangs() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.refreshMillis = SLOW_REFRESH_MILLIS
        backgroundScope.launch { sync.sync() }
        runCurrent()

        sync.signOut()

        assertEquals(0, testScheduler.currentTime)
        assertEquals(AccountState.SignedOut, sync.state.value)
        settle()
        assertNull(device.getStringOrNull(REFRESH_TOKEN_KEY))
        assertEquals(AccountState.SignedOut, sync.state.value)
    }

    @Test
    fun leavesNoSessionBehindAfterSigningOutOffline() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.unreachable = true

        sync.signOut()
        settle()

        assertNull(device.getStringOrNull(REFRESH_TOKEN_KEY))
        assertNull(device.getStringOrNull(EMAIL_KEY))
    }

    @Test
    fun endsOnlyThisDevicesSessionWhenSigningOut() = runTest {
        val sync = cloudSync()
        sync.signedIn()

        sync.signOut()
        settle()

        val logout = server.requests.single { it.url.encodedPath == "/auth/v1/logout" }
        assertEquals("local", logout.url.parameters["scope"])
    }

    @Test
    fun leavesNoSessionBehindAfterDeletingTheAccount() = runTest {
        val sync = cloudSync()
        sync.signedIn()

        sync.deleteAccount()

        assertNull(device.getStringOrNull(REFRESH_TOKEN_KEY))
        assertNull(device.getStringOrNull(EMAIL_KEY))
    }

    @Test
    fun neverClaimsToHaveDeletedAnAccountWhoseSessionEnded() = runTest {
        val sync = cloudSync()
        sync.signedIn()
        server.refreshStatus = HttpStatusCode.Unauthorized

        assertEquals(AccountResult.Failed(AccountFailure.SessionEnded), sync.deleteAccount())
        assertTrue(ADA in server.accounts)
    }
}
