package com.paarth.zeitreise.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassTransformTarget
import dev.chrisbanes.haze.glass.hazeGlass

/** Minimum touch target size. */
internal val GLASS_TOUCH_TARGET = 44.dp

/** Padding inside a glass button. */
private val BUTTON_PADDING_HORIZONTAL = 18.dp
private val BUTTON_PADDING_VERTICAL = 10.dp

/** Scale of a button while pressed. */
private const val PRESSED_SCALE = 0.94f

/** How much a button brightens while pressed. */
private const val PRESSED_BRIGHTENING = 0.12f

/** How much the blur brightens what it shows, so the globe glows softly through the glass. */
private const val GLASS_WHITE_POINT = 0.2f

/** Opacity of the accent tint on prominent buttons. */
private const val PROMINENT_TINT_ALPHA = 0.82f

/** Spring used for the press animation. */
private val PRESS_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMedium,
)

/** Night-sky tint over the glass, so panels read as part of space rather than grey slabs. */
private val PANEL_TINT = Color(0xFF0B1426).copy(alpha = 0.72f)

/** Fill of a prominent button or selected chip: deeper than the accent, so its white label stays readable. */
internal val PROMINENT_FILL = Color(0xFF2F7CF6)

/** The Haze state the glass blurs (the globe). */
internal val LocalGlassBackdrop = staticCompositionLocalOf<HazeState?> { null }

/** A capsule shape for buttons and search fields. */
internal val CapsuleShape = RoundedCornerShape(percent = 50)

/** A glass panel holding [content], with light text. */
@Composable
internal fun GlassPanel(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = remember(shape) {
        GlassStyle.regular.then {
            shape(shape)
            whitePoint(GLASS_WHITE_POINT)
        }
    }
    // Pass min constraints on so content can fill a panel with a minimum height.
    Box(
        propagateMinConstraints = true,
        modifier = modifier.glass(style, shape, frost = PANEL_TINT, fallback = MaterialTheme.colorScheme.surface),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            content = { content() },
        )
    }
}

/** A glass button that shrinks and brightens when pressed. */
@Composable
internal fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    shape: RoundedCornerShape = CapsuleShape,
    contentPadding: Dp = BUTTON_PADDING_HORIZONTAL,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val accent = MaterialTheme.colorScheme.primary
    val style = remember(shape) {
        GlassStyle.regular.then {
            shape(shape)
            whitePoint(GLASS_WHITE_POINT)
            pressed {
                animate(toSpec = PRESS_SPRING, fromSpec = PRESS_SPRING) {
                    scale(PRESSED_SCALE)
                    whitePointDelta(PRESSED_BRIGHTENING)
                }
            }
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = GLASS_TOUCH_TARGET, minHeight = GLASS_TOUCH_TARGET)
            .glass(
                style = style,
                shape = shape,
                frost = if (prominent) PROMINENT_FILL.copy(alpha = PROMINENT_TINT_ALPHA) else PANEL_TINT,
                fallback = if (prominent) PROMINENT_FILL else MaterialTheme.colorScheme.surface,
                interactionSource = interactions,
            )
            .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = contentPadding, vertical = BUTTON_PADDING_VERTICAL),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (prominent) Color.White else accent,
            content = { content() },
        )
    }
}

/** A round glass button for an icon, like close or info. */
@Composable
internal fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    GlassButton(
        onClick = onClick,
        modifier = modifier.size(GLASS_TOUCH_TARGET),
        shape = CircleShape,
        contentPadding = 0.dp,
        content = content,
    )
}

/** Draws glass that blurs the globe behind it, or a plain [fallback] fill if there is no globe. */
@Composable
private fun Modifier.glass(
    style: GlassStyle,
    shape: RoundedCornerShape,
    frost: Color,
    fallback: Color,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val backdrop = LocalGlassBackdrop.current
    return if (backdrop != null) {
        hazeGlass(
            input = HazeInput.Sources(backdrop),
            style = style,
            interactionSource = interactionSource,
            interactionTransformTarget = GlassTransformTarget.MaterialAndContent,
        )
            // A dark tint on top keeps the text readable over both space and the globe.
            .background(frost, shape)
    } else {
        clip(shape).background(fallback)
    }
}
