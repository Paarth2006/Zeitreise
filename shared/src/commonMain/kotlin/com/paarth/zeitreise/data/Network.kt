package com.paarth.zeitreise.data

import kotlinx.io.IOException

/** Runs [request] and reports a server that can't be reached as an [IOException] on every platform. */
@Suppress("TooGenericExceptionCaught")
internal suspend fun <T> reaching(request: suspend () -> T): T = try {
    request()
} catch (unreachable: Error) {
    throw IOException("Could not reach the server", unreachable)
}
