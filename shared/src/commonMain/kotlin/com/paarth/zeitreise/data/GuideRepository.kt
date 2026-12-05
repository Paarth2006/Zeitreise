package com.paarth.zeitreise.data

import com.paarth.zeitreise.ai.Guide
import com.paarth.zeitreise.ai.GuidePlace
import com.paarth.zeitreise.ai.GuideUnavailableException
import com.paarth.zeitreise.ai.wikipediaFacts
import com.paarth.zeitreise.domain.GuideAnswer
import com.paarth.zeitreise.domain.GuideFact
import com.paarth.zeitreise.domain.GuideNotice
import com.paarth.zeitreise.domain.GuideStory
import com.paarth.zeitreise.domain.SourcedFact
import com.paarth.zeitreise.domain.StorySource
import com.paarth.zeitreise.domain.WikiArticle

/** Finds something true and interesting to say about a place. */
public interface GuideRepository {
    /**
     * The story for [place], grounded on its Wikipedia article.
     *
     * @return the story, or `null` if the place has no Wikipedia article.
     * @throws Exception when Wikipedia cannot be reached.
     */
    public suspend fun storyFor(place: GuidePlace): GuideAnswer?

    /**
     * A story for [place] that's ready at once, from Wikipedia and the bundled facts, to show while
     * the AI guide is still writing. `null` if there's nothing to wait for or no article.
     *
     * @throws Exception when Wikipedia cannot be reached.
     */
    public suspend fun quickStoryFor(place: GuidePlace): GuideAnswer? = null
}

/**
 * Reads the place's Wikipedia article, then asks the AI guide if there is one. Otherwise it uses
 * the bundled facts followed by facts from the article.
 *
 * If the AI fails (for example because of the rate limit), it falls back to the next source and
 * the answer says why.
 *
 * @param aiGuide the AI guide for the key in use, or `null` if there is no key. It's asked on each
 *   request, so a key typed into the app takes effect at once.
 */
internal class FallbackGuideRepository(
    private val wikipedia: WikipediaRepository,
    private val aiGuide: () -> Guide?,
    private val demoGuide: Guide,
) : GuideRepository {

    override suspend fun storyFor(place: GuidePlace): GuideAnswer? {
        val article = wikipedia.article(place.wikidataId, fallbackTitle = place.name) ?: return null
        val notable = wikipedia.notableFacts(article)
        val (aiStory, notice) = askAi(place, article, notable)
        return aiStory?.let {
            GuideAnswer(facts = it.facts.sourcedAs(StorySource.Ai), knownFor = it.knownFor, article = article)
        } ?: offlineAnswer(place, article, notable, notice)
    }

    override suspend fun quickStoryFor(place: GuidePlace): GuideAnswer? {
        // Without an AI guide the full story is just as quick.
        if (aiGuide() == null) return null
        return wikipedia.article(place.wikidataId, fallbackTitle = place.name)?.let { article ->
            offlineAnswer(place, article, wikipedia.notableFacts(article), notice = null)
        }
    }

    /** The bundled facts first, then the article's, so later visits still show something new. */
    private suspend fun offlineAnswer(
        place: GuidePlace,
        article: WikiArticle,
        notable: List<String>,
        notice: GuideNotice?,
    ): GuideAnswer {
        val curated = demoGuide.tell(place, article, notable)
        return GuideAnswer(
            facts = curated?.facts.orEmpty().sourcedAs(StorySource.Curated) +
                wikipediaFacts(article, notable).sourcedAs(StorySource.Wikipedia),
            knownFor = curated?.knownFor.orEmpty(),
            article = article,
            notice = notice,
        )
    }

    /** The AI's story, or the reason there is none. No notice if there is no AI guide at all. */
    private suspend fun askAi(
        place: GuidePlace,
        article: WikiArticle,
        notable: List<String>,
    ): Pair<GuideStory?, GuideNotice?> {
        val guide = aiGuide() ?: return null to null
        return try {
            guide.tell(place, article, notable) to null
        } catch (unavailable: GuideUnavailableException) {
            null to unavailable.notice
        }
    }
}

private fun List<GuideFact>.sourcedAs(source: StorySource): List<SourcedFact> = map { SourcedFact(it, source) }
