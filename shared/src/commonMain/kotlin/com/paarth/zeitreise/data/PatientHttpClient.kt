package com.paarth.zeitreise.data

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode

/** How long to wait for a connection, and for the next piece of an answer. */
private const val CONNECT_TIMEOUT_MILLIS = 10_000L
private const val SOCKET_TIMEOUT_MILLIS = 20_000L

/** How long a whole answer may take. A historical map is up to 3.5 MB, so slow connections need a while. */
private const val REQUEST_TIMEOUT_MILLIS = 60_000L

/** How often a busy server is asked again. */
private const val MAX_RETRIES = 2

/** The longest wait a server may ask for before the user is told instead, in seconds. */
private const val MAX_RETRY_AFTER_SECONDS = 5L

/** Statuses of a server that is too busy right now but may answer in a moment. */
private val BUSY = setOf(HttpStatusCode.TooManyRequests, HttpStatusCode.ServiceUnavailable)

/**
 * Makes every request end, one way or the other: it times out instead of hanging, and a busy server
 * is asked again after the wait it names. Only reads are repeated, since a repeated write could count
 * twice.
 */
internal fun HttpClientConfig<*>.bePatient() {
    install(HttpRequestRetry) {
        retryIf(MAX_RETRIES) { request, response ->
            request.method == HttpMethod.Get && response.status in BUSY && response.asksForAShortWait()
        }
        // A device without a connection should be told at once.
        retryOnExceptionIf { _, _ -> false }
        exponentialDelay(respectRetryAfterHeader = true)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        socketTimeoutMillis = SOCKET_TIMEOUT_MILLIS
        requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
    }
}

/** Whether the server names no wait, or one short enough to sit through. */
private fun HttpResponse.asksForAShortWait(): Boolean {
    val wait = headers[HttpHeaders.RetryAfter] ?: return true
    // The header can also hold a date, which is never worth waiting for here.
    return wait.toLongOrNull()?.let { it <= MAX_RETRY_AFTER_SECONDS } ?: false
}
