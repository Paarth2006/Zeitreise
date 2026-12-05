package com.paarth.zeitreise.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuideNoticeTest {

    @Test
    fun staysQuietAboutABusyGuideWhenAStoryIsShownAnyway() {
        assertFalse(GuideNotice.Unavailable.isWorthShowing(hasContent = true))
        assertFalse(GuideNotice.RateLimited.isWorthShowing(hasContent = true))
    }

    @Test
    fun explainsWhyWhenThereIsNothingElseToShow() {
        GuideNotice.entries.forEach { assertTrue(it.isWorthShowing(hasContent = false), "$it was hidden") }
    }

    @Test
    fun alwaysSaysWhenTodaysLimitIsUsedUp() {
        assertTrue(GuideNotice.DailyLimitReached.isWorthShowing(hasContent = true))
    }
}
