package com.paarth.zeitreise.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class EraTest {

    @Test
    fun placesTheOldestMapInTheOldStoneAge() {
        assertEquals(Era.OldStoneAge, eraOf(MAP_YEARS.first()))
    }

    @Test
    fun startsTheAgeOfDiscoveryIn1492() {
        assertEquals(Era.MiddleAges, eraOf(1400))
        assertEquals(Era.AgeOfDiscovery, eraOf(1492))
    }

    @Test
    fun putsEachTwentiethCenturyMapInItsEra() {
        assertEquals(Era.WorldWars, eraOf(1938))
        assertEquals(Era.ColdWar, eraOf(1960))
        assertEquals(Era.Modern, eraOf(1994))
    }

    @Test
    fun countsYearsBeforeChristAsNegative() {
        assertEquals(Era.BronzeAge, eraOf(-1500))
        assertEquals(Era.Antiquity, eraOf(-500))
    }
}
