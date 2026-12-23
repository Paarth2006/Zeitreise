package com.paarth.zeitreise.ui.explore

import com.paarth.zeitreise.data.ExploreRepository
import com.paarth.zeitreise.domain.Country
import com.paarth.zeitreise.domain.HistoricLandmark
import com.paarth.zeitreise.domain.Landmark
import com.paarth.zeitreise.domain.PlacesToVisit
import com.paarth.zeitreise.domain.StorySource
import com.paarth.zeitreise.domain.Subdivision
import com.paarth.zeitreise.domain.WikiArticle
import com.paarth.zeitreise.globe.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private val COLOSSUS = HistoricLandmark(
    name = "Colossus of Rhodes",
    wikipediaTitle = "Colossus of Rhodes",
    location = GeoPoint(latitude = 36.45, longitude = 28.23),
    built = -280,
    until = -226,
)

/** Finds the landmark's article only while [online]. */
private class FakeExploreRepository(var online: Boolean) : ExploreRepository {
    override suspend fun placesToVisit(country: Country, subdivision: Subdivision?) =
        PlacesToVisit(landmarks = emptyList(), source = StorySource.Wikipedia)

    override suspend fun factsAbout(landmark: Landmark) = listOf("It fell in an earthquake.")

    override suspend fun landmarkFor(pin: HistoricLandmark): Landmark? = if (online) {
        val article = WikiArticle(title = pin.wikipediaTitle, extract = "A statue.", pageUrl = "https://example.org")
        Landmark(pin.name, article, pin.location)
    } else {
        null
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @BeforeTest
    fun useATestDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun giveTheDispatcherBack() = Dispatchers.resetMain()

    @Test
    fun saysSoWhenALandmarksArticleCannotBeLoadedAndTriesAgain() = runTest {
        val repository = FakeExploreRepository(online = false)
        val viewModel = ExploreViewModel(repository)

        viewModel.openHistoric(COLOSSUS)

        val card = assertNotNull(viewModel.openCard.value)
        assertEquals("Colossus of Rhodes", card.landmark.name)
        assertEquals(true, card.unreachable)

        repository.online = true
        viewModel.retryHistoric()

        assertEquals(listOf("It fell in an earthquake."), viewModel.openCard.value?.facts)
        assertEquals(false, viewModel.openCard.value?.unreachable)
    }
}
