package com.paarth.zeitreise.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private const val URL = "https://en.wikipedia.org/"

class PatientHttpClientTest {

    private var requests = 0

    /** A client whose server is too busy for the first request and asks to wait [retryAfter]. */
    private fun TestScope.busyOnce(retryAfter: String?) = HttpClient(MockEngine) {
        engine {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler {
                requests++
                val headers = retryAfter?.let { headersOf(HttpHeaders.RetryAfter, it) } ?: headersOf()
                if (requests == 1) respond("", HttpStatusCode.TooManyRequests, headers) else respond("Hello")
            }
        }
        bePatient()
    }

    @Test
    fun asksABusyServerAgain() = runTest {
        assertEquals(HttpStatusCode.OK, busyOnce(retryAfter = null).get(URL).status)
        assertEquals(2, requests)
    }

    @Test
    fun waitsAsLongAsTheServerAsks() = runTest {
        assertEquals(HttpStatusCode.OK, busyOnce(retryAfter = "4").get(URL).status)
        assertEquals(2, requests)
    }

    @Test
    fun doesNotKeepTheUserWaitingForALongBreak() = runTest {
        assertEquals(HttpStatusCode.TooManyRequests, busyOnce(retryAfter = "120").get(URL).status)
        assertEquals(1, requests)
    }

    @Test
    fun neverRepeatsAWrite() = runTest {
        assertEquals(HttpStatusCode.TooManyRequests, busyOnce(retryAfter = null).post(URL).status)
        assertEquals(1, requests)
    }

    @Test
    fun givesUpOnAServerThatNeverAnswers() = runTest {
        val silent = HttpClient(MockEngine) {
            engine {
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler {
                    delay(Long.MAX_VALUE)
                    respond("")
                }
            }
            bePatient()
        }

        assertFailsWith<IOException> { silent.get(URL) }
    }
}
