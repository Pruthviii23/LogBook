package app.logbook.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.logbook.core.dayLabel
import app.logbook.core.today
import java.util.Locale

// ------------------------------------------------------------------ Text

/** A label: always monospace caps. */
@Composable
fun Cap(text: String, modifier: Modifier = Modifier, color: Color = Palette.ink2, style: TextStyle = Type.label) =
    Text(text.uppercase(Locale.ENGLISH), style = style.copy(color = color), modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, index: String? = null) =
    Row(modifier.fillMaxWidth().padding(top = Space.lg, bottom = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Crosshair(Modifier.size(9.dp))
        Spacer(Modifier.width(Space.sm))
        Cap(text, color = Palette.ink)
        Spacer(Modifier.width(Space.sm))
        Box(Modifier.weight(1f).height(1.dp).background(Palette.line))
        if (index != null) { Spacer(Modifier.width(Space.sm)); Cap(index, color = Palette.ink3) }
    }

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Type.body.copy(color = Palette.ink2), modifier = modifier)

/** Small caps tag. Outlined by default; filled for the strongest signal (a new best). */
@Composable
fun Tag(text: String, color: Color = Palette.good, filled: Boolean = false) =
    Text(
        text.uppercase(Locale.ENGLISH), style = Type.label.copy(color = if (filled) Palette.paper else color, fontSize = 10.sp),
        modifier = Modifier
            .then(if (filled) Modifier.background(color, RoundedCornerShape(Radius.bar)) else Modifier.border(1.dp, color, RoundedCornerShape(Radius.bar)))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )

// ------------------------------------------------------------------ Surfaces

/**
 * A plate: lifted paper with a hairline frame whose lines run 6 dp past each corner, like
 * construction lines on a drawing. [index] puts a small `A01`-style marker top-right.
 */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, index: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxWidth().padding(horizontal = 6.dp).plateFrame()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.paperHi)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(Space.lg),
            content = content,
        )
        if (index != null) Cap(index, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 8.dp), color = Palette.ink3)
    }
}

/** Hairline frame with lines extending past the corners. */
fun Modifier.plateFrame(overhang: Dp = 6.dp, color: Color = Palette.line): Modifier = drawBehind {
    val o = overhang.toPx(); val s = 1.dp.toPx(); val w = size.width; val h = size.height
    drawLine(color, Offset(-o, 0f), Offset(w + o, 0f), s)
    drawLine(color, Offset(-o, h), Offset(w + o, h), s)
    drawLine(color, Offset(0f, -o), Offset(0f, h + o), s)
    drawLine(color, Offset(w, -o), Offset(w, h + o), s)
}

// ------------------------------------------------------------------ Buttons

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) =
    Button(
        onClick, modifier.heightIn(min = 52.dp), enabled = enabled, shape = RoundedCornerShape(Radius.control),
        colors = ButtonDefaults.buttonColors(containerColor = Palette.ink, contentColor = Palette.paper,
            disabledContainerColor = Palette.paperLo, disabledContentColor = Palette.ink3),
        contentPadding = PaddingValues(horizontal = Space.lg),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(16.dp)); Spacer(Modifier.width(Space.sm)) }
        Text(text.uppercase(Locale.ENGLISH), style = Type.button, maxLines = 1)
    }

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.ink, icon: ImageVector? = null) =
    OutlinedButton(
        onClick, modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(Radius.control),
        border = androidx.compose.foundation.BorderStroke(1.dp, Palette.ink.copy(alpha = 0.55f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        contentPadding = PaddingValues(horizontal = Space.lg),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(16.dp)); Spacer(Modifier.width(Space.sm)) }
        Text(text.uppercase(Locale.ENGLISH), style = Type.button, maxLines = 1)
    }

