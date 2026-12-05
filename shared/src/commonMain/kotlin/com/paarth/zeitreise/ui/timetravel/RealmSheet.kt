package com.paarth.zeitreise.ui.timetravel

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.paarth.zeitreise.domain.MAP_YEARS
import com.paarth.zeitreise.domain.Realm
import com.paarth.zeitreise.domain.greatRealms
import com.paarth.zeitreise.ui.glass.CapsuleShape
import com.paarth.zeitreise.ui.glass.GlassButton
import com.paarth.zeitreise.ui.glass.SHEET_BODY_END_PADDING
import com.paarth.zeitreise.ui.glass.SheetHeader
import com.paarth.zeitreise.ui.globe.StoryPanel
import com.paarth.zeitreise.ui.globe.StoryState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.close_realm
import zeitreise.shared.generated.resources.realm_earlier
import zeitreise.shared.generated.resources.realm_in_year
import zeitreise.shared.generated.resources.realm_land_held_by
import zeitreise.shared.generated.resources.realm_later
import zeitreise.shared.generated.resources.realm_not_on_map
import zeitreise.shared.generated.resources.realm_part_of
import zeitreise.shared.generated.resources.realm_step_description
import zeitreise.shared.generated.resources.realm_try_instead
import zeitreise.shared.generated.resources.story_retry
import zeitreise.shared.generated.resources.time_travel_failed
import zeitreise.shared.generated.resources.time_travel_loading

/** How many great realms a card suggests when its realm has no article or isn't on the map. */
private const val SUGGESTED_REALMS = 3

/**
 * The card for the selected realm: its name and year, buttons to step to the year before or after
 * while keeping the realm, and its story. While a step loads, or when the realm isn't on that
 * year's map, the card stays open and says so.
 *
 * @param state the Time Travel state with a selected or followed realm.
 * @param story the story for the selected realm.
 * @param actions the control actions.
 */
@Composable
internal fun ColumnScope.RealmSheetContent(state: TimeTravelState.On, story: StoryState, actions: TimeTravelActions) {
    val name = state.realmName ?: return
    val yearText = yearLabel(state.year)
    val realm = state.selected
    SheetHeader(
        title = name,
        subtitle = realm?.partOf?.let { stringResource(Res.string.realm_part_of, it, yearText) }
            ?: stringResource(Res.string.realm_in_year, yearText),
        closeLabel = stringResource(Res.string.close_realm),
        onClose = { actions.realm.select(null) },
    )
    RealmYearStepper(name = name, yearIndex = state.yearIndex, onStep = actions.realm.stepYear)
    if (realm != null && state.formerly != null) {
        // Said plainly: this is who held the land on the map, not a claim about who succeeded whom.
        Text(
            text = stringResource(Res.string.realm_land_held_by, state.formerly, yearText, realm.name),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (realm != null) {
        StoryPanel(
            story = story,
            onRetry = actions.realm.retryStory,
            onNextFact = actions.realm.nextFact,
            modifier = Modifier.padding(end = SHEET_BODY_END_PADDING),
        )
    } else {
        FollowStatus(state = state, name = name, yearText = yearText, onRetry = actions.retry)
    }
    // A realm without an article, or missing from the map, is a dead end, so point to the great
    // realms of the same year.
    val greatRealms = state.readyMap?.greatRealms().orEmpty().filter { it !== realm }
    val deadEnd = story == StoryState.NoArticle || (realm == null && state.map is PastMap.Ready)
    if (deadEnd && greatRealms.isNotEmpty()) {
        RealmSuggestions(yearText, greatRealms.take(SUGGESTED_REALMS), onSelect = actions.realm.select)
    }
}

/** What happened to a realm followed into another year: its map is loading, failed, or lacks it. */
@Composable
private fun FollowStatus(state: TimeTravelState.On, name: String, yearText: String, onRetry: () -> Unit) {
    when (state.map) {
        PastMap.Loading -> SecondaryText(stringResource(Res.string.time_travel_loading, yearText))
        PastMap.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
            SecondaryText(stringResource(Res.string.time_travel_failed, yearText), Modifier.weight(1f))
            GlassButton(onClick = onRetry) { Text(stringResource(Res.string.story_retry)) }
        }
        is PastMap.Ready -> Text(
            text = stringResource(Res.string.realm_not_on_map, name, yearText),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/**
 * Buttons for the map years just before and after this one, so the user can watch [name] grow
 * and shrink. There's no button past the first or last map.
 */
@Composable
private fun RealmYearStepper(name: String, yearIndex: Int, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(JUMP_GAP), modifier = modifier) {
        MAP_YEARS.getOrNull(yearIndex - 1)?.let { year ->
            StepChip(Res.string.realm_earlier, name, yearLabel(year)) { onStep(-1) }
        }
        MAP_YEARS.getOrNull(yearIndex + 1)?.let { year ->
            StepChip(Res.string.realm_later, name, yearLabel(year)) { onStep(1) }
        }
    }
}

/** One step button, labelled with an arrow and [year], and described for screen readers. */
@Composable
private fun StepChip(label: StringResource, name: String, year: String, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val description = stringResource(Res.string.realm_step_description, name, year)
    Text(
        text = stringResource(label, year),
        style = MaterialTheme.typography.labelLarge,
        color = accent,
        maxLines = 1,
        modifier = Modifier
            .clip(CapsuleShape)
            .background(accent.copy(alpha = JUMP_TINT_ALPHA))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .heightIn(min = JUMP_HEIGHT)
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = JUMP_PADDING),
    )
}

/** A few of the year's great realms to meet instead, as buttons that open them. */
@Composable
private fun RealmSuggestions(
    year: String,
    realms: List<Realm>,
    onSelect: (Realm) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(PANEL_SPACING),
        modifier = modifier.padding(top = PANEL_SPACING),
    ) {
        Text(stringResource(Res.string.realm_try_instead, year), style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PANEL_SPACING),
            verticalArrangement = Arrangement.spacedBy(PANEL_SPACING),
        ) {
            realms.forEach { realm ->
                GlassButton(onClick = { onSelect(realm) }) {
                    Text(realm.name, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
