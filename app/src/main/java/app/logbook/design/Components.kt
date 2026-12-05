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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.logbook.core.dayLabel
import app.logbook.core.today

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Radius.card)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(Space.lg),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Type.label, modifier = modifier.padding(top = Space.lg, bottom = Space.sm))

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Type.body.copy(color = Palette.text2), modifier = modifier)

@Composable
fun Tag(text: String, color: Color = Palette.accent) =
    Text(
        text, style = Type.caption.copy(color = color),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(Radius.bar)).padding(horizontal = 6.dp, vertical = 1.dp),
    )

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) =
    Button(
        onClick, modifier.heightIn(min = Space.touch), enabled = enabled, shape = RoundedCornerShape(Radius.control),
        colors = ButtonDefaults.buttonColors(containerColor = Palette.accent, contentColor = Palette.onAccent,
            disabledContainerColor = Palette.raised, disabledContentColor = Palette.text3),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(Space.sm)) }
        Text(text, style = Type.heading.copy(color = Color.Unspecified))
    }

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.text, icon: ImageVector? = null) =
    OutlinedButton(
        onClick, modifier.heightIn(min = Space.touch), shape = RoundedCornerShape(Radius.control),
        border = androidx.compose.foundation.BorderStroke(1.dp, Palette.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(Space.sm)) }
        Text(text, style = Type.body.copy(color = Color.Unspecified))
    }

/** Page header: title on the left, optional actions on the right. */
@Composable
fun Header(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = Space.lg, bottom = Space.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = Type.label)
        }
        actions()
    }
}

/** ‹ Today › — step through days. Tapping the label jumps back to today. */
@Composable
fun DayBar(day: Long, onChange: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.control)).background(Palette.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton({ onChange(day - 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day", tint = Palette.text2) }
        Text(
            dayLabel(day), style = Type.heading, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).clickable(enabled = day != today()) { onChange(today()) }.padding(vertical = Space.md),
        )
        val canNext = day < today()
        IconButton({ onChange(day + 1) }, enabled = canNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day", tint = if (canNext) Palette.text2 else Palette.line)
        }
    }
}

/**
 * Progress against a target range. Below the range is neutral (not yet), inside is good, above is warn.
 * The shaded band on the track is the range itself.
 */
@Composable
fun RangeMeter(label: String, value: Double, min: Double, max: Double, unit: String, format: (Double) -> String) {
    val color = when { value > max -> Palette.warn; value >= min -> Palette.good; else -> Palette.text }
    val status = when {
        value > max -> "${format(value - max)} $unit over"
        value >= min -> "In range"
        else -> "${format(min - value)} $unit to go"
    }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = Type.label, modifier = Modifier.weight(1f))
            Text(status, style = Type.numSmall.copy(color = if (value > max) Palette.warn else Palette.text2))
        }
        Spacer(Modifier.height(Space.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(format(value), style = Type.numLarge.copy(color = color))
            Text("  / ${format(min)}–${format(max)} $unit", style = Type.numSmall, modifier = Modifier.padding(bottom = 3.dp))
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
            Text(label, style = Type.label, modifier = Modifier.weight(1f))
            Text(if (reached) "Target reached" else "${format(target - value)} to go", style = Type.numSmall)
        }
        Spacer(Modifier.height(Space.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(format(value), style = Type.numLarge.copy(color = if (reached) Palette.good else Palette.text))
            Text("  / ${format(target)}", style = Type.numSmall, modifier = Modifier.padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(Space.sm))
        Track(value = value.toDouble(), bandFrom = target.toDouble(), bandTo = target.toDouble(), color = if (reached) Palette.good else Palette.text)
    }
}

@Composable
private fun Track(value: Double, bandFrom: Double, bandTo: Double, color: Color) {
    val scale = maxOf(bandTo * 1.2, value * 1.05, 1.0)
    Canvas(Modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(Palette.raised, cornerRadius = r)
        val x0 = (bandFrom / scale * size.width).toFloat()
        val x1 = (bandTo / scale * size.width).toFloat()
        if (x1 - x0 > 1f) drawRect(Palette.line, topLeft = Offset(x0, 0f), size = Size(x1 - x0, size.height))
        val w = (value / scale * size.width).toFloat().coerceIn(0f, size.width)
        if (w > 0f) drawRoundRect(color, size = Size(maxOf(w, size.height), size.height), cornerRadius = r)
        drawRect(Palette.text2, topLeft = Offset(x0 - 1f, -2f), size = Size(2f, size.height + 4f))
    }
}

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
        Text(label, style = Type.label)
        Spacer(Modifier.height(Space.xs))
        Row(
            Modifier.clip(RoundedCornerShape(Radius.control)).background(Palette.raised),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton({ nudge(-step) }) { Icon(Icons.Filled.Remove, "Less", tint = Palette.text2) }
            BasicTextField(
                value = text,
                onValueChange = { s -> if (s.length <= 7 && s.all { it.isDigit() || (decimals && it == '.') }) onText(s) },
                singleLine = true,
                textStyle = Type.numLarge.copy(textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Palette.accent),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Text(suffix, style = Type.numSmall)
            IconButton({ nudge(step) }) { Icon(Icons.Filled.Add, "More", tint = Palette.text2) }
        }
    }
}

/** Single-line search / text input in the app's style. */
@Composable
fun Field(value: String, onValue: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
          keyboard: KeyboardOptions = KeyboardOptions.Default, leading: ImageVector? = null) {
    TextField(
        value, onValue, modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, style = Type.body.copy(color = Palette.text3)) },
        leadingIcon = leading?.let { { Icon(it, null, tint = Palette.text3) } },
        singleLine = true, keyboardOptions = keyboard, textStyle = Type.body,
        shape = RoundedCornerShape(Radius.control),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Palette.surface, unfocusedContainerColor = Palette.surface,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Palette.accent,
        ),
    )
}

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
fun Divider() = HorizontalDivider(color = Palette.line, thickness = 1.dp)
