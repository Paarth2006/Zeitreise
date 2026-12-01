package com.paarth.zeitreise.ai

import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GeminiCallBudgetTest {

    private val settings = MapSettings()
    private var time = START

    private fun budget(perMinute: Int = 2, perDay: Int = 5) =
        GeminiCallBudget(settings, now = { time }, perMinute = perMinute, perDay = perDay)

    @Test
    fun allowsRequestsUpToThePerMinuteLimit() = runTest {
        val budget = budget()

        assertEquals(BudgetCheck.Allowed, budget.take())
        assertEquals(BudgetCheck.Allowed, budget.take())
        assertEquals(BudgetCheck.MinuteUsed, budget.take())
    }

    @Test
    fun allowsMoreOnceAMinuteHasPassed() = runTest {
        val budget = budget()
        repeat(2) { budget.take() }

        time += MINUTE

        assertEquals(BudgetCheck.Allowed, budget.take())
    }

    @Test
    fun stopsForTheDayOnceTheDailyLimitIsUsed() = runTest {
        val budget = budget(perMinute = 10, perDay = 3)
        repeat(3) { budget.take() }

        time += MINUTE * 30

        assertEquals(BudgetCheck.DayUsed, budget.take())
    }

    @Test
    fun startsAFreshDayAfterMidnightPacificTime() = runTest {
        val budget = budget(perMinute = 10, perDay = 1)
        budget.take()

        time += DAY

        assertEquals(BudgetCheck.Allowed, budget.take())
    }

    @Test
    fun keepsItsCountsAcrossRestarts() = runTest {
        repeat(2) { budget().take() }

        assertEquals(BudgetCheck.MinuteUsed, budget().take())
    }

    @Test
    fun pausesForAMinuteWhenGeminiSaysSlowDown() = runTest {
        val budget = budget(perMinute = 10)
        budget.rejected(daily = false)

        assertEquals(BudgetCheck.MinuteUsed, budget.take())
        time += MINUTE
        assertEquals(BudgetCheck.Allowed, budget.take())
    }

    @Test
    fun stopsUntilTomorrowWhenGeminiSaysTheDayIsUsed() = runTest {
        val budget = budget(perMinute = 10)
        budget.rejected(daily = true)

        assertEquals(BudgetCheck.DayUsed, budget.take())
        time += DAY
        assertEquals(BudgetCheck.Allowed, budget.take())
    }

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 86_400_000L

        /** Noon Pacific time on 1 December 2026, well away from a day boundary. */
        const val START = 1_796_155_200_000L
    }
}
