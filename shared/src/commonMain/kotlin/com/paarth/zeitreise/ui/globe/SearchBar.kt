package com.paarth.zeitreise.ui.globe

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.paarth.zeitreise.domain.SearchResult
import com.paarth.zeitreise.ui.PreviewSamples
import com.paarth.zeitreise.ui.SECONDARY_TEXT_ALPHA
import com.paarth.zeitreise.ui.ZeitreiseTheme
import com.paarth.zeitreise.ui.glass.CapsuleShape
import com.paarth.zeitreise.ui.glass.GlassButton
import com.paarth.zeitreise.ui.glass.GlassPanel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.search_cancel
import zeitreise.shared.generated.resources.search_clear
import zeitreise.shared.generated.resources.search_in_country
import zeitreise.shared.generated.resources.search_no_results
import zeitreise.shared.generated.resources.search_placeholder

/** Maximum width, same as the country sheet. */
private val SEARCH_MAX_WIDTH = 480.dp

/** Height of the search field and each result row. */
private val FIELD_HEIGHT = 48.dp
private val ROW_HEIGHT = 52.dp

/** Padding in the field and result rows. */
private val HORIZONTAL_PADDING = 16.dp

/** Gap between the results and the field. */
private val RESULTS_GAP = 8.dp

/** Corner radius of the results card. */
private val RESULTS_CORNER = 16.dp

/** Size of the search and clear icons. */
private val GLYPH_SIZE = 16.dp
private val CLEAR_GLYPH_SIZE = 10.dp

/** Stroke width of the icons. */
private val GLYPH_STROKE = 2.dp

/** Minimum touch target for the clear button. */
private val TOUCH_TARGET = 44.dp

/** Starting scale of the results and Cancel button. */
private const val RESULTS_START_SCALE = 0.92f

/** The results card grows from the middle of its bottom edge. */
private val RESULTS_ORIGIN = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)

/** A slightly bouncy spring for the results and Cancel button. */
private val SEARCH_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

/** Position of the magnifying glass's lens and handle, as shares of the icon size. */
private const val LENS_RADIUS = 0.34f
private const val LENS_CENTER = 0.42f
private const val HANDLE_END = 0.95f

/** Where the handle starts, just outside the lens. */
private const val HANDLE_START_FACTOR = 0.75f

/** Corner radius of and padding inside the dock that holds the toolbar and the field. */
private val DOCK_CORNER = 28.dp
private val DOCK_PADDING = 6.dp

/** Opacity of the field's inset inside the dock. */
private const val INSET_ALPHA = 0.1f

/** Opacity of the dividers between results. */
private const val DIVIDER_ALPHA = 0.12f

/**
 * The search bar at the bottom of the screen. It searches countries and states while typing and
 * shows results in a card above it. The query and results are hoisted to the view model.
 *
 * @param query the text in the field.
 * @param results the places matching [query], best first.
 * @param onQueryChange called with the new text as the user types.
 * @param onChoose called when the user picks a result.
 * @param onSubmit called when the user presses Search on the keyboard.
 * @param modifier applied to the root element.
 * @param placeholder the hint shown while the field is empty.
 * @param fieldModifier applied to the field and its Cancel button, without the results or [dockTop].
 * @param dockTop content shown above the field inside one glass dock, such as the toolbar, or `null`
 *   for the field on its own.
 */
@Composable
internal fun SearchBar(
    query: String,
    results: List<SearchResult>,
    onQueryChange: (String) -> Unit,
    onChoose: (SearchResult) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: StringResource = Res.string.search_placeholder,
    fieldModifier: Modifier = Modifier,
    dockTop: (@Composable () -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val choose: (SearchResult) -> Unit = { result ->
        focusManager.clearFocus()
        onChoose(result)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(RESULTS_GAP),
        modifier = modifier.widthIn(max = SEARCH_MAX_WIDTH).fillMaxWidth(),
    ) {
        AnimatedVisibility(
            visible = focused && query.isNotBlank(),
            enter = fadeIn() + scaleIn(SEARCH_SPRING, initialScale = RESULTS_START_SCALE, RESULTS_ORIGIN),
            exit = fadeOut() + scaleOut(SEARCH_SPRING, targetScale = RESULTS_START_SCALE, RESULTS_ORIGIN),
        ) {
            SearchResults(results = results, onChoose = choose)
        }
        val searchRow = @Composable {
            SearchRow(
                query = query,
                placeholder = placeholder,
                focused = focused,
                framed = dockTop == null,
                onQueryChange = onQueryChange,
                onSearch = {
                    focusManager.clearFocus()
                    onSubmit()
                },
                onCancel = {
                    onQueryChange("")
                    focusManager.clearFocus()
                },
                onFocusChanged = { focused = it },
                modifier = fieldModifier,
            )
        }
        if (dockTop == null) {
            searchRow()
        } else {
            GlassPanel(shape = RoundedCornerShape(DOCK_CORNER), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(DOCK_PADDING)) {
                    dockTop()
                    searchRow()
                }
            }
        }
    }
}

/**
 * The search field with a Cancel button beside it while it has focus. On its own the field is a
 * glass capsule; inside the dock ([framed] is `false`) it's a soft inset in the dock's glass.
 */
