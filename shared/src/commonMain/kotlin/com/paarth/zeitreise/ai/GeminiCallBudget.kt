package com.paarth.zeitreise.ai

import com.russhwolf.settings.Settings
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/** Requests allowed in any minute: below the free tier's limit, so a burst of taps never reaches it. */
internal const val CALLS_PER_MINUTE: Int = 4

/** Requests allowed in a day: well below the free tier's daily limit, which is the scarcer one. */
internal const val CALLS_PER_DAY: Int = 20

private const val MINUTE_MILLIS = 60_000L
private const val DAY_MILLIS = 86_400_000L

/**
 * Gemini's daily quota resets at midnight Pacific time. Counting days from UTC-8 means the app's
 * day never ends before Google's does, even in summer time.
 */
private const val PACIFIC_OFFSET_MILLIS = 8 * 3_600_000L

private const val KEY_RECENT_CALLS = "gemini.recentCalls"
private const val KEY_DAY = "gemini.day"
private const val KEY_DAY_CALLS = "gemini.dayCalls"
private const val KEY_PAUSED_UNTIL = "gemini.pausedUntil"

/** Whether a request to Gemini may be sent now. */
internal enum class BudgetCheck {
    /** Yes, and it has been counted. */
    Allowed,

    /** No: this minute's requests are used up, or Gemini asked for a pause. */
    MinuteUsed,

    /** No: today's requests are used up. */
    DayUsed,
}

/**
 * Keeps the app's Gemini requests inside the free tier, so the key is never cut off. It counts
 * every request before it is sent and saves the counts, so restarting the app doesn't reset them.
 * When it says no, the guide falls back to the bundled content and Wikipedia instead.
 *
 * @param now the current time in milliseconds since 1970.
 */
internal class GeminiCallBudget(
    private val settings: Settings,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val perMinute: Int = CALLS_PER_MINUTE,
    private val perDay: Int = CALLS_PER_DAY,
) {
    private val mutex = Mutex()

    /** Counts one request if the budget allows it, or says which limit is reached. */
    suspend fun take(): BudgetCheck = mutex.withLock {
        val time = now()
        val day = dayOf(time)
        val callsToday = if (settings.getLong(KEY_DAY, -1L) == day) settings.getInt(KEY_DAY_CALLS, 0) else 0
        val lastMinute = settings.getString(KEY_RECENT_CALLS, "")
            .split(',')
            .mapNotNull(String::toLongOrNull)
            .filter { time - it < MINUTE_MILLIS }
        when {
            callsToday >= perDay -> BudgetCheck.DayUsed
            time < settings.getLong(KEY_PAUSED_UNTIL, 0L) || lastMinute.size >= perMinute -> BudgetCheck.MinuteUsed
            else -> {
                settings.putLong(KEY_DAY, day)
                settings.putInt(KEY_DAY_CALLS, callsToday + 1)
                settings.putString(KEY_RECENT_CALLS, (lastMinute + time).joinToString(","))
                BudgetCheck.Allowed
            }
        }
    }

    /**
     * Gemini turned a request down for quota. Waits a minute before the next one, or, if the daily
     * quota is used up, until tomorrow.
     */
    suspend fun rejected(daily: Boolean): Unit = mutex.withLock {
        val time = now()
        if (daily) {
            settings.putLong(KEY_DAY, dayOf(time))
            settings.putInt(KEY_DAY_CALLS, perDay)
        } else {
            settings.putLong(KEY_PAUSED_UNTIL, time + MINUTE_MILLIS)
        }
    }

    private fun dayOf(time: Long) = (time - PACIFIC_OFFSET_MILLIS) / DAY_MILLIS
}
