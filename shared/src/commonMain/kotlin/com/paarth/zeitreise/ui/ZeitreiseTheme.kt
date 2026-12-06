package com.paarth.zeitreise.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import zeitreise.shared.generated.resources.Res
import zeitreise.shared.generated.resources.libre_baskerville

/** The dark background behind the globe. */
private val NIGHT_SKY = Color(0xFF070B14)

/** Accent colour for links and icons, a light blue that reads well on the dark glass. */
private val GLASS_ACCENT = Color(0xFF7CB8FF)

/** Text colour on the dark glass panels. */
private val GLASS_TEXT = Color(0xFFF2F5FA)

/** Solid colour of the glass when there's nothing behind to blur. */
private val GLASS_SURFACE = Color(0xFF141E33)

/** Text colour on the dark background, like on the welcome screen. */
private val STARLIGHT = Color(0xFFF5F5F7)

/** Opacity of secondary text on the glass panels. */
internal const val SECONDARY_TEXT_ALPHA = 0.6f

/** The app's colours: a night-sky background, dark glass panels with light text, and a light blue accent. */
private val ZEITREISE_COLORS = darkColorScheme(
    primary = GLASS_ACCENT,
    onPrimary = Color.White,
    background = NIGHT_SKY,
    onBackground = STARLIGHT,
    surface = GLASS_SURFACE,
    onSurface = GLASS_TEXT,
)

/** Text styles based on Apple's type scale, mapped to Material's roles so all platforms match. */
private val ZEITREISE_TYPOGRAPHY = Typography(
    // Large Title
    headlineLarge = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold),
    // Title 2
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    // Headline
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    // Body
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp),
    // Subheadline
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp),
    // Footnote
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
)

/** Applies the app's colours and text styles to [content]. */
@Composable
internal fun ZeitreiseTheme(content: @Composable () -> Unit): Unit = MaterialTheme(
    colorScheme = ZEITREISE_COLORS,
    typography = ZEITREISE_TYPOGRAPHY,
    content = content,
)

/** The serif for the app's name and the Time Travel year, which gives them the feel of an old atlas. */
@Composable
internal fun displayFontFamily(): FontFamily = FontFamily(
    Font(
        resource = Res.font.libre_baskerville,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight)),
    ),
)
