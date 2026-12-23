package com.paarth.zeitreise.ai

import ai.koog.http.client.KoogHttpClientException
import ai.koog.http.client.ktor.KtorKoogHttpClient
import ai.koog.prompt.Prompt
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.clients.ConnectionTimeoutConfig
import ai.koog.prompt.executor.clients.LLMClient
import ai.koog.prompt.executor.clients.LLMClientException
import ai.koog.prompt.executor.clients.google.GoogleClientSettings
import ai.koog.prompt.executor.clients.google.GoogleLLMClient
import ai.koog.prompt.executor.clients.google.GoogleModels
import ai.koog.prompt.executor.clients.google.GoogleParams
import ai.koog.prompt.executor.clients.google.models.GoogleThinkingConfig
import ai.koog.prompt.executor.clients.google.models.GoogleThinkingLevel
import ai.koog.prompt.llm.LLModel
import com.paarth.zeitreise.data.ResponseCache
import com.paarth.zeitreise.data.read
import com.paarth.zeitreise.domain.GuideNotice
import com.paarth.zeitreise.domain.GuideStory
import com.paarth.zeitreise.domain.WikiArticle
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.serialization.json.Json

/**
 * The Gemini model used. Flash-Lite answers these short, grounded prompts in about two seconds, while
 * the larger Flash models are often overloaded on the free tier and can take minutes.
 */
internal val GUIDE_MODEL: LLModel = GoogleModels.Gemini3_5FlashLite

/** Tried once when [GUIDE_MODEL] is overloaded or too slow. */
internal val BACKUP_MODEL: LLModel = GoogleModels.Gemini3_1FlashLite

/** How long one answer may take before the guide gives up on it; Koog's default is 15 minutes. */
private const val REQUEST_TIMEOUT_MILLIS = 15_000L

/** How long to wait for a connection, kept short so an offline device falls back quickly. */
private const val CONNECT_TIMEOUT_MILLIS = 5_000L

/** Short facts need little reasoning, and less thinking makes the answer arrive much sooner. */
private val GUIDE_THINKING = GoogleThinkingConfig(thinkingLevel = GoogleThinkingLevel.LOW)

/** Low enough to stick to the article, high enough not to sound robotic. */
private const val GUIDE_TEMPERATURE = 0.4

/** HTTP status Gemini returns when the free quota is used up. */
private const val TOO_MANY_REQUESTS = 429

/** HTTP status Gemini returns when a model has too much demand right now. */
private const val OVERLOADED = 503

/** Gemini names the quota it ran out of; daily quotas say so, such as `GenerateRequestsPerDay…`. */
private const val DAILY_QUOTA_MARKER = "PerDay"

private val GUIDE_INSTRUCTIONS = """
    You are Zeitreise's travel guide: warm, curious and precise. You are given a place, the opening
    of its Wikipedia article, and further sentences from the same article. Using ONLY facts stated
    in that text, reply with one JSON object and nothing else:
    {"facts": [{"headline": "...", "fact": "..."}], "knownFor": ["...", "...", "..."]}
    - facts: $MAX_FACTS different facts, most surprising first, each about a different topic
      (geography, history, people, culture, nature) where the text allows.
    - headline: at most six words, naming what makes that fact surprising.
    - fact: one or two sentences.
    - knownFor: up to three short phrases (at most four words each) the place is famous for.
    Never invent numbers, dates or names that the text does not contain.
""".trimIndent()

/** Extra instructions for Time Travel: talk from that year and don't invent anything. */
private fun timeTravelInstructions(year: String) = """
    You are Zeitreise's time-travelling guide. The traveller has just arrived in $year and is
    looking at the place below. You are given its Wikipedia article and further sentences from it.
    Speak as a guide standing in $year: tell of the place as it was then, in the present tense,
    using ONLY facts the text states about $year or earlier. Never mention anything that happened
    after $year. If the text says nothing about $year itself, use what it says about earlier times,
    and say plainly in the first fact that little is recorded about $year.
    Reply with one JSON object and nothing else:
    {"facts": [{"headline": "...", "fact": "..."}], "knownFor": ["...", "...", "..."]}
    - facts: up to $MAX_FACTS different facts, the most vivid first.
    - headline: at most six words.
    - fact: one or two sentences.
    - knownFor: up to three short phrases (at most four words each) the place was known for in $year.
    Never invent numbers, dates or names that the text does not contain.
""".trimIndent()

private val PLACES_INSTRUCTIONS = """
    You are Zeitreise's travel guide. Given a country, or a state or province of one, name the
    $MAX_PLACES places in it most worth visiting: famous landmarks, natural wonders, historic sites and
    remarkable towns, spread across it rather than bunched in one city. Reply with one JSON object and nothing else:
    {"places": [{"name": "...", "wikipediaTitle": "..."}]}
    - name: the place's usual English name.
    - wikipediaTitle: the exact title of the place's own English Wikipedia article.
    Only name real places that have their own English Wikipedia article and lie inside the area.
    Do not give coordinates, links or descriptions.
""".trimIndent()

