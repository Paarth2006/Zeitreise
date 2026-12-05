package com.paarth.zeitreise.ui.timetravel

import com.paarth.zeitreise.ai.GuidePlace
import com.paarth.zeitreise.data.GuideRepository
import com.paarth.zeitreise.data.HistoryRepository
import com.paarth.zeitreise.data.LandmarkHistory
import com.paarth.zeitreise.data.SettingsFactCursor
import com.paarth.zeitreise.domain.CountryOutline
import com.paarth.zeitreise.domain.CountryRing
import com.paarth.zeitreise.domain.GuideAnswer
import com.paarth.zeitreise.domain.HistoricLandmark
import com.paarth.zeitreise.domain.HistoricalMap
import com.paarth.zeitreise.domain.MAP_YEARS
import com.paarth.zeitreise.domain.Realm
import com.paarth.zeitreise.globe.GeoPoint
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private val ROME = Realm(
    name = "Rome",
    partOf = null,
    outlines = listOf(
        CountryOutline(
            CountryRing(doubleArrayOf(10.0, 40.0, 14.0, 40.0, 14.0, 44.0, 10.0, 44.0, 10.0, 40.0)),
            emptyList(),
        ),
    ),
)

/**
 * A history with a map for every year, unless [down], and a record of the years asked for. Rome is
 * on every map except the one for [romeGoneIn], where its land belongs to [heir], if there is one.
 */
private class FakeHistory(var down: Boolean = false, var romeGoneIn: Int? = null, var heir: String? = null) :
    HistoryRepository {
    val asked = mutableListOf<Int>()

    override suspend fun mapOf(year: Int): HistoricalMap {
        asked += year
        check(!down) { "No connection" }
        // A new Realm each time, as a downloaded map would have.
        val holder = if (year == romeGoneIn) heir else ROME.name
        val realms = listOfNotNull(holder).map { Realm(it, null, ROME.outlines) }
        return HistoricalMap(year = year, realms = realms, unclaimedLand = emptyList())
    }
}

/** The Colosseum, built in AD 82, and a landmark that stood only until AD 100. */
private val COLOSSEUM = HistoricLandmark("Colosseum", "Colosseum", GeoPoint(41.89, 12.49), built = 82)
private val GONE_BY_100 = HistoricLandmark("Old Tower", "Old Tower", GeoPoint(40.0, 10.0), built = -300, until = 100)

private object Landmarks : LandmarkHistory {
    override suspend fun standingIn(year: Int) = listOf(GONE_BY_100, COLOSSEUM).filter { it.standsIn(year) }
}

private object NoGuide : GuideRepository {
    override suspend fun storyFor(place: GuidePlace): GuideAnswer? = null
}

@OptIn(ExperimentalCoroutinesApi::class)
class TimeTravelViewModelTest {

    private val history = FakeHistory()

