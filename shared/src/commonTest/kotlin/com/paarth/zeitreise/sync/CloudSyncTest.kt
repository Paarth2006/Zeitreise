package com.paarth.zeitreise.sync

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
            settings = device,
            scope = backgroundScope,
            dispatcher = dispatcher,
        )
    }

    /** Lets the sync's background work run, which `advanceUntilIdle` leaves out. */
    private fun TestScope.settle() {
        advanceTimeBy(SETTLE_MILLIS)
        runCurrent()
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

        assertEquals(AccountResult.Done, sync.createAccount("grace@example.com", "cobol-1959"))
        assertEquals(AccountState.SignedIn("grace@example.com"), sync.state.value)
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

        device.writeProgress(device.readProgress().copy(stamps = listOf(INDIA, JAPAN), home = JAPAN))
        sync.changed()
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

        assertEquals(AccountResult.Failed(AccountFailure.Rejected), sync.sync())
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
        device.writeProgress(device.readProgress().copy(home = JAPAN))
        server.savingFails = true
        sync.changed()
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
        device.writeProgress(SyncedProgress(stamps = listOf(INDIA)))
        sync.changed()
        // Past the wait before a sync, so the first sync is waiting for its new session.
        advanceTimeBy(DURING_SYNC_MILLIS)

        device.writeProgress(SyncedProgress(stamps = listOf(INDIA, JAPAN)))
        sync.changed()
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
}