@Composable
private fun SearchRow(
    query: String,
    placeholder: StringResource,
    focused: Boolean,
    framed: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onCancel: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RESULTS_GAP),
        modifier = modifier,
    ) {
        SearchField(
            query = query,
            placeholder = placeholder,
            framed = framed,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { onFocusChanged(it.isFocused) },
        )
        AnimatedVisibility(
            visible = focused,
            enter = fadeIn() + scaleIn(SEARCH_SPRING, initialScale = RESULTS_START_SCALE),
            exit = fadeOut() + scaleOut(SEARCH_SPRING, targetScale = RESULTS_START_SCALE),
        ) {
            val cancel = @Composable {
                Text(text = stringResource(Res.string.search_cancel), style = MaterialTheme.typography.bodyLarge)
            }
            if (framed) {
                GlassButton(onClick = onCancel, modifier = Modifier.heightIn(min = FIELD_HEIGHT)) { cancel() }
            } else {
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = FIELD_HEIGHT)) { cancel() }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    placeholder: StringResource,
    framed: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val secondary = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA)
    val fieldModifier = modifier.heightIn(min = FIELD_HEIGHT)
    val inset = MaterialTheme.colorScheme.onSurface.copy(alpha = INSET_ALPHA)
    FieldFrame(
        framed = framed,
        modifier = if (framed) fieldModifier else fieldModifier.background(inset, CapsuleShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HORIZONTAL_PADDING / 2),
            modifier = Modifier.padding(start = HORIZONTAL_PADDING),
        ) {
            MagnifyingGlass(tint = secondary)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                ClearButton(tint = secondary, onClick = { onQueryChange("") })
            } else {
                Box(Modifier.size(HORIZONTAL_PADDING / 2))
            }
        }
    }
}

/** A glass capsule around the field when [framed], or a plain box when the dock's glass is already behind it. */
@Composable
private fun FieldFrame(framed: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    if (framed) {
        GlassPanel(shape = CapsuleShape, modifier = modifier) { content() }
    } else {
        Box(modifier = modifier, propagateMinConstraints = true) { content() }
    }
}

@Composable
private fun SearchResults(results: List<SearchResult>, onChoose: (SearchResult) -> Unit) {
    GlassPanel(shape = RoundedCornerShape(RESULTS_CORNER), modifier = Modifier.fillMaxWidth()) {
        Column {
            if (results.isEmpty()) {
                Text(
                    text = stringResource(Res.string.search_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA),
                    modifier = Modifier.padding(HORIZONTAL_PADDING),
                )
            }
            val divider = MaterialTheme.colorScheme.onSurface.copy(alpha = DIVIDER_ALPHA)
            results.forEachIndexed { index, result ->
                if (index > 0) HorizontalDivider(color = divider)
                ResultRow(result = result, onClick = { onChoose(result) })
            }
        }
    }
}

@Composable
private fun ResultRow(result: SearchResult, onClick: () -> Unit) {
    val subtitle = when (result) {
        is SearchResult.CountryMatch -> result.country.continent
        is SearchResult.SubdivisionMatch -> stringResource(Res.string.search_in_country, result.country.name)
    }
    Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clickable(onClick = onClick)
            .padding(horizontal = HORIZONTAL_PADDING),
    ) {
        Text(text = result.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA),
            maxLines = 1,
        )
    }
}

@Composable
private fun MagnifyingGlass(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(GLYPH_SIZE)) {
        val stroke = GLYPH_STROKE.toPx()
        val lens = Offset(size.width * LENS_CENTER, size.height * LENS_CENTER)
        drawCircle(tint, radius = size.minDimension * LENS_RADIUS, center = lens, style = Stroke(stroke))
        val handleStart = lens + Offset(size.width * LENS_RADIUS, size.height * LENS_RADIUS) * HANDLE_START_FACTOR
        drawLine(tint, handleStart, Offset(size.width * HANDLE_END, size.height * HANDLE_END), stroke, StrokeCap.Round)
    }
}

@Composable
private fun ClearButton(tint: Color, onClick: () -> Unit) {
    val label = stringResource(Res.string.search_clear)
    IconButton(onClick = onClick, modifier = Modifier.size(TOUCH_TARGET).semantics { contentDescription = label }) {
        Canvas(modifier = Modifier.size(CLEAR_GLYPH_SIZE)) {
            val stroke = GLYPH_STROKE.toPx()
            drawLine(tint, Offset.Zero, Offset(size.width, size.height), stroke, StrokeCap.Round)
            drawLine(tint, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
        }
    }
}

@Preview
@Composable
private fun SearchBarPreview() {
    ZeitreiseTheme {
        SearchBar(query = "", results = emptyList(), onQueryChange = {}, onChoose = {}, onSubmit = {})
    }
}

@Preview
@Composable
private fun SearchResultsPreview() {
    ZeitreiseTheme {
        SearchResults(
            results = listOf(
                SearchResult.CountryMatch(PreviewSamples.india),
                SearchResult.SubdivisionMatch(name = "Kerala", country = PreviewSamples.india),
            ),
            onChoose = {},
        )
    }
}
