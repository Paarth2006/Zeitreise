package com.paarth.zeitreise.ui.globe

import com.paarth.zeitreise.ai.GuidePlace
import com.paarth.zeitreise.data.FactCursor
import com.paarth.zeitreise.data.GuideRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Loads the story for a selected place and moves through its facts. Each visit and each tap on
 * "Next fact" shows the next fact, so the same place shows something new next time.
 */
/** How long to wait for the full story before showing a quick one. */
private const val QUICK_STORY_GRACE_MILLIS = 700L

internal class StoryTeller(private val guide: GuideRepository, private val factCursor: FactCursor) {

    /** The story state for [place], or [StoryState.Idle] if it's `null`. */
    suspend fun storyFor(place: GuidePlace?): StoryState {
        if (place == null) return StoryState.Idle
        val answer = runCatching { guide.storyFor(place) }
            .onFailure { if (it is CancellationException) throw it }
        return answer.fold(
            onSuccess = { found ->
                found?.let { StoryState.Ready(it, factCursor.next(it.article.title, it.facts.size)) }
                    ?: StoryState.NoArticle
            },
            onFailure = { StoryState.Failed },
        )
    }

    /**
     * The story states for [place] as they become known: loading, then the story. If the full story
     * takes longer than a moment, a quick one from Wikipedia and the bundled facts shows meanwhile,
     * and the full story replaces it when it arrives. If the full story then fails, the quick one stays.
     */
    fun storiesFor(place: GuidePlace?): Flow<StoryState> = channelFlow {
        if (place == null) {
            send(StoryState.Idle)
            return@channelFlow
        }
        send(StoryState.Loading)
        val full = async { storyFor(place) }
        // A cached story arrives at once; showing a quick one first would only flicker.
        withTimeoutOrNull(QUICK_STORY_GRACE_MILLIS) { full.await() }?.let {
            send(it)
            return@channelFlow
        }
        val quick = quickStoryFor(place)
        if (quick != null && !full.isCompleted) send(quick)
        val story = full.await()
        send(if (story is StoryState.Ready || quick == null) story else quick.copy(stillAsking = false))
    }

    /** The quick story for [place] while the full one loads, or `null` if there is none. */
    private suspend fun quickStoryFor(place: GuidePlace): StoryState.Ready? = runCatching { guide.quickStoryFor(place) }
        .onFailure { if (it is CancellationException) throw it }
        .getOrNull()
        ?.let { StoryState.Ready(it, factIndex = 0, stillAsking = true) }

    /** The same story showing its next fact, wrapping around after the last. */
    fun nextFact(state: StoryState.Ready): StoryState.Ready =
        state.copy(factIndex = factCursor.next(state.answer.article.title, state.answer.facts.size))
}
