package com.paarth.zeitreise.ui.globe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.paarth.zeitreise.domain.Country
import com.paarth.zeitreise.ui.PreviewSamples
import com.paarth.zeitreise.ui.SECONDARY_TEXT_ALPHA
import com.paarth.zeitreise.ui.ZeitreiseTheme
import com.paarth.zeitreise.ui.glass.GlassButton
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.country_of_the_day
import zeitreise.shared.generated.resources.country_of_the_day_label

/** Flag size and the gap between the chip's parts. */
private val CHIP_FLAG = DpSize(30.dp, 20.dp)
private val CHIP_GAP = 10.dp

/** Size and stroke of the chevron that says the chip opens something. */
private val CHEVRON_SIZE = DpSize(7.dp, 12.dp)
private val CHEVRON_STROKE = 2.dp

/**
 * A glass button showing today's country: its flag, a small "Country of the day" label above the
 * name, and a chevron. Tapping it opens the country.
 *
 * @param country the country of the day.
 * @param onOpen called with [country] when the chip is tapped.
 * @param modifier applied to the root element.
 */
@Composable
internal fun CountryOfTheDayChip(country: Country, onOpen: (Country) -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.country_of_the_day_label, country.name)
    GlassButton(
        onClick = { onOpen(country) },
        // Read by screen readers as one button instead of a flag and a name.
        modifier = modifier.clearAndSetSemantics { contentDescription = label },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
            CountryFlag(country, size = CHIP_FLAG)
            Column {
                Text(
                    text = stringResource(Res.string.country_of_the_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA),
                    maxLines = 1,
                )
                Text(
                    text = country.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Chevron(tint = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA))
        }
    }
}

/** A right-pointing chevron, as on rows that open something. */
@Composable
private fun Chevron(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(CHEVRON_SIZE)) {
        val stroke = CHEVRON_STROKE.toPx()
        val inset = stroke / 2
        val tip = Offset(size.width - inset, size.height / 2)
        drawLine(tint, Offset(inset, inset), tip, stroke, StrokeCap.Round)
        drawLine(tint, Offset(inset, size.height - inset), tip, stroke, StrokeCap.Round)
    }
}

@Preview
@Composable
private fun CountryOfTheDayChipPreview() {
    ZeitreiseTheme {
        CountryOfTheDayChip(country = PreviewSamples.india, onOpen = {})
    }
}
