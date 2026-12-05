package com.paarth.zeitreise.ui.timetravel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paarth.zeitreise.ai.GuidePlace
import com.paarth.zeitreise.data.FactCursor
import com.paarth.zeitreise.data.GuideRepository
import com.paarth.zeitreise.data.HistoryRepository
import com.paarth.zeitreise.data.LandmarkHistory
import com.paarth.zeitreise.domain.MAP_YEARS
import com.paarth.zeitreise.domain.Realm
import com.paarth.zeitreise.domain.realmCalled
import com.paarth.zeitreise.domain.territoryAt
import com.paarth.zeitreise.ui.globe.StoryState
import com.paarth.zeitreise.ui.globe.StoryTeller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Wait this long after the slider stops before downloading, so a drag only loads one map. */
private const val SETTLE_MILLIS = 250L

/** The year Time Travel starts on. */
private const val FIRST_YEAR = 1492

/** The Time Travel view model: the selected year, its map, the selected realm and its story. */
public class TimeTravelViewModel(
    private val history: HistoryRepository,
    private val landmarks: LandmarkHistory,
    guide: GuideRepository,
    factCursor: FactCursor,
) : ViewModel() {

    private val storyTeller = StoryTeller(guide, factCursor)

    private val _state = MutableStateFlow<TimeTravelState>(TimeTravelState.Off)

    /** The Time Travel state. */
    public val state: StateFlow<TimeTravelState> = _state.asStateFlow()

    private val _story = MutableStateFlow<StoryState>(StoryState.Idle)

    /** The story for the selected realm. */
    public val story: StateFlow<StoryState> = _story.asStateFlow()

    private val retries = MutableStateFlow(0)
    private val storyRetries = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            val year = _state.map { (it as? TimeTravelState.On)?.yearIndex }.distinctUntilChanged()
            // A new year or a retry cancels the previous download.
            combine(year, retries) { index, _ -> index }.collectLatest { index -> if (index != null) load(index) }
        }
        viewModelScope.launch {
            val realm = _state.map { (it as? TimeTravelState.On)?.let { on -> on.selected to on.year } }
                .distinctUntilChanged()
            combine(realm, storyRetries) { selection, _ -> selection }.collectLatest { selection ->
                val place = selection?.let { (selected, year) -> selected?.guidePlace(year) }
                storyTeller.storiesFor(place).collect { _story.value = it }
            }
        }
    }

    /** Starts Time Travel at 1492. */
    public fun start() {
        if (_state.value is TimeTravelState.Off) _state.value = TimeTravelState.On(MAP_YEARS.indexOf(FIRST_YEAR))
    }

    /** Goes back to today. */
    public fun stop() {
        _state.value = TimeTravelState.Off
    }

    /** Shows the map for the year at [index] of [MAP_YEARS]. */
    public fun selectYear(index: Int) {
        _state.update { state ->
            if (state is TimeTravelState.On && state.yearIndex != index) {
                // Keep the old landmarks until the new ones load, so the pins don't flicker.
                TimeTravelState.On(index.coerceIn(MAP_YEARS.indices), PastMap.Loading, landmarks = state.landmarks)
            } else {
                state
            }
        }
    }

    /** Retries downloading the map. */
    public fun retry() {
        retries.update { it + 1 }
    }

    /** Selects [realm], or clears it if `null`. */
    public fun selectRealm(realm: Realm?) {
        _state.update { state ->
            if (state is TimeTravelState.On) state.copy(selected = realm, followed = null, formerly = null) else state
        }
    }

    /**
     * Moves [steps] map years on, such as -1 for the year before, and keeps the realm on the card, so
     * the user can watch it grow and shrink. If the realm isn't on that year's map, the card shows
     * the realm that held its land, or says that nobody named did.
     */
    public fun stepRealmYear(steps: Int) {
        _state.update { state ->
            val on = state as? TimeTravelState.On ?: return@update state
            val followed = on.selected?.let { FollowedRealm(it.name, it.focus.center) } ?: on.followed
            val index = on.yearIndex + steps
            if (followed != null && index in MAP_YEARS.indices) {
                TimeTravelState.On(index, PastMap.Loading, landmarks = on.landmarks, followed = followed)
            } else {
                on
            }
        }
    }

    /** Retries loading the realm's story. */
    public fun retryStory() {
        storyRetries.update { it + 1 }
    }

    /** Shows the selected realm's next fact. */
    public fun nextFact() {
        _story.update { story -> if (story is StoryState.Ready) storyTeller.nextFact(story) else story }
    }

    private suspend fun load(index: Int) {
        // Landmarks are bundled, so they update right away. The map waits for the slider to stop.
        val standing = landmarks.standingIn(MAP_YEARS[index])
        _state.update { state ->
            if (state is TimeTravelState.On && state.yearIndex == index) state.copy(landmarks = standing) else state
        }
        delay(SETTLE_MILLIS)
        val loaded = runCatching { history.mapOf(MAP_YEARS[index]) }
            .onFailure { if (it is CancellationException) throw it }
            .fold(onSuccess = { PastMap.Ready(it) }, onFailure = { PastMap.Failed })
        _state.update { state ->
            if (state is TimeTravelState.On && state.yearIndex == index) {
                state.copy(map = loaded).withFollowedRealm()
            } else {
                state
            }
        }
    }
}

/**
 * Selects the followed realm once the map is ready, or the realm that held its land that year. With
 * neither, the realm stays followed so the card can say so.
 */
private fun TimeTravelState.On.withFollowedRealm(): TimeTravelState.On {
    val follow = followed
    val map = readyMap
    if (follow == null || map == null) return this
    val same = map.realmCalled(follow.name)
    val found = same ?: map.realms.territoryAt(follow.place)
    return if (found == null) {
        this
    } else {
        copy(selected = found, followed = null, formerly = follow.name.takeIf { same == null })
    }
}

/** The realm as a [GuidePlace] for the given year. */
private fun Realm.guidePlace(year: Int): GuidePlace {
    val within = partOf?.let { " within $it" }.orEmpty()
    return GuidePlace(name = name, description = "a realm$within", wikidataId = null, year = year)
}
