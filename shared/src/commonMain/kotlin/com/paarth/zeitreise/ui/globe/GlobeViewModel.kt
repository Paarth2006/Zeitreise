package com.paarth.zeitreise.ui.globe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paarth.zeitreise.ai.GuidePlace
import com.paarth.zeitreise.data.CountryRepository
import com.paarth.zeitreise.data.DayClock
import com.paarth.zeitreise.data.FactCursor
import com.paarth.zeitreise.data.GuideRepository
import com.paarth.zeitreise.data.Passport
import com.paarth.zeitreise.data.SubdivisionRepository
import com.paarth.zeitreise.domain.Country
import com.paarth.zeitreise.domain.SearchResult
import com.paarth.zeitreise.domain.Subdivision
import com.paarth.zeitreise.domain.countryOfTheDay
import com.paarth.zeitreise.domain.passportKey
import com.paarth.zeitreise.domain.searchPlaces
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The globe screen's view model. It handles loading, selection, search and stories, and stamps
 * every opened country in the [passport], which also keeps the user's home country.
 */
internal class GlobeViewModel(
    private val countries: CountryRepository,
    private val subdivisions: SubdivisionRepository,
    private val passport: Passport,
    private val dayClock: DayClock,
    guide: GuideRepository,
    factCursor: FactCursor,
) : ViewModel() {

    private val storyTeller = StoryTeller(guide, factCursor)

    private val _uiState = MutableStateFlow<GlobeUiState>(GlobeUiState.Loading)

    /** The current state of the globe screen. */
    val uiState: StateFlow<GlobeUiState> = _uiState.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchResult>>(emptyList())

    /** Results of the latest search, best first. Empty if nothing is being searched. */
    val searchResults: StateFlow<List<SearchResult>> = _searchResults.asStateFlow()

    private val _story = MutableStateFlow<StoryState>(StoryState.Idle)

    /** The story for the selected state, or for the selected country if no state is selected. */
    val story: StateFlow<StoryState> = _story.asStateFlow()

    private val _newStamp = MutableStateFlow<Country?>(null)

    /** The selected country, if it was just stamped for the first time. */
    val newStamp: StateFlow<Country?> = _newStamp.asStateFlow()

    private val _stampCount = MutableStateFlow(0)

    /** How many countries are stamped in the passport, for the badge on the Passport button. */
    val stampCount: StateFlow<Int> = _stampCount.asStateFlow()

    /** Reads the number of stamps again after one may have been added. */
    private val recountStamps: suspend () -> Unit = { _stampCount.value = passport.stamps().size }

    private val storyRetries = MutableStateFlow(0)
    private var subdivisionLoad: Job? = null
    private var searchJob: Job? = null

    init {
        loadCountries()
        viewModelScope.launch {
            // A new selection cancels the previous story's loading.
            val focusedPlace = _uiState.map { (it as? GlobeUiState.Ready)?.focusedPlace() }.distinctUntilChanged()
            combine(focusedPlace, storyRetries) { place, _ -> place }
                .collectLatest { place ->
                    storyTeller.storiesFor(place).collect { _story.value = it }
                }
        }
        viewModelScope.launch {
            // A sync can bring stamps and a home country from another device.
            passport.outsideChanges.collect {
                recountStamps()
                val homeKey = passport.home()
                updateReady { state -> state.copy(home = state.countries.firstOrNull { it.passportKey == homeKey }) }
            }
        }
    }

    /** Shows the next fact, wrapping around after the last. */
    fun nextFact() {
        _story.update { state ->
            if (state is StoryState.Ready) storyTeller.nextFact(state) else state
        }
    }

    /** Retries loading the story. */
    fun retryStory() {
        storyRetries.update { it + 1 }
    }

    /** Saves [country] as the user's home country and stamps it in the passport, as their first stamp. */
    fun chooseHome(country: Country) {
        updateReady { it.copy(home = country) }
        viewModelScope.launch {
            passport.setHome(country)
            recountStamps()
        }
    }

    /** Searches for [query]. A blank query clears the results. */
    fun search(query: String) {
        searchJob?.cancel()
        val ready = _uiState.value as? GlobeUiState.Ready
        if (query.isBlank() || ready == null) {
            _searchResults.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            _searchResults.value = searchPlaces(query, ready.countries, subdivisions.loadNames())
        }
    }

    /** Opens the best match for [query] when the user presses Search instead of picking a result. */
    fun submitSearch(query: String) {
        val ready = _uiState.value as? GlobeUiState.Ready ?: return
        if (query.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searchPlaces(query, ready.countries, subdivisions.loadNames()).firstOrNull()?.let(::choose)
        }
    }

    /** Opens the picked search result and clears the results. */
    fun choose(result: SearchResult) {
        searchJob?.cancel()
        _searchResults.value = emptyList()
        when (result) {
            is SearchResult.CountryMatch -> select(result.country, subdivisionName = null)
            is SearchResult.SubdivisionMatch -> select(result.country, subdivisionName = result.name)
        }
    }

    /** Selects a state of the selected country, or clears it if `null`. */
    fun selectSubdivision(subdivision: Subdivision?) {
        updateReady { it.copy(selectedSubdivision = subdivision) }
    }

    /**
     * Selects [country] (or clears the selection if `null`) and loads its states. Search passes
     * [subdivisionName] to select one of those states once they're loaded.
     */
    fun select(country: Country?, subdivisionName: String? = null) {
        subdivisionLoad?.cancel()
        updateReady { it.copy(selected = country, subdivisions = emptyList(), selectedSubdivision = null) }
        _newStamp.value = null
        if (country == null) return
        viewModelScope.launch {
            val firstStamp = passport.stamp(country)
            if (firstStamp) recountStamps()
            // Only show "new stamp" if the country is still selected.
            if (firstStamp && (_uiState.value as? GlobeUiState.Ready)?.selected == country) _newStamp.value = country
        }
        subdivisionLoad = viewModelScope.launch {
            val loaded = subdivisions.loadSubdivisions(country)
            val chosen = subdivisionName?.let { name -> loaded.firstOrNull { it.name == name } }
            updateReady { state ->
                val stillSelected = state.selected == country
                if (stillSelected) state.copy(subdivisions = loaded, selectedSubdivision = chosen) else state
            }
        }
    }

    /** Loads the countries, when the app starts and again if that failed. */
    fun loadCountries() {
        _uiState.value = GlobeUiState.Loading
        viewModelScope.launch {
            recountStamps()
            val homeKey = passport.home()
            _uiState.value = runCatching { countries.loadCountries() }
                .onFailure { if (it is CancellationException) throw it }
                .fold(
                    onSuccess = { loaded ->
                        GlobeUiState.Ready(
                            countries = loaded,
                            countryOfTheDay = countryOfTheDay(loaded, dayClock.today()),
                            home = homeKey?.let { key -> loaded.firstOrNull { it.passportKey == key } },
                        )
                    },
                    onFailure = { GlobeUiState.Failed },
                )
        }
    }

    private inline fun updateReady(transform: (GlobeUiState.Ready) -> GlobeUiState.Ready) {
        _uiState.update { state -> if (state is GlobeUiState.Ready) transform(state) else state }
    }
}

/** The selected state, or the selected country if no state is selected. */
private fun GlobeUiState.Ready.focusedPlace(): GuidePlace? {
    val country = selected ?: return null
    val subdivision = selectedSubdivision
    return if (subdivision != null) {
        val kind = subdivision.kind.ifBlank { "region" }.lowercase()
        GuidePlace(subdivision.name, "a $kind of ${country.name}", subdivision.wikidataId)
    } else {
        GuidePlace(country.name, "a country in ${country.continent}", country.wikidataId)
    }
}
