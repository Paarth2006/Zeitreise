package com.paarth.zeitreise.data

import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** Runs what is waiting last first, the worst order a pool of threads could pick. */
private class BackwardsDispatcher : CoroutineDispatcher() {
    private val waiting = ArrayDeque<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        waiting.addLast(block)
    }

    fun runAll() {
        while (waiting.isNotEmpty()) waiting.removeLast().run()
    }
}

class ProgressStoreTest {

    @Test
    fun savesChangesInTheOrderTheyWereMade() = runTest {
        val dispatcher = BackwardsDispatcher()
        val settings = MapSettings()
        val passport = SettingsPassport(ProgressStore(settings, dispatcher))

        val typing = listOf("A", "Ad", "Ada").map { name ->
            launch(start = CoroutineStart.UNDISPATCHED) { passport.setHolder(name) }
        }
        while (typing.any { it.isActive }) {
            dispatcher.runAll()
            testScheduler.advanceUntilIdle()
        }

        assertEquals("Ada", settings.getStringOrNull(HOLDER_KEY))
    }
}
