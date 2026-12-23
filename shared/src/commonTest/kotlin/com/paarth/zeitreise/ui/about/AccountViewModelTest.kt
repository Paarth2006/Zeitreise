package com.paarth.zeitreise.ui.about

import com.paarth.zeitreise.sync.Account
import com.paarth.zeitreise.sync.AccountFailure
import com.paarth.zeitreise.sync.AccountResult
import com.paarth.zeitreise.sync.AccountState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val EMAIL = "ada@example.com"

/** An account that is signed in, and whose deletion ends once the test completes [deletion]. */
private class FakeAccount : Account {
    val deletion = CompletableDeferred<AccountResult>()
    override val state = MutableStateFlow<AccountState>(AccountState.SignedIn(EMAIL))

    override suspend fun createAccount(email: String, password: String) = signIn(email, password)

    override suspend fun signIn(email: String, password: String): AccountResult {
        state.value = AccountState.SignedIn(email)
        return AccountResult.Done
    }

    override suspend fun signOut() {
        state.value = AccountState.SignedOut
    }

    override suspend fun deleteAccount(): AccountResult = deletion.await().also {
        if (it == AccountResult.Done) state.value = AccountState.SignedOut
    }

    override suspend fun sync(): AccountResult = AccountResult.Done
}

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    private val account = FakeAccount()

    @BeforeTest
    fun useATestDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun giveTheDispatcherBack() = Dispatchers.resetMain()

    @Test
    fun asksBeforeDeletingTheAccount() = runTest {
        val viewModel = AccountViewModel(account)

        viewModel.confirmDelete(asking = true)
        assertEquals(AccountUiState.SignedIn(EMAIL, confirmingDelete = true), viewModel.state.value)

        viewModel.confirmDelete(asking = false)
        assertEquals(AccountUiState.SignedIn(EMAIL), viewModel.state.value)
    }

    @Test
    fun showsThatTheAccountIsBeingDeletedAndThenThatItIsGone() = runTest {
        val viewModel = AccountViewModel(account)
        viewModel.confirmDelete(asking = true)

        viewModel.deleteAccount()
        assertEquals(AccountUiState.SignedIn(EMAIL, busy = true, confirmingDelete = true), viewModel.state.value)

        account.deletion.complete(AccountResult.Done)
        assertEquals(AccountUiState.SignedOut(justDeleted = true), viewModel.state.value)
    }

    @Test
    fun keepsAskingWhenTheAccountCouldNotBeDeleted() = runTest {
        val viewModel = AccountViewModel(account)
        viewModel.confirmDelete(asking = true)

        viewModel.deleteAccount()
        account.deletion.complete(AccountResult.Failed(AccountFailure.Offline))

        assertEquals(
            AccountUiState.SignedIn(EMAIL, failure = AccountFailure.Offline, confirmingDelete = true),
            viewModel.state.value,
        )
    }

    @Test
    fun forgetsTheDeletedAccountOnTheNextSignIn() = runTest {
        val viewModel = AccountViewModel(account)
        viewModel.deleteAccount()
        account.deletion.complete(AccountResult.Done)

        viewModel.signIn(EMAIL, "analytical-engine")
        viewModel.signOut()

        assertEquals(AccountUiState.SignedOut(), viewModel.state.value)
    }

    @Test
    fun signsOutWhileSomethingElseIsStillRunning() = runTest {
        val viewModel = AccountViewModel(account)
        viewModel.deleteAccount()

        viewModel.signOut()

        assertEquals(AccountState.SignedOut, account.state.value)
    }
}
