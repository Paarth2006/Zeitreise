package com.paarth.zeitreise.ui.globe

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import com.paarth.zeitreise.domain.HistoricalMap
import com.paarth.zeitreise.domain.Realm
import com.paarth.zeitreise.globe.GlobeProjection

/** Border widths for realms, in pixels. */
private const val REALM_BORDER_WIDTH = 0.9f
private const val SELECTED_REALM_BORDER_WIDTH = 1.8f

/** How many realms get a name on the map: the largest ones, enough to read the world at a glance. */
private const val MAX_REALM_LABELS = 150

/**
 * The projected geometry of one historical map, like [GlobeGeometryCache] for today's map, with
 * the names of its largest realms.
 */
internal class PastGeometry(map: HistoricalMap, measurer: TextMeasurer, labelStyle: TextStyle) {
    /** Realms in draw order, largest first, so small ones are drawn on top. */
    val realms: List<TerritoryGeometry> = map.realms.map(::TerritoryGeometry)

    /** Unclaimed land, drawn below the realms. */
    val unclaimed: List<OutlineGeometry> = map.unclaimedLand.map(::OutlineGeometry)

    /** Names of the largest realms, so the map reads as the world of that year. */
    val labels: TerritoryLabels = TerritoryLabels(
        labels = map.realms
            .sortedByDescending { realm -> realm.outlines.sumOf { it.exterior.area } }
            .take(MAX_REALM_LABELS)
            .map { MapLabel(it, it.focus.center) },
        measurer = measurer,
        style = labelStyle,
    )
}

/**
 * Draws a historical map, with [selected] in gold. Realm names are left out during a quiz, where
 * they would give the answer away.
 */
internal fun DrawScope.drawPast(
    geometry: PastGeometry,
    projection: GlobeProjection,
    selected: Realm?,
    quiz: QuizGlobe?,
    palette: GlobePalette,
) {
    geometry.unclaimed.forEach { outline ->
        if (outline.update(projection)) drawPath(path = outline.path, color = palette.unclaimedLand)
    }
    geometry.realms.forEach { realm ->
        val isSelected = realm.territory === selected
        // A quiz about the past colours the answer and a wrong guess like it does countries.
        val fill = when {
            realm.territory === quiz?.answer -> palette.quizRight
            realm.territory === quiz?.wrongGuess -> palette.quizWrong
            isSelected -> palette.landSelected
            else -> palette.pastLand[realm.shade.mod(palette.pastLand.size)]
        }
        val border = if (isSelected) palette.borderSelected else palette.border
        val width = if (isSelected) SELECTED_REALM_BORDER_WIDTH else REALM_BORDER_WIDTH
        realm.update(projection).forEach { path ->
            drawPath(path = path, color = fill)
            drawPath(path = path, color = border, style = Stroke(width = width))
        }
    }
    if (quiz == null) geometry.labels.draw(this, projection, alpha = 1f, selected = selected)
}
