package com.paarth.zeitreise.domain

import com.paarth.zeitreise.globe.GeoCap
import com.paarth.zeitreise.globe.GeoPoint

/**
 * A state, province or similar region of a country, shown when the country is selected.
 *
 * @property name the English name.
 * @property kind what the country calls it, like "State", "Province" or "Union Territory".
 * @property isoCode the ISO 3166-2 code, like "IN-KL", or `null` if it has none.
 * @property wikidataId its Wikidata item, used to find the right Wikipedia article, or `null`.
 * @property labelPoint where its name is drawn.
 * @property outlines its landmasses, largest first.
 */
internal class Subdivision internal constructor(
    override val name: String,
    val kind: String,
    val isoCode: String?,
    val wikidataId: String?,
    val labelPoint: GeoPoint,
    override val outlines: List<CountryOutline>,
) : Territory {
    init {
        require(outlines.isNotEmpty()) { "Subdivision $name has no outlines" }
    }

    /** The region the camera frames when the state is selected. */
    val focus: GeoCap by lazy { outlines.mainlandFocus() }

    override fun toString(): String = "Subdivision($name)"
}
