package com.paarth.zeitreise.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val SQUARE = listOf(
    CountryOutline(CountryRing(doubleArrayOf(0.0, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0, 1.0, 0.0, 0.0)), emptyList()),
)

private fun mapWith(vararg names: String) =
    HistoricalMap(year = 1500, realms = names.map { Realm(it, null, SQUARE) }, unclaimedLand = emptyList())

class HistoricalMapTest {

    @Test
    fun writesARecentYearAsItIs() {
        assertEquals("1492", yearDigits(1492))
    }

    @Test
    fun dropsTheSignOfAYearBeforeChrist() {
        assertEquals("500", yearDigits(-500))
    }

    @Test
    fun groupsTheDeepPastByThousands() {
        assertEquals("123,000", yearDigits(-123_000))
        assertEquals("10,000", yearDigits(-10_000))
    }

    @Test
    fun listsTheMapYearsOldestFirstWithoutRepeats() {
        assertEquals(MAP_YEARS.sorted().distinct(), MAP_YEARS)
    }

    @Test
    fun findsARealmByItsName() {
        assertEquals("Ming Empire", mapWith("Ming Chinese Empire", "Ming Empire").realmCalled("Ming Empire")?.name)
    }

    @Test
    fun findsARealmWhoseNameOnlyChangedItsKind() {
        assertEquals("Ming Chinese Empire", mapWith("Ming Chinese Empire").realmCalled("Ming Empire")?.name)
    }

    @Test
    fun doesNotMistakeADifferentRealmWithASharedWord() {
        assertNull(mapWith("Eastern Roman Empire").realmCalled("Holy Roman Empire"))
    }

    @Test
    fun findsNothingWhenTheRealmIsGone() {
        assertNull(mapWith("Qing Empire").realmCalled("Ming Empire"))
    }
}
