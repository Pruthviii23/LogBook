package app.logbook.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.logbook.R

/**
 * Design tokens for the `field-plate` style (see DESIGN.md). Components use these, never raw values.
 *
 * Colour is meaning:
 *  - good : inside your target range / target reached / you improved.
 *  - red  : above your range, destructive actions, and the one decorative sun disc.
 *  Below range stays ink: no alarm for "not yet". Everything else is warm paper and ink.
 */
object Palette {
    val paper = Color(0xFFEFDECB)
    val paperHi = Color(0xFFF5E9DA)
    val paperLo = Color(0xFFE3CFB6)
    val sand = Color(0xFFD6BB95)
    val ink = Color(0xFF2D2A1E)
    val ink2 = Color(0xFF5E5443)
    val ink3 = Color(0xFF766A56)
    val line = Color(0x4D2D2A1E)        // ink at 30 %
    val lineSoft = Color(0x262D2A1E)    // ink at 15 %
    val olive = Color(0xFF8A8F58)
    val good = Color(0xFF5E6934)
    val oliveDeep = Color(0xFF3C3F24)
    val red = Color(0xFFD04030)

    // Older names, kept so every screen reads the same tokens.
    val bg = paper
    val surface = paperHi
    val raised = paperLo
    val text = ink
    val text2 = ink2
    val text3 = ink3
    val accent = red
    val warn = red
    val danger = red

    /** Streak / activity ramp, from nothing logged to everything logged. */
    val ramp = listOf(paperLo, sand, olive, good, oliveDeep)
}

object Space {
    val xs = 4.dp; val sm = 8.dp; val md = 12.dp; val lg = 16.dp; val page = 20.dp; val xl = 24.dp; val xxl = 32.dp
    val touch = 48.dp   // minimum touch target
}

object Radius { val card = 0.dp; val control = 2.dp; val bar = 1.dp }

object Fonts {
    val condensed = FontFamily(
        Font(R.font.barlow_condensed_medium, FontWeight.Medium),
        Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    )
    val grotesk = FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
    )
    val mono = FontFamily(
        Font(R.font.plex_mono_regular, FontWeight.Normal),
        Font(R.font.plex_mono_medium, FontWeight.Medium),
    )
}

/** Numbers use tabular figures so live values never shift the layout. */
private const val TNUM = "tnum"

object Type {
    /** The plate index numerals, `01/` over `05`. */
    val index = TextStyle(fontFamily = Fonts.condensed, fontSize = 46.sp, lineHeight = 42.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = TNUM, letterSpacing = (-0.01).em, color = Palette.ink)
    val display = TextStyle(fontFamily = Fonts.condensed, fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = TNUM, color = Palette.ink)
    val numLarge = TextStyle(fontFamily = Fonts.condensed, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = TNUM, color = Palette.ink)
    val num = TextStyle(fontFamily = Fonts.condensed, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = TNUM, color = Palette.ink)
    /** Coordinate-style data lines: monospace, small. */
    val numSmall = TextStyle(fontFamily = Fonts.mono, fontSize = 12.sp, lineHeight = 17.sp, fontFeatureSettings = TNUM, color = Palette.ink2)
    val title = TextStyle(fontFamily = Fonts.condensed, fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.01.em, color = Palette.ink)
    val heading = TextStyle(fontFamily = Fonts.grotesk, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink)
    val body = TextStyle(fontFamily = Fonts.grotesk, fontSize = 16.sp, lineHeight = 22.sp, color = Palette.ink)
    /** Always shown in caps (see [Cap]). */
    val label = TextStyle(fontFamily = Fonts.mono, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
        letterSpacing = 0.12.em, color = Palette.ink2)
    val caption = TextStyle(fontFamily = Fonts.mono, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.02.em, color = Palette.ink3)
    val button = TextStyle(fontFamily = Fonts.mono, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.em)
}

@Composable
fun LogbookTheme(content: @Composable () -> Unit) {
    // Light only, by design: the whole look is ink on warm paper.
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.ink, onPrimary = Palette.paper,
            secondary = Palette.ink2, onSecondary = Palette.paper,
            secondaryContainer = Palette.sand, onSecondaryContainer = Palette.ink,
            background = Palette.paper, onBackground = Palette.ink,
            surface = Palette.paper, onSurface = Palette.ink,
            surfaceVariant = Palette.paperLo, onSurfaceVariant = Palette.ink2,
            surfaceContainer = Palette.paperHi, surfaceContainerHigh = Palette.paperHi,
            surfaceContainerHighest = Palette.paperLo, surfaceContainerLow = Palette.paperHi, surfaceContainerLowest = Palette.paper,
            outline = Palette.line, outlineVariant = Palette.lineSoft,
            error = Palette.red, onError = Palette.paper,
        ),
        typography = Typography(
            bodyLarge = Type.body, bodyMedium = Type.body.copy(fontSize = 14.sp), bodySmall = Type.caption,
            labelLarge = Type.button, labelMedium = Type.label, labelSmall = Type.label,
            titleLarge = Type.title, titleMedium = Type.heading, titleSmall = Type.heading,
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(Radius.control), small = RoundedCornerShape(Radius.control),
            medium = RoundedCornerShape(Radius.control), large = RoundedCornerShape(Radius.control),
            extraLarge = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
        ),
        content = content,
    )
}
