package com.paarth.zeitreise.ai

import kotlinx.serialization.Serializable

/** Maximum places suggested for one country. */
internal const val MAX_PLACES = 8

/** The JSON shape of the guide's answer for places to visit. */
@Serializable
internal data class PlaceSuggestions(val places: List<PlaceSuggestion> = emptyList())

/** Reads the suggested places from the model's reply. */
internal fun parsePlaceSuggestions(reply: String): List<PlaceSuggestion>? =
    decodeReply(reply, PlaceSuggestions.serializer())?.places
        ?.map { PlaceSuggestion(name = it.name.trim(), wikipediaTitle = it.wikipediaTitle.trim()) }
        ?.filter { it.name.isNotEmpty() && it.wikipediaTitle.isNotEmpty() }
        ?.distinctBy { it.wikipediaTitle.lowercase() }
        ?.take(MAX_PLACES)
        ?.ifEmpty { null }
