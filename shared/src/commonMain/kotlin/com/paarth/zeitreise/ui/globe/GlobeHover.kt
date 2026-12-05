package com.paarth.zeitreise.ui.globe

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.paarth.zeitreise.domain.Country
import com.paarth.zeitreise.domain.territoryAt
import com.paarth.zeitreise.globe.GlobeProjection

/** Tint over the country under the pointer, and the width of its outline. */
private val HOVER_TINT = Color.White.copy(alpha = 0.22f)
private const val HOVER_BORDER_WIDTH = 2f

/** The name tag beside the pointer: its offset from the pointer, padding, corner and colours. */
private val TAG_OFFSET = Offset(16f, -36f)
private const val TAG_PADDING_HORIZONTAL = 14f
private const val TAG_PADDING_VERTICAL = 7f
private val TAG_BACKGROUND = Color(0xFF0B1426).copy(alpha = 0.82f)
private val TAG_TEXT = Color(0xFFF2F5FA)

/**
 * The country under a mouse pointer on a desktop or tablet, so the globe answers before a click:
 * it lights up and shows its name beside the pointer. Touch screens have no hover, so they never
 * see it.
 */
@Stable
internal class GlobeHover(private val measurer: TextMeasurer, private val style: TextStyle) {
    /** Where the pointer is, or `null` while it's off the globe or pressing. */
    private var position: Offset? by mutableStateOf(null)

    /** The country under the pointer, or `null` for the ocean or space. */
    var country: Country? by mutableStateOf(null)
        private set

    /** Moves the hover to [newPosition] over [newCountry], or clears it when both are `null`. */
    fun update(newPosition: Offset?, newCountry: Country?) {
        position = newPosition
        country = newCountry
    }

    /** Lights up the hovered country, unless it's already [selected], and draws its name tag. */
    fun draw(scope: DrawScope, geometry: GlobeGeometryCache, projection: GlobeProjection, selected: Country?) {
        val hovered = country?.takeIf { it !== selected } ?: return
        val pointer = position ?: return
        geometry.countries.firstOrNull { it.territory === hovered }?.update(projection)?.forEach { path ->
            scope.drawPath(path = path, color = HOVER_TINT)
            scope.drawPath(path = path, color = TAG_TEXT, style = Stroke(width = HOVER_BORDER_WIDTH))
        }
        scope.drawTag(hovered.name, pointer)
    }

    private fun DrawScope.drawTag(name: String, pointer: Offset) {
        val text = measurer.measure(name, style)
        val tag = Size(
            width = text.size.width + TAG_PADDING_HORIZONTAL * 2,
            height = text.size.height + TAG_PADDING_VERTICAL * 2,
        )
        // Kept on screen, so names near the right edge or top don't run off.
        val corner = Offset(
            x = (pointer.x + TAG_OFFSET.x).coerceAtMost(size.width - tag.width),
            y = (pointer.y + TAG_OFFSET.y).coerceAtLeast(0f),
        )
        drawRoundRect(TAG_BACKGROUND, topLeft = corner, size = tag, cornerRadius = CornerRadius(tag.height / 2))
        drawText(text, topLeft = corner + Offset(TAG_PADDING_HORIZONTAL, TAG_PADDING_VERTICAL))
    }
}

/**
 * Remembers the hover state, and returns it with the handler for pointer moves. The handler finds
 * the country under the pointer in [countries], and only while [enabled].
 */
@Composable
internal fun rememberGlobeHover(
    state: GlobeInteractionState,
    countries: List<Country>,
    enabled: Boolean,
): Pair<GlobeHover, (Offset?) -> Unit> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(color = TAG_TEXT, fontWeight = FontWeight.SemiBold)
    val hover = remember(style) { GlobeHover(measurer, style) }
    val currentCountries by rememberUpdatedState(countries)
    val active by rememberUpdatedState(enabled)
    LaunchedEffect(enabled) { if (!enabled) hover.update(null, null) }
    val onHovered: (Offset?) -> Unit = remember(hover) {
        { position ->
            val point = position?.takeIf {
                active
            }?.let { state.projection().unproject(it.x.toDouble(), it.y.toDouble()) }
            hover.update(position?.takeIf { point != null }, point?.let { currentCountries.territoryAt(it) })
        }
    }
    return hover to onHovered
}
