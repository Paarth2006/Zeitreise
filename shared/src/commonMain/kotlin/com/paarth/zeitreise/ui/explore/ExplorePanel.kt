package com.paarth.zeitreise.ui.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.paarth.zeitreise.domain.GuideNotice
import com.paarth.zeitreise.domain.Landmark
import com.paarth.zeitreise.domain.PlacesToVisit
import com.paarth.zeitreise.domain.StorySource
import com.paarth.zeitreise.domain.isWorthShowing
import com.paarth.zeitreise.ui.PreviewSamples
import com.paarth.zeitreise.ui.SECONDARY_TEXT_ALPHA
import com.paarth.zeitreise.ui.ZeitreiseTheme
import com.paarth.zeitreise.ui.glass.CapsuleShape
import com.paarth.zeitreise.ui.glass.GlassButton
import com.paarth.zeitreise.ui.globe.PIN_COLOR
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.explore_button
import zeitreise.shared.generated.resources.explore_failed
import zeitreise.shared.generated.resources.explore_found
import zeitreise.shared.generated.resources.explore_loading
import zeitreise.shared.generated.resources.explore_loading_slow
import zeitreise.shared.generated.resources.explore_none
import zeitreise.shared.generated.resources.explore_source_ai
import zeitreise.shared.generated.resources.explore_source_curated
import zeitreise.shared.generated.resources.explore_source_wikipedia
import zeitreise.shared.generated.resources.story_ai_unavailable
import zeitreise.shared.generated.resources.story_daily_limit
import zeitreise.shared.generated.resources.story_rate_limited
import zeitreise.shared.generated.resources.story_retry

/** How long the search runs before the panel explains that a first search can take a while. */
private const val SLOW_SEARCH_MILLIS = 4_000L

/** Spacing between lines and between an icon and its label. */
private val PANEL_SPACING = 8.dp

/** Height, padding and tint of the place-name chips. */
private val CHIP_HEIGHT = 36.dp
private val CHIP_PADDING = 14.dp
private const val CHIP_TINT_ALPHA = 0.12f

/** Size of the pin icon and the loading indicator. */
private val GLYPH_SIZE = 18.dp
private val LOADING_INDICATOR_STROKE = 2.dp

/**
 * The Explore part of the country sheet: the Explore button, the loading state, and how many places
 * were pinned.
 *
 * @param state the Explore state for this country or state.
 * @param onExplore called when the user taps Explore or Try again.
 * @param modifier applied to the root element.
 * @param onOpenPlace called with a place when its name is tapped, to open its card.
 */
@Composable
internal fun ExplorePanel(
    state: ExploreState,
    onExplore: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPlace: (Landmark) -> Unit = {},
) {
    AnimatedContent(
        targetState = state,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        contentKey = { it::class },
        modifier = modifier.fillMaxWidth(),
    ) { current ->
        when (current) {
            ExploreState.Idle -> ExploreButton(onClick = onExplore)
            is ExploreState.Loading -> LoadingLine()
            is ExploreState.Ready -> FoundPlaces(current.places, onOpenPlace)
            is ExploreState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(PANEL_SPACING)) {
                SecondaryText(stringResource(Res.string.explore_failed))
                GlassButton(onClick = onExplore) {
                    Text(stringResource(Res.string.story_retry), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun ExploreButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassButton(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        GlyphRow {
            Text(stringResource(Res.string.explore_button), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun FoundPlaces(places: PlacesToVisit, onOpenPlace: (Landmark) -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(PANEL_SPACING / 2),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        if (places.landmarks.isEmpty()) {
            SecondaryText(stringResource(Res.string.explore_none))
        } else {
            val count = places.landmarks.size
            GlyphRow {
                Text(
                    text = pluralStringResource(Res.plurals.explore_found, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            PlaceChips(places.landmarks, onOpenPlace)
            val credit = when (places.source) {
                StorySource.Ai -> Res.string.explore_source_ai
                StorySource.Curated -> Res.string.explore_source_curated
                StorySource.Wikipedia -> Res.string.explore_source_wikipedia
            }
            SecondaryText(stringResource(credit))
        }
        places.notice?.takeIf { it.isWorthShowing(hasContent = places.landmarks.isNotEmpty()) }?.let { notice ->
            SecondaryText(
                stringResource(
                    when (notice) {
                        GuideNotice.RateLimited -> Res.string.story_rate_limited
                        GuideNotice.DailyLimitReached -> Res.string.story_daily_limit
                        GuideNotice.Unavailable -> Res.string.story_ai_unavailable
                    },
                ),
            )
        }
    }
}

/** The places found, as a row of names that scrolls sideways. Tapping one opens its card. */
@Composable
private fun PlaceChips(landmarks: List<Landmark>, onOpen: (Landmark) -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        horizontalArrangement = Arrangement.spacedBy(PANEL_SPACING),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = PANEL_SPACING / 2),
    ) {
        landmarks.forEach { landmark ->
            Text(
                text = landmark.name,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                modifier = Modifier
                    .clip(CapsuleShape)
                    .background(accent.copy(alpha = CHIP_TINT_ALPHA))
                    .clickable(role = Role.Button) { onOpen(landmark) }
                    .heightIn(min = CHIP_HEIGHT)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .padding(horizontal = CHIP_PADDING),
            )
        }
    }
}

@Composable
private fun LoadingLine(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PANEL_SPACING),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        // A search Wikipedia hasn't seen before can take a while, so a longer wait gets a word of explanation.
        var slow by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(SLOW_SEARCH_MILLIS)
            slow = true
        }
        CircularProgressIndicator(strokeWidth = LOADING_INDICATOR_STROKE, modifier = Modifier.size(GLYPH_SIZE))
        SecondaryText(stringResource(if (slow) Res.string.explore_loading_slow else Res.string.explore_loading))
    }
}

/** A pin icon followed by [content]. */
@Composable
private fun GlyphRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(PANEL_SPACING),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        PinGlyph()
        content()
    }
}

/** A small map pin icon. */
@Composable
private fun PinGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(GLYPH_SIZE)) {
        val radius = size.width * 0.32f
        val head = Offset(size.width / 2, radius + 1f)
        val point = Path().apply {
            moveTo(head.x - radius * 0.7f, head.y + radius * 0.5f)
            lineTo(size.width / 2, size.height)
            lineTo(head.x + radius * 0.7f, head.y + radius * 0.5f)
            close()
        }
        drawPath(point, PIN_COLOR)
        drawCircle(PIN_COLOR, radius = radius, center = head)
        drawCircle(Color.White, radius = radius * 0.4f, center = head)
    }
}

@Composable
private fun SecondaryText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA),
        modifier = modifier,
    )
}

@Preview
@Composable
private fun ExplorePanelPreview() {
    ZeitreiseTheme {
        Column(verticalArrangement = Arrangement.spacedBy(PANEL_SPACING)) {
            ExplorePanel(state = ExploreState.Idle, onExplore = {})
            ExplorePanel(state = ExploreState.Loading(PreviewSamples.india), onExplore = {})
            ExplorePanel(
                state = ExploreState.Ready(
                    PreviewSamples.india,
                    PlacesToVisit(landmarks = emptyList(), source = StorySource.Curated),
                ),
                onExplore = {},
            )
        }
    }
}
