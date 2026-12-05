package com.paarth.zeitreise.ui.globe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.paarth.zeitreise.domain.Country
import com.paarth.zeitreise.domain.Subdivision
import com.paarth.zeitreise.ui.PreviewSamples
import com.paarth.zeitreise.ui.ZeitreiseTheme
import com.paarth.zeitreise.ui.glass.GlassSheet
import com.paarth.zeitreise.ui.glass.SHEET_BODY_END_PADDING
import com.paarth.zeitreise.ui.glass.SheetHeader
import com.paarth.zeitreise.ui.passport.Stamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.close_country
import zeitreise.shared.generated.resources.country_capitals
import zeitreise.shared.generated.resources.passport_new_stamp

/** How large the new stamp starts before it presses down onto the sheet. */
private const val STAMP_START_SCALE = 1.8f

/** When the stamp hits the sheet, for the haptic tap. */
private const val STAMP_LAND_MILLIS = 160L

/** Space around the new stamp. */
private val STAMP_SPACING = 12.dp

/**
 * The glass sheet for the selected country (or state), with [content] below the header.
 *
 * @param country the selected country, or `null` to hide the sheet.
 * @param subdivision the selected state inside [country], if any.
 * @param newStamp whether [country] was just stamped in the passport for the first time.
 * @param onClose called when the close button is tapped.
 * @param modifier applied to the root element.
 */
@Composable
internal fun CountrySheet(
    country: Country?,
    subdivision: Subdivision?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    newStamp: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Keep showing the last country while the sheet slides away.
    var lastNamed by remember { mutableStateOf<Country?>(null) }
    LaunchedEffect(country) { if (country != null) lastNamed = country }
    val shown = country ?: lastNamed

    GlassSheet(visible = country != null, modifier = modifier) {
        SheetHeader(
            title = subdivision?.name ?: shown?.name.orEmpty(),
            subtitle = subdivision?.subtitleIn(shown) ?: shown?.let { countrySubtitle(it) }.orEmpty(),
            closeLabel = stringResource(Res.string.close_country),
            onClose = onClose,
            leading = shown?.let { country -> { CountryFlag(country) } },
        )
        AnimatedVisibility(visible = newStamp && subdivision == null) {
            shown?.let { NewStamp(it) }
        }
        content()
    }
}

/**
 * The passport stamp for a country opened for the first time. It thumps down from above with a
 * small bounce and a tap of haptic feedback, like a real stamp.
 */
@Composable
private fun NewStamp(country: Country, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val press = remember { Animatable(STAMP_START_SCALE) }
    LaunchedEffect(country) {
        press.snapTo(STAMP_START_SCALE)
        launch {
            press.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            )
        }
        delay(STAMP_LAND_MILLIS)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(STAMP_SPACING),
        modifier = modifier.padding(vertical = STAMP_SPACING / 2),
    ) {
        Stamp(
            country = country,
            modifier = Modifier.graphicsLayer {
                scaleX = press.value
                scaleY = press.value
                alpha = ((STAMP_START_SCALE - press.value) / (STAMP_START_SCALE - 1f)).coerceIn(0f, 1f)
            },
        )
        Text(
            text = stringResource(Res.string.passport_new_stamp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Subtitle like "South America · Capital Lima", or just the continent if there is no capital. */
@Composable
private fun countrySubtitle(country: Country): String {
    val capitals = country.facts.capitals
    if (capitals.isEmpty()) return country.continent
    val capitalText = pluralStringResource(Res.plurals.country_capitals, capitals.size, capitals.joinToString())
    return "${country.continent} · $capitalText"
}

/** Subtitle like "State · India", or just the country name if the kind is unknown. */
private fun Subdivision.subtitleIn(country: Country?): String {
    val countryName = country?.name.orEmpty()
    return if (kind.isBlank()) countryName else "$kind · $countryName"
}

@Preview
@Composable
private fun CountrySheetPreview() {
    ZeitreiseTheme {
        CountrySheet(country = PreviewSamples.india, subdivision = null, onClose = {}) {
            StoryPanel(
                story = StoryState.Loading,
                onRetry = {},
                onNextFact = {},
                modifier = Modifier.padding(end = SHEET_BODY_END_PADDING),
            )
        }
    }
}

@Preview
@Composable
private fun StateSheetPreview() {
    ZeitreiseTheme {
        CountrySheet(country = PreviewSamples.india, subdivision = PreviewSamples.kerala, onClose = {}) {
            StoryPanel(
                story = StoryState.NoArticle,
                onRetry = {},
                onNextFact = {},
                modifier = Modifier.padding(end = SHEET_BODY_END_PADDING),
            )
        }
    }
}
