package app.logbook.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Design tokens. Components use these, never raw values.
 *
 * Colour is meaning:
 *  - accent  : things you can do (buttons) and "you improved" (beat last time, new best).
 *  - good    : inside your target range / target reached.
 *  - warn    : above your range. Below range stays neutral: no alarm for "not yet".
 *  - danger  : destructive actions only.
 * Everything else is greyscale, so the few coloured things carry information.
 */
object Palette {
    val bg = Color(0xFF0B0B0C)
    val surface = Color(0xFF151517)
    val raised = Color(0xFF1E1E21)
    val line = Color(0xFF2A2A2E)
    val text = Color(0xFFF4F4F5)
    val text2 = Color(0xFFA6A6AD)
    val text3 = Color(0xFF6E6E76)
    val accent = Color(0xFFFF5A36)
    val onAccent = Color(0xFF0B0B0C)
    val good = Color(0xFF5BD69A)
    val warn = Color(0xFFF0B24A)
    val danger = Color(0xFFFF6B6B)
}

object Space {
    val xs = 4.dp; val sm = 8.dp; val md = 12.dp; val lg = 16.dp; val xl = 24.dp; val xxl = 32.dp
    val touch = 48.dp   // minimum touch target
}

object Radius { val card = 16.dp; val control = 12.dp; val bar = 4.dp }

/** Numbers use tabular figures so live values never shift the layout. */
private const val TNUM = "tnum"

object Type {
    val display = TextStyle(fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = Palette.text)
    val numLarge = TextStyle(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = Palette.text)
    val num = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM, color = Palette.text)
    val numSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = TNUM, color = Palette.text2)
    val title = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, color = Palette.text)
    val heading = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Palette.text)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, color = Palette.text)
    val label = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = Palette.text2)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = Palette.text3)
}

@Composable
fun LogbookTheme(content: @Composable () -> Unit) {
    // Dark only, by design: gym lighting and an OLED screen.
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.accent, onPrimary = Palette.onAccent,
            secondary = Palette.text2, onSecondary = Palette.bg,
            background = Palette.bg, onBackground = Palette.text,
            surface = Palette.surface, onSurface = Palette.text,
            surfaceVariant = Palette.raised, onSurfaceVariant = Palette.text2,
            surfaceContainer = Palette.surface, surfaceContainerHigh = Palette.raised,
            surfaceContainerHighest = Palette.raised, surfaceContainerLow = Palette.surface,
            outline = Palette.line, outlineVariant = Palette.line,
            error = Palette.danger, onError = Palette.bg,
        ),
        content = content,
    )
}