/** Text-only action, in caps. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, color: Color = Palette.ink2, modifier: Modifier = Modifier) =
    TextButton(onClick, modifier) { Text(text.uppercase(Locale.ENGLISH), style = Type.label.copy(color = color)) }

// ------------------------------------------------------------------ Headers

/**
 * The poster band that opens every main page: `01/` over `05` in big numerals, caps meta lines
 * top-right with a short rule, then the title and a data line. A dotted arc runs behind it;
 * [sun] adds the red disc (one per app screen at most).
 */
@Composable
fun PageHeader(
    index: Int, total: Int, title: String, data: String? = null, meta: List<String> = emptyList(),
    sun: Boolean = false, actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val c = Offset(size.width * 0.66f, size.height * 0.40f)
            if (sun) drawCircle(Palette.red, radius = 46.dp.toPx(), center = c)
            drawCircle(Palette.line, radius = size.height * 0.62f, center = c,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))))
            drawLine(Palette.line, Offset(c.x, 0f), Offset(c.x, size.height), 1.dp.toPx())
        }.padding(top = Space.lg, bottom = Space.md),
    ) {
        Column {
            Row(Modifier.fillMaxWidth()) {
                Column {
                    Text(String.format(Locale.US, "%02d/", index), style = Type.index)
                    Text(String.format(Locale.US, "%02d", total), style = Type.index)
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    meta.forEach { Cap(it, color = Palette.ink, style = Type.label.copy(letterSpacing = Type.label.letterSpacing * 1.4f)) }
                    if (meta.isNotEmpty()) Box(Modifier.padding(top = 6.dp).width(18.dp).height(1.dp).background(Palette.ink))
                    Row(Modifier.padding(top = Space.xs), verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
            Spacer(Modifier.height(Space.lg))
            Text(title.uppercase(Locale.ENGLISH), style = Type.label.copy(color = Palette.ink, fontSize = 14.sp, letterSpacing = Type.label.letterSpacing * 1.3f))
            if (data != null) Text(data, style = Type.numSmall, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** Compact header for sub-screens: condensed caps title over a caps subtitle. */
@Composable
fun Header(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = Space.xl, bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Cap(subtitle, Modifier.padding(bottom = 2.dp))
            Text(title.uppercase(Locale.ENGLISH), style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
    Row(Modifier.fillMaxWidth().padding(bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Crosshair(Modifier.size(9.dp)); Box(Modifier.weight(1f).height(1.dp).background(Palette.line))
    }
}

// ------------------------------------------------------------------ Steppers and selectors

/** ‹ label › in a hairline box. Tapping the label resets (e.g. back to today). */
@Composable
fun StepBar(label: String, onPrev: () -> Unit, onNext: () -> Unit, canNext: Boolean, onLabel: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().border(1.dp, Palette.line).background(Palette.paperHi),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", tint = Palette.ink) }
        Cap(
            label, color = Palette.ink, style = Type.label.copy(fontSize = 13.sp, textAlign = TextAlign.Center),
            modifier = Modifier.weight(1f).clickable(enabled = onLabel != null) { onLabel?.invoke() }.padding(vertical = Space.md),
        )
        IconButton(onNext, enabled = canNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = if (canNext) Palette.ink else Palette.line)
        }
    }
}

/** ‹ Today › — step through days. Tapping the label jumps back to today. */
@Composable
fun DayBar(day: Long, onChange: (Long) -> Unit) =
    StepBar(dayLabel(day), { onChange(day - 1) }, { onChange(day + 1) }, canNext = day < today(),
        onLabel = if (day != today()) ({ onChange(today()) }) else null)

/** Hairline segmented control; the chosen segment is filled with ink. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().border(1.dp, Palette.ink.copy(alpha = 0.55f)).height(40.dp)) {
        options.forEachIndexed { i, o ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.ink.copy(alpha = 0.55f)))
            val on = i == selected
            Box(
                Modifier.weight(1f).fillMaxHeight().background(if (on) Palette.ink else Color.Transparent).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Cap(o, color = if (on) Palette.paper else Palette.ink) }
        }
    }
}

// ------------------------------------------------------------------ Meters

/**
 * Progress against a target range. Below the range is neutral (not yet), inside is good, above is red.
 * The halftone band on the track is the range itself.
 */
@Composable
fun RangeMeter(label: String, value: Double, min: Double, max: Double, unit: String, format: (Double) -> String) {
    val color = when { value > max -> Palette.red; value >= min -> Palette.good; else -> Palette.ink }
    val status = when {
        value > max -> "${format(value - max)} $unit over"
        value >= min -> "In range"
        else -> "${format(min - value)} $unit to go"
    }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Cap(label, Modifier.weight(1f))
            Cap(status, color = if (value > max) Palette.red else if (value >= min) Palette.good else Palette.ink3)
        }
        Spacer(Modifier.height(Space.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(format(value), style = Type.numLarge.copy(color = color))
            Text("  / ${format(min)}–${format(max)} ${unit.uppercase(Locale.ENGLISH)}", style = Type.numSmall, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(Space.sm))
        Track(value = value, bandFrom = min, bandTo = max, color = color)
    }
}

/** Progress toward a floor target (steps). */
@Composable
fun GoalMeter(label: String, value: Long, target: Long, format: (Long) -> String) {
    val reached = value >= target
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Cap(label, Modifier.weight(1f))
            Cap(if (reached) "Target reached" else "${format(target - value)} to go", color = if (reached) Palette.good else Palette.ink3)
        }
        Spacer(Modifier.height(Space.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(format(value), style = Type.numLarge.copy(color = if (reached) Palette.good else Palette.ink))
            Text("  / ${format(target)}", style = Type.numSmall, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(Space.sm))
        Track(value = value.toDouble(), bandFrom = target.toDouble(), bandTo = target.toDouble(), color = if (reached) Palette.good else Palette.ink)
    }
}

@Composable
private fun Track(value: Double, bandFrom: Double, bandTo: Double, color: Color) {
    val scale = maxOf(bandTo * 1.2, value * 1.05, 1.0)
    val dots = halftoneBrush(Palette.olive)
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val barH = 6.dp.toPx(); val top = (size.height - barH) / 2
        drawLine(Palette.line, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
        val x0 = (bandFrom / scale * size.width).toFloat()
        val x1 = (bandTo / scale * size.width).toFloat()
        if (x1 - x0 > 1f) drawRect(dots, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height))
        val w = (value / scale * size.width).toFloat().coerceIn(0f, size.width)
        if (w > 0f) drawRect(color, topLeft = Offset(0f, top), size = Size(w, barH))
        drawLine(Palette.ink, Offset(x0, 0f), Offset(x0, size.height), 1.dp.toPx())
        if (x1 - x0 > 1f) drawLine(Palette.ink, Offset(x1, 0f), Offset(x1, size.height), 1.dp.toPx())
    }
}

/** A labelled figure: caps label over a condensed number. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Palette.ink, sub: String? = null) = Column(modifier.padding(end = Space.sm)) {
    Cap(label, color = Palette.ink3)
    Text(value, style = Type.num.copy(color = valueColor, fontSize = 22.sp), maxLines = 1)
    if (sub != null) Text(sub, style = Type.caption, maxLines = 1)
}

// ------------------------------------------------------------------ Inputs

/** A number you can type or nudge with − / +. Keeps the text as typed until it parses. */
@Composable
fun StepperField(
    label: String, text: String, onText: (String) -> Unit, step: Double, suffix: String,
    modifier: Modifier = Modifier, decimals: Boolean = true, min: Double = 0.0,
) {
    fun nudge(d: Double) {
        val v = ((text.toDoubleOrNull() ?: 0.0) + d).coerceAtLeast(min)
        onText(app.logbook.core.num(v, 2))
    }
    Column(modifier) {
        Cap(label)
        Spacer(Modifier.height(Space.xs))
        Row(
            Modifier.border(1.dp, Palette.line).background(Palette.paperLo.copy(alpha = 0.6f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton({ nudge(-step) }) { Icon(Icons.Filled.Remove, "Less", tint = Palette.ink) }
            BasicTextField(
                value = text,
                onValueChange = { s -> if (s.length <= 7 && s.all { it.isDigit() || (decimals && it == '.') }) onText(s) },
                singleLine = true,
                textStyle = Type.numLarge.copy(textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Palette.red),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            if (suffix.isNotEmpty()) Cap(suffix, color = Palette.ink3)
            IconButton({ nudge(step) }) { Icon(Icons.Filled.Add, "More", tint = Palette.ink) }
        }
    }
}

/** Single-line text input: a drafting form line on lifted paper. */
@Composable
fun Field(value: String, onValue: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
          keyboard: KeyboardOptions = KeyboardOptions.Default, leading: ImageVector? = null) {
    TextField(
        value, onValue, modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, style = Type.body.copy(color = Palette.ink3)) },
        leadingIcon = leading?.let { { Icon(it, null, tint = Palette.ink2) } },
        singleLine = true, keyboardOptions = keyboard, textStyle = Type.body,
        shape = RoundedCornerShape(0.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Palette.paperHi, unfocusedContainerColor = Palette.paperHi,
            focusedIndicatorColor = Palette.ink, unfocusedIndicatorColor = Palette.line,
            cursorColor = Palette.red,
        ),
    )
}

// ------------------------------------------------------------------ Lists

/** A list row: title, secondary line, and a right-aligned value. */
@Composable
fun Row3(title: String, sub: String?, value: String?, valueSub: String? = null, onClick: (() -> Unit)? = null,
         titleStyle: TextStyle = Type.body, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = titleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!sub.isNullOrEmpty()) Text(sub, style = Type.numSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (value != null) Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = Space.md)) {
            Text(value, style = Type.num)
            if (valueSub != null) Text(valueSub, style = Type.numSmall)
        }
        trailing?.invoke()
    }
}

@Composable
fun Divider() = HorizontalDivider(color = Palette.lineSoft, thickness = 1.dp)

// ------------------------------------------------------------------ Bottom navigation

/**
 * The page bar: a dot pager (one dot per page, as on the reference print) above five caps labels
 * numbered 01–05. The current page is ink with a red square; swiping the pages moves it.
 */
@Composable
fun PlateNav(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Palette.paper).drawBehind {
            drawLine(Palette.line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
        }.navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            labels.indices.forEach { i ->
                Box(
                    Modifier.padding(horizontal = 3.dp).size(width = if (i == selected) 14.dp else 5.dp, height = 5.dp)
                        .clip(RoundedCornerShape(50)).background(if (i == selected) Palette.ink else Palette.ink.copy(alpha = 0.25f))
                )
            }
        }
        Row(Modifier.fillMaxWidth().height(56.dp)) {
            labels.forEachIndexed { i, l ->
                val on = i == selected
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (on) { Box(Modifier.size(6.dp).background(Palette.red)); Spacer(Modifier.width(4.dp)) }
                        Text(String.format(Locale.US, "%02d", i + 1), style = Type.caption.copy(color = if (on) Palette.ink else Palette.ink3))
                    }
                    Cap(l, color = if (on) Palette.ink else Palette.ink3, style = Type.label.copy(fontSize = 10.sp))
                }
            }
        }
    }
}

/** The `+` registration mark. */
@Composable
fun Crosshair(modifier: Modifier = Modifier, color: Color = Palette.ink) = Canvas(modifier) {
    val s = 1.dp.toPx()
    drawLine(color, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), s)
    drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), s)
}

/** Converts dp to px in composition, for canvases that need fixed sizes. */
@Composable
fun Dp.px(): Float = with(LocalDensity.current) { this@px.toPx() }
