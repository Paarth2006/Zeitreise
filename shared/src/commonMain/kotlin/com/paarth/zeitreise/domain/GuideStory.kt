package com.paarth.zeitreise.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One fact about a place.
 *
 * @property headline a short title like "Wider than the Moon", or `null` for a plain Wikipedia
 *  fact.
 * @property text the fact itself, a sentence or two.
 */
@Serializable
internal data class GuideFact(val headline: String? = null, @SerialName("fact") val text: String)

/**
 * What a guide says about a place.
 *
 * @property facts the facts, best first.
 * @property knownFor a few things the place is famous for, each a short phrase.
 */
@Serializable
internal data class GuideStory(val facts: List<GuideFact>, val knownFor: List<String> = emptyList())

/** Where a fact came from, shown under it in the sheet. */
internal enum class StorySource {
    /** Written by the AI guide from the Wikipedia article. */
    Ai,

    /** Bundled with the app, used when there is no AI. */
    Curated,

    /** Taken directly from the Wikipedia article. */
    Wikipedia,
}

/** Why the AI guide couldn't answer. */
internal enum class GuideNotice {
    /** The free quota is used up for now. */
    RateLimited,

    /** Today's free quota is used up. */
    DailyLimitReached,

    /** The AI couldn't be reached or its answer couldn't be read. */
    Unavailable,
}

/**
 * Whether to tell the user about this notice. A busy or unreachable AI guide is only worth
 * mentioning when nothing else could be shown, since the story or places from the guidebook and
 * Wikipedia already say where they came from.
 *
 * @param hasContent whether a story or places are shown anyway.
 */
internal fun GuideNotice.isWorthShowing(hasContent: Boolean): Boolean =
    !hasContent || this == GuideNotice.DailyLimitReached

/**
 * A fact and where it came from.
 *
 * @property fact the fact to show.
 * @property source where [fact] came from.
 */
internal data class SourcedFact(val fact: GuideFact, val source: StorySource)

/**
 * Everything the guide has to say about a place.
 *
 * @property facts the facts, shown one per visit.
 * @property knownFor a few things the place is famous for.
 * @property article the Wikipedia article the facts are based on.
 * @property notice why the AI guide didn't answer, if it failed.
 */
internal data class GuideAnswer(
    val facts: List<SourcedFact>,
    val knownFor: List<String>,
    val article: WikiArticle,
    val notice: GuideNotice? = null,
) {
    init {
        require(facts.isNotEmpty()) { "An answer about ${article.title} needs at least one fact" }
    }
}