/** The AI guide. */
internal class GeminiGuide(
    private val client: LLMClient,
    private val cache: ResponseCache,
    private val budget: GeminiCallBudget,
    private val dispatcher: CoroutineDispatcher,
    private val json: Json = Json,
) : Guide {

    override suspend fun tell(place: GuidePlace, article: WikiArticle, notableFacts: List<String>): GuideStory =
        withContext(dispatcher) {
            // Each year gets its own cache entry, since the story is different.
            val key = "story.${place.wikidataId ?: place.name}${place.year?.let { "@$it" }.orEmpty()}"
            cache.read(key, GuideStory.serializer(), json)?.let { return@withContext it }

            val story = parseGuideStory(ask(storyPrompt(place, article, notableFacts)))
                ?: throw GuideUnavailableException(GuideNotice.Unavailable)
            cache.put(key, json.encodeToString(GuideStory.serializer(), story))
            story
        }

    override suspend fun suggestPlaces(area: GuidePlace, article: WikiArticle): List<PlaceSuggestion> =
        withContext(dispatcher) {
            val key = "places.${area.wikidataId ?: area.name}"
            cache.read(key, PlaceSuggestions.serializer(), json)?.let { return@withContext it.places }

            val places = parsePlaceSuggestions(ask(placesPrompt(area, article)))
                ?: throw GuideUnavailableException(GuideNotice.Unavailable)
            cache.put(key, json.encodeToString(PlaceSuggestions.serializer(), PlaceSuggestions(places)))
            places
        }

    /** Sends [prompt] to Gemini and returns the text, if the budget allows a request. */
    private suspend fun ask(prompt: Prompt): String {
        spendBudget()
        return try {
            send(prompt, GUIDE_MODEL)
        } catch (busy: GuideUnavailableException) {
            if (busy.cause?.isBusy() != true) throw busy
            // One more request on the backup model, counted like any other. Never a loop.
            spendBudget()
            send(prompt, BACKUP_MODEL)
        }
    }

    private suspend fun send(prompt: Prompt, model: LLModel): String = try {
        client.execute(prompt, model, emptyList()).textContent()
    } catch (cause: KoogHttpClientException) {
        throw rejection(cause)
    } catch (cause: LLMClientException) {
        throw rejection(cause)
    } catch (cause: IOException) {
        throw GuideUnavailableException(GuideNotice.Unavailable, cause)
    }

    /** Counts one request, or throws if the free tier's limits would be reached. */
    private suspend fun spendBudget() {
        val notice = when (budget.take()) {
            BudgetCheck.Allowed -> return
            BudgetCheck.MinuteUsed -> GuideNotice.RateLimited
            BudgetCheck.DayUsed -> GuideNotice.DailyLimitReached
        }
        throw GuideUnavailableException(notice)
    }

    /** Why Gemini failed. */
    private suspend fun rejection(cause: Throwable): GuideUnavailableException {
        if (!cause.isRateLimit()) return GuideUnavailableException(GuideNotice.Unavailable, cause)
        val daily = cause.isDailyQuota()
        budget.rejected(daily)
        return GuideUnavailableException(
            notice = if (daily) GuideNotice.DailyLimitReached else GuideNotice.RateLimited,
            cause = cause,
        )
    }

    private fun placesPrompt(area: GuidePlace, article: WikiArticle) = prompt(
        id = "zeitreise-places-to-visit",
        params = GoogleParams(temperature = GUIDE_TEMPERATURE, thinkingConfig = GUIDE_THINKING),
    ) {
        system(PLACES_INSTRUCTIONS)
        user(
            """
            Area: ${area.name}, ${area.description}
            Wikipedia article "${article.title}":
            ${article.extract}
            """.trimIndent(),
        )
    }

    /** Builds the prompt for [place], for today or for the year being visited. */
    private fun storyPrompt(place: GuidePlace, article: WikiArticle, notableFacts: List<String>) = prompt(
        id = "zeitreise-place-story",
        params = GoogleParams(temperature = GUIDE_TEMPERATURE, thinkingConfig = GUIDE_THINKING),
    ) {
        system(place.year?.let { timeTravelInstructions(yearInWords(it)) } ?: GUIDE_INSTRUCTIONS)
        val visited = place.year?.let { " (visited in ${yearInWords(it)})" }.orEmpty()
        user(
            """
            Place: ${place.name}, ${place.description}$visited
            Wikipedia article "${article.title}":
            ${article.extract}

            Further sentences from the article:
            ${notableFacts.joinToString(separator = "\n") { "- $it" }}
            """.trimIndent(),
        )
    }

    companion object {
        /** Creates the guide using Koog's Gemini client and the given [httpClient]. */
        fun create(
            apiKey: String,
            httpClient: HttpClient,
            cache: ResponseCache,
            budget: GeminiCallBudget,
            dispatcher: CoroutineDispatcher,
        ): GeminiGuide = GeminiGuide(
            client = GoogleLLMClient(
                apiKey = apiKey,
                settings = GoogleClientSettings(
                    timeoutConfig = ConnectionTimeoutConfig(
                        requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS,
                        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS,
                        socketTimeoutMillis = REQUEST_TIMEOUT_MILLIS,
                    ),
                ),
                httpClientFactory = KtorKoogHttpClient.Factory(baseClient = httpClient, withSse = false),
            ),
            cache = cache,
            budget = budget,
            dispatcher = dispatcher,
        )
    }
}

/** Whether this exception (or its cause) means the free quota is used up. */
private fun Throwable.isRateLimit(): Boolean =
    generateSequence(this) { it.cause }.any { (it as? KoogHttpClientException)?.statusCode == TOO_MANY_REQUESTS }

/** Whether this exception (or its cause) means the model is overloaded or took too long to answer. */
private fun Throwable.isBusy(): Boolean = generateSequence(this) { it.cause }.any {
    it is HttpRequestTimeoutException || (it as? KoogHttpClientException)?.statusCode == OVERLOADED
}

/** Whether the quota that ran out is a daily one, judging by Gemini's error text. */
private fun Throwable.isDailyQuota(): Boolean =
    generateSequence(this) { it.cause }.any { it.message.orEmpty().contains(DAILY_QUOTA_MARKER) }

/** Thrown when the AI guide can't answer. */
internal class GuideUnavailableException(val notice: GuideNotice, cause: Throwable? = null) :
    Exception("The AI guide could not answer", cause)