    /** Runs [test] with the view model's main dispatcher on the test's scheduler. */
    private fun travel(test: suspend TestScope.(TimeTravelViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            test(TimeTravelViewModel(history, Landmarks, NoGuide, SettingsFactCursor(MapSettings())))
            // Let pending work finish before the main dispatcher is reset.
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun opensOnTheMapOf1492() = travel { viewModel ->
        viewModel.start()
        advanceUntilIdle()

        val state = assertIs<TimeTravelState.On>(viewModel.state.value)
        assertEquals(1492, state.year)
        assertEquals(1492, assertIs<PastMap.Ready>(state.map).map.year)
    }

    @Test
    fun downloadsOnlyTheYearTheSliderSettlesOn() = travel { viewModel ->
        viewModel.start()
        advanceUntilIdle()
        history.asked.clear()

        (0..5).forEach(viewModel::selectYear)
        advanceUntilIdle()

        assertEquals(listOf(MAP_YEARS[5]), history.asked)
    }

    @Test
    fun saysSoWhenTheMapCannotBeDownloadedAndTriesAgain() = travel { viewModel ->
        history.down = true
        viewModel.start()
        advanceUntilIdle()
        assertEquals(PastMap.Failed, (viewModel.state.value as TimeTravelState.On).map)

        history.down = false
        viewModel.retry()
        advanceUntilIdle()

        assertIs<PastMap.Ready>((viewModel.state.value as TimeTravelState.On).map)
    }

    @Test
    fun clearsTheRealmWhenTheYearChanges() = travel { viewModel ->
        viewModel.start()
        advanceUntilIdle()
        viewModel.selectRealm(ROME)

        viewModel.selectYear(0)

        assertEquals(null, (viewModel.state.value as TimeTravelState.On).selected)
    }

    @Test
    fun pinsTheLandmarksThatStoodInTheYearShown() = travel { viewModel ->
        viewModel.start()
        viewModel.selectYear(MAP_YEARS.indexOf(-100))
        advanceUntilIdle()
        assertEquals(listOf(GONE_BY_100), (viewModel.state.value as TimeTravelState.On).landmarks)

        viewModel.selectYear(MAP_YEARS.indexOf(1492))
        advanceUntilIdle()
        assertEquals(listOf(COLOSSEUM), (viewModel.state.value as TimeTravelState.On).landmarks)
    }

    @Test
    fun comesBackToToday() = travel { viewModel ->
        viewModel.start()
        viewModel.stop()

        assertEquals(TimeTravelState.Off, viewModel.state.value)
    }

    @Test
    fun keepsTheRealmWhenSteppingToTheNextMap() = travel { viewModel ->
        viewModel.start()
        advanceUntilIdle()
        viewModel.selectRealm(ROME)

        viewModel.stepRealmYear(1)
        advanceUntilIdle()

        val state = assertIs<TimeTravelState.On>(viewModel.state.value)
        assertEquals(1500, state.year)
        assertEquals("Rome", state.selected?.name)
        assertEquals(null, state.followed)
        assertEquals(null, state.formerly)
    }

    @Test
    fun showsWhoHeldTheLandWhenTheRealmIsGone() = travel { viewModel ->
        history.romeGoneIn = 1500
        history.heir = "Ostrogoths"
        viewModel.start()
        advanceUntilIdle()
        viewModel.selectRealm(ROME)

        viewModel.stepRealmYear(1)
        advanceUntilIdle()

        val state = assertIs<TimeTravelState.On>(viewModel.state.value)
        assertEquals("Ostrogoths", state.selected?.name)
        assertEquals("Rome", state.formerly)
    }

    @Test
    fun followsTheRealmIntoAYearWhoseMapLacksIt() = travel { viewModel ->
        history.romeGoneIn = MAP_YEARS[MAP_YEARS.indexOf(1492) - 1]
        viewModel.start()
        advanceUntilIdle()
        viewModel.selectRealm(ROME)

        viewModel.stepRealmYear(-1)
        advanceUntilIdle()

        val state = assertIs<TimeTravelState.On>(viewModel.state.value)
        assertEquals(null, state.selected)
        assertEquals("Rome", state.realmName)
        assertIs<PastMap.Ready>(state.map)
    }

    @Test
    fun picksTheRealmUpAgainOnALaterMap() = travel { viewModel ->
        history.romeGoneIn = MAP_YEARS[MAP_YEARS.indexOf(1492) - 1]
        viewModel.start()
        advanceUntilIdle()
        viewModel.selectRealm(ROME)
        viewModel.stepRealmYear(-1)
        advanceUntilIdle()

        viewModel.stepRealmYear(1)
        advanceUntilIdle()

        assertEquals("Rome", (viewModel.state.value as TimeTravelState.On).selected?.name)
    }

    @Test
    fun doesNotStepPastTheLastMap() = travel { viewModel ->
        viewModel.start()
        viewModel.selectYear(MAP_YEARS.lastIndex)
        advanceUntilIdle()
        viewModel.selectRealm(ROME)

        viewModel.stepRealmYear(1)

        assertEquals(MAP_YEARS.lastIndex, (viewModel.state.value as TimeTravelState.On).yearIndex)
    }
}
