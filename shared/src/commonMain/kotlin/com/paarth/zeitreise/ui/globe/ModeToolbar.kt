package com.paarth.zeitreise.ui.globe

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.paarth.zeitreise.ui.ZeitreiseTheme
import com.paarth.zeitreise.ui.glass.GLASS_TOUCH_TARGET
import com.paarth.zeitreise.ui.onboarding.TourStop
import com.paarth.zeitreise.ui.onboarding.TourTargets
import com.paarth.zeitreise.ui.onboarding.tourTarget
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.ic_about
import zeitreise.shared.generated.resources.ic_passport
import zeitreise.shared.generated.resources.ic_quiz
import zeitreise.shared.generated.resources.ic_time_travel
import zeitreise.shared.generated.resources.toolbar_about
import zeitreise.shared.generated.resources.toolbar_passport
import zeitreise.shared.generated.resources.toolbar_quiz
import zeitreise.shared.generated.resources.toolbar_time_travel

/** Padding inside each item. */
private val ITEM_PADDING = 6.dp

/** The stamp-count badge on the Passport button: its offset from the icon's corner and its padding. */
private val BADGE_OFFSET_X = 10.dp
private val BADGE_OFFSET_Y = (-6).dp
private val BADGE_PADDING_HORIZONTAL = 5.dp
private val BADGE_MIN_SIZE = 16.dp

/** Red like the pins, so the badge reads as a count of places visited. */
private val BADGE_COLOR = Color(0xFFFF3B30)

/** Corner radius of the tour's spotlight around an item. */
private val ITEM_CORNER = 16.dp

/** Size of each icon and the gap between icon and label. */
private val ICON_SIZE = 24.dp
private val ICON_LABEL_GAP = 2.dp

/**
 * Actions for the toolbar.
 *
 * @property startTimeTravel turns the globe into a map of the past.
 * @property startQuiz starts a round of the quiz.
 * @property showPassport opens the passport.
 * @property showAbout opens the About card.
 */
internal class ModeActions(
    val startTimeTravel: () -> Unit,
    val startQuiz: () -> Unit,
    val showPassport: () -> Unit,
    val showAbout: () -> Unit,
)

/**
 * The row of labelled buttons for the app's main features, at the top of the dock above the search
 * field. Each item has an icon and a short label so it's clear what it does.
 *
 * @param actions what each button does.
 * @param modifier applied to the root element.
 * @param enabled whether the buttons react to taps. It's `false` while the toolbar animates away, so
 *   a quick second tap can't start another feature.
 * @param stamps how many countries are in the passport, shown as a badge on its button.
 * @param tourTargets where the tour records each button's position, so it can point at it.
 */
@Composable
internal fun ModeToolbar(
    actions: ModeActions,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stamps: Int = 0,
    tourTargets: TourTargets? = null,
) {
    Row(modifier = modifier.fillMaxWidth()) {
        listOf(
            ToolbarEntry(
                Res.drawable.ic_time_travel,
                Res.string.toolbar_time_travel,
                TourStop.TimeTravel,
                actions.startTimeTravel,
            ),
            ToolbarEntry(Res.drawable.ic_quiz, Res.string.toolbar_quiz, TourStop.Quiz, actions.startQuiz),
            ToolbarEntry(
                Res.drawable.ic_passport,
                Res.string.toolbar_passport,
                TourStop.Passport,
                actions.showPassport,
                badge = stamps.takeIf { it > 0 },
            ),
            ToolbarEntry(Res.drawable.ic_about, Res.string.toolbar_about, TourStop.About, actions.showAbout),
        ).forEach { entry -> ToolbarItem(entry, enabled, tourTargets) }
    }
}

/**
 * One toolbar button.
 *
 * @property icon the button's icon.
 * @property label the text under the icon.
 * @property stop the tour stop that explains this button.
 * @property onClick what the button does.
 * @property badge a number to show on the icon, or `null` for none.
 */
private class ToolbarEntry(
    val icon: DrawableResource,
    val label: StringResource,
    val stop: TourStop,
    val onClick: () -> Unit,
    val badge: Int? = null,
)

/** One toolbar button: an icon above its label. */
@Composable
private fun RowScope.ToolbarItem(entry: ToolbarEntry, enabled: Boolean, tourTargets: TourTargets?) {
    val color = MaterialTheme.colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ICON_LABEL_GAP),
        modifier = Modifier
            .weight(1f)
            .heightIn(min = GLASS_TOUCH_TARGET)
            .tourTarget(tourTargets, entry.stop, ITEM_CORNER)
            .clickable(enabled = enabled, role = Role.Button, onClick = entry.onClick)
            .padding(ITEM_PADDING),
    ) {
        Box {
            // The label below already describes the button, so the icon itself needs no description.
            Icon(
                painterResource(entry.icon),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(ICON_SIZE),
            )
            entry.badge?.let { count -> CountBadge(count, Modifier.align(Alignment.TopEnd)) }
        }
        Text(
            text = stringResource(entry.label),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A small red pill with [count] on the corner of an icon. */
@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = count.toString(),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .offset(x = BADGE_OFFSET_X, y = BADGE_OFFSET_Y)
            .defaultMinSize(minWidth = BADGE_MIN_SIZE, minHeight = BADGE_MIN_SIZE)
            .background(BADGE_COLOR, CircleShape)
            .padding(horizontal = BADGE_PADDING_HORIZONTAL),
    )
}

@Preview
@Composable
private fun ModeToolbarPreview() {
    ZeitreiseTheme {
        ModeToolbar(actions = ModeActions({}, {}, {}, {}), stamps = 3)
    }
}
