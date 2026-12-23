package com.paarth.zeitreise.data

import com.paarth.zeitreise.globe.GeoPoint
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")

private fun wikidataAnswer(id: String, title: String?) = """
    { "entities": { "$id": { "sitelinks": { ${title?.let { "\"enwiki\": { \"title\": \"$it\" }" } ?: ""} } } } }
""".trimIndent()

private fun summaryAnswer(title: String, type: String = "standard") = """
    {
      "type": "$type",
      "title": "$title",
      "description": "Country in South Asia",
      "extract": "$title is a country in South Asia.",
      "thumbnail": { "source": "https://upload.wikimedia.org/$title.png" },
      "coordinates": { "lat": 22.8, "lon": 79.0 },
      "content_urls": { "desktop": { "page": "https://en.wikipedia.org/wiki/$title" } }
    }
""".trimIndent()

class WikipediaRepositoryTest {

    private val requests = mutableListOf<HttpRequestData>()

    private fun TestScope.repository(
        cache: ResponseCache = SettingsResponseCache(MapSettings()),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): KtorWikipediaRepository {
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return KtorWikipediaRepository(
            client = HttpClient(engine),
            cache = cache,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private fun MockRequestHandleScope.answerFor(request: HttpRequestData, title: String?, type: String = "standard") =
        when (request.url.host) {
            "www.wikidata.org" -> respond(wikidataAnswer("Q668", title), headers = JSON_HEADERS)
            else -> respond(summaryAnswer(title ?: "Fallback", type), headers = JSON_HEADERS)
        }

    @Test
    fun findsTheArticleThroughTheWikidataItem() = runTest {
        val article = repository { answerFor(it, title = "India") }.article("Q668", fallbackTitle = "India")

        assertNotNull(article)
        assertEquals("India", article.title)
        assertEquals("Country in South Asia", article.description)
        assertEquals("https://en.wikipedia.org/wiki/India", article.pageUrl)
        assertEquals("https://upload.wikimedia.org/India.png", article.thumbnailUrl)
        assertEquals(GeoPoint(latitude = 22.8, longitude = 79.0), article.location)
        assertEquals("/api/rest_v1/page/summary/India", requests.last().url.encodedPath)
    }

    @Test
    fun identifiesTheAppOnEveryRequest() = runTest {
        repository { answerFor(it, title = "India") }.article("Q668", fallbackTitle = "India")

        requests.forEach { assertNotNull(it.headers["Api-User-Agent"], "missing on ${it.url}") }
    }

    @Test
    fun usesTheFallbackTitleWhenTheItemHasNoEnglishArticle() = runTest {
        repository { answerFor(it, title = null) }.article("Q668", fallbackTitle = "Somewhere")

        assertEquals("/api/rest_v1/page/summary/Somewhere", requests.last().url.encodedPath)
    }

    @Test
    fun skipsWikidataForAPlaceWithoutAnItem() = runTest {
        repository { answerFor(it, title = "Somewhere") }.article(wikidataId = null, fallbackTitle = "Somewhere")

        assertEquals(listOf("en.wikipedia.org"), requests.map { it.url.host })
    }

    @Test
    fun treatsADisambiguationPageAsNoArticle() = runTest {
        assertNull(repository { answerFor(it, title = "Georgia", type = "disambiguation") }.article(null, "Georgia"))
    }

    @Test
    fun treatsAMissingPageAsNoArticle() = runTest {
        assertNull(repository { respond("", HttpStatusCode.NotFound) }.article(null, "Atlantis"))
    }

    @Test
    fun answersTheSecondTimeFromTheCache() = runTest {
        val wikipedia = repository { answerFor(it, title = "India") }
        wikipedia.article("Q668", fallbackTitle = "India")
        val firstRequests = requests.size

        val again = wikipedia.article("Q668", fallbackTitle = "India")

        assertEquals("India", again?.title)
        assertEquals(firstRequests, requests.size)
    }

    @Test
    fun failsLoudlyWhenWikipediaIsDown() = runTest {
        val wikipedia = repository { respond("", HttpStatusCode.ServiceUnavailable) }

        assertFailsWith<IOException> { wikipedia.article(null, "India") }
    }

    @Test
    fun picksNotableSentencesFromTheWholeArticle() = runTest {
        val notable = "India has the largest number of languages of any country in the world, over 400 of them."
        val wikipedia = repository { request ->
            when (request.url.host + request.url.encodedPath) {
                "en.wikipedia.org/w/api.php" -> respond(
                    """{ "query": { "pages": [ { "extract": "History\n$notable\nThe land is wide." } ] } }""",
                    headers = JSON_HEADERS,
                )
                else -> answerFor(request, title = "India")
            }
        }
        val article = wikipedia.article("Q668", fallbackTitle = "India")

        val facts = wikipedia.notableFacts(requireNotNull(article))

        assertEquals(listOf(notable), facts)
        assertEquals("India", requests.last().url.parameters["titles"])
    }

    @Test
    fun goesWithoutNotableSentencesWhenTheFullTextCannotBeRead() = runTest {
        val wikipedia = repository { request ->
            when (request.url.host + request.url.encodedPath) {
                "en.wikipedia.org/w/api.php" -> respond("", HttpStatusCode.ServiceUnavailable)
                else -> answerFor(request, title = "India")
            }
        }
        val article = requireNotNull(wikipedia.article("Q668", fallbackTitle = "India"))

        assertEquals(emptyList(), wikipedia.notableFacts(article))
    }

    @Test
    fun findsSightsNearAPointInTheSearchsOrder() = runTest {
        val answer = """
            { "query": { "pages": [
              { "title": "Hawa Mahal", "index": 2, "coordinates": [{ "lat": 26.92, "lon": 75.83 }] },
              { "title": "No Location", "index": 3 },
              { "title": "Amber Fort", "index": 1, "coordinates": [{ "lat": 26.99, "lon": 75.85 }] }
            ] } }
        """.trimIndent()
        val wikipedia = repository { respond(answer, headers = JSON_HEADERS) }

        val sights = wikipedia.sightsNear(GeoPoint(latitude = 26.6, longitude = 73.8), radiusKm = 300)

        assertEquals(listOf("Amber Fort", "Hawa Mahal"), sights.map { it.title })
        assertEquals(GeoPoint(latitude = 26.99, longitude = 75.85), sights.first().location)
        val search = requireNotNull(requests.single().url.parameters["gsrsearch"])
        assertTrue(search.startsWith("nearcoord:300km,26.6,73.8 "), search)
    }

    @Test
    fun remembersTheSightsSoTheSearchRunsOnce() = runTest {
        val wikipedia = repository { respond("""{ "query": { "pages": [] } }""", headers = JSON_HEADERS) }
        val center = GeoPoint(latitude = 47.0, longitude = 11.0)

        wikipedia.sightsNear(center, radiusKm = 200)
        wikipedia.sightsNear(center, radiusKm = 200)

        assertEquals(1, requests.size)
    }

    @Test
    fun goesWithoutNotableSentencesWhenTheBrowserCannotReachWikipedia() = runTest {
        val wikipedia = repository { request ->
            when (request.url.host + request.url.encodedPath) {
                // What Ktor's browser engine throws when a fetch fails: an Error, not an IOException.
                "en.wikipedia.org/w/api.php" -> throw FailedFetch()
                else -> answerFor(request, title = "India")
            }
        }
        val article = requireNotNull(wikipedia.article("Q668", fallbackTitle = "India"))

        assertEquals(emptyList(), wikipedia.notableFacts(article))
    }

    @Test
    fun reportsAnAnswerItCannotReadLikeAFailedRequest() = runTest {
        val wikipedia = repository { respond("<html>Not Wikipedia</html>") }

        assertFailsWith<IOException> { wikipedia.article(null, "India") }
        assertFailsWith<IOException> { wikipedia.sightsNear(GeoPoint(latitude = 47.0, longitude = 11.0), 200) }
    }

    @Test
    fun goesWithoutNotableSentencesWhenTheAnswerCannotBeRead() = runTest {
        val article = requireNotNull(repository { answerFor(it, title = "India") }.article(null, "India"))

        assertEquals(emptyList(), repository { respond("<html>Not Wikipedia</html>") }.notableFacts(article))
    }

    @Test
    fun loadsAnArticleAgainWhenTheSavedOneCannotBeRead() = runTest {
        val cache = SettingsResponseCache(MapSettings())
        cache.put("wiki.India", "{broken")
        val wikipedia = repository(cache) { answerFor(it, title = "India") }

        assertEquals("India", wikipedia.article(null, "India")?.title)
        wikipedia.article(null, "India")
        assertEquals(1, requests.size)
    }

    @Test
    fun hasNoLocationForAnArticleOffTheGlobe() = runTest {
        val crater = """
            { "type": "standard", "title": "Tycho", "extract": "Tycho is a crater.",
              "coordinates": { "lat": -43.3, "lon": 348.6 } }
        """.trimIndent()

        val article = repository { respond(crater, headers = JSON_HEADERS) }.article(null, "Tycho")

        assertNotNull(article)
        assertNull(article.location)
    }

    @Test
    fun stopsWhenTheRequestIsCancelled() = runTest {
        val article = requireNotNull(repository { answerFor(it, title = "India") }.article(null, "India"))
        val wikipedia = repository { throw CancellationException("The card was closed") }

        assertFailsWith<CancellationException> { wikipedia.notableFacts(article) }
    }
}

/** What Ktor's browser engine throws when a fetch fails. */
private class FailedFetch : Error("Fail to fetch")
