package app.logbook.design

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.logbook.core.asDate
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.roundToInt

// ------------------------------------------------------------------ Paper texture

private val grainBitmap: ImageBitmap by lazy {
    val n = 128
    val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val r = java.util.Random(7)
    for (y in 0 until n) for (x in 0 until n) {
        val a = if (r.nextInt(5) == 0) r.nextInt(30) else r.nextInt(8)   // mostly faint, a few darker specks
        bmp.setPixel(x, y, android.graphics.Color.argb(a, 45, 42, 30))
    }
    bmp.asImageBitmap()
}

/** Print grain over everything drawn inside, like ink on uncoated stock. */
fun Modifier.grain(): Modifier = drawWithCache {
    val brush = ShaderBrush(ImageShader(grainBitmap, TileMode.Repeated, TileMode.Repeated))
    onDrawWithContent { drawContent(); drawRect(brush) }
}

/** A tiled halftone dot pattern, for target bands and zones. */
@Composable
fun halftoneBrush(color: Color, cell: Dp = 5.dp, dot: Dp = 1.1.dp): Brush {
    val d = LocalDensity.current
    return remember(color, d.density) {
        val c = with(d) { cell.toPx() }.roundToInt().coerceAtLeast(3)
        val bmp = Bitmap.createBitmap(c, c, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bmp).drawCircle(c / 2f, c / 2f, with(d) { dot.toPx() },
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toArgb() })
        ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

// ------------------------------------------------------------------ Detail layer

/** A decorative barcode, stable for a given seed. */
@Composable
fun Barcode(seed: Long, modifier: Modifier = Modifier) = Canvas(modifier) {
    val r = java.util.Random(seed)
    val unit = 1.2.dp.toPx()
    var x = 0f
    while (x < size.width) {
        val w = unit * (1 + r.nextInt(3))
        if (r.nextBoolean()) drawRect(Palette.ink, Offset(x, 0f), Size(w, size.height))
        x += w + unit
    }
}

/** A row of flat colour squares, as in the reference's palette strip. */
@Composable
fun Swatches(colors: List<Color>, modifier: Modifier = Modifier, size: Dp = 12.dp, gap: Dp = 3.dp) =
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap)) { colors.forEach { Box(Modifier.size(size).background(it)) } }

// ------------------------------------------------------------------ Charts

/**
 * One bar per bucket. `null` means no data (drawn as a tick, never as zero).
 * [bandFrom]..[bandTo] is drawn as a halftone zone; [line] as a dashed target line.
 */
@Composable
fun Bars(
    values: List<Double?>, modifier: Modifier = Modifier, bandFrom: Double? = null, bandTo: Double? = null, line: Double? = null,
    color: (Double) -> Color = { Palette.ink }, highlight: Int? = null,
) {
    val dots = halftoneBrush(Palette.olive)
    val top = maxOf(values.maxOf { it ?: 0.0 } * 1.08, (bandTo ?: 0.0) * 1.15, (line ?: 0.0) * 1.15, 1.0)
    Canvas(modifier.fillMaxWidth().height(96.dp)) {
        val n = values.size.coerceAtLeast(1)
        val gap = if (n > 20) 1.5.dp.toPx() else 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        fun y(v: Double) = (size.height - v / top * size.height).toFloat()
        if (bandFrom != null && bandTo != null) drawRect(dots, Offset(0f, y(bandTo)), Size(size.width, y(bandFrom) - y(bandTo)))
        drawLine(Palette.ink, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        values.forEachIndexed { i, v ->
            val x = i * (w + gap)
            if (v == null) {
                drawLine(Palette.line, Offset(x + w / 2, size.height - 3.dp.toPx()), Offset(x + w / 2, size.height), 1.dp.toPx())
            } else {
                val h = (size.height - y(v)).coerceAtLeast(1.5f)
                drawRect(color(v), Offset(x, size.height - h), Size(w, h))
            }
            if (i == highlight) drawRect(Palette.red, Offset(x, size.height + 2.dp.toPx()), Size(w, 2.dp.toPx()))
        }
        if (line != null) drawLine(Palette.ink, Offset(0f, y(line)), Offset(size.width, y(line)), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
    }
}

/** Axis captions under a chart: first, last and optionally a middle label. */
@Composable
fun AxisLabels(start: String, end: String, mid: String? = null) =
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Cap(start, color = Palette.ink3, style = Type.caption)
        Spacer(Modifier.weight(1f))
        if (mid != null) { Cap(mid, color = Palette.ink3, style = Type.caption); Spacer(Modifier.weight(1f)) }
        Cap(end, color = Palette.ink3, style = Type.caption)
    }

/**
 * Body weight over time: each weigh-in is a small ink dot, the 7-day average a solid olive line.
 * x is the day, so gaps between weigh-ins stay visible.
 */
@Composable
fun WeightChart(points: List<Pair<Long, Double>>, from: Long, to: Long, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val avg = rollingAverage(points, 7)
    Canvas(modifier.fillMaxWidth().height(150.dp)) {
        if (points.isEmpty()) return@Canvas
        val lo = points.minOf { it.second }; val hi = points.maxOf { it.second }
        val pad = maxOf((hi - lo) * 0.15, 0.5)
        val vMin = lo - pad; val vMax = hi + pad
        val left = 34.dp.toPx()
        val w = size.width - left
        fun x(d: Long) = left + if (to == from) w / 2 else ((d - from).toFloat() / (to - from) * w)
        fun y(v: Double) = (size.height - (v - vMin) / (vMax - vMin) * size.height).toFloat()
        listOf(hi, lo).forEach { v ->
            drawLine(Palette.lineSoft, Offset(left, y(v)), Offset(size.width, y(v)), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx())))
            val t = measurer.measure(app.logbook.core.num(v), Type.caption)
            drawText(t, topLeft = Offset(0f, y(v) - t.size.height / 2f))
        }
        drawLine(Palette.ink, Offset(left, size.height), Offset(size.width, size.height), 1.dp.toPx())
        if (avg.size > 1) {
            val path = Path()
            avg.forEachIndexed { i, (d, v) -> if (i == 0) path.moveTo(x(d), y(v)) else path.lineTo(x(d), y(v)) }
            drawPath(path, Palette.good, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        points.forEach { (d, v) -> drawCircle(Palette.ink, 2.2.dp.toPx(), Offset(x(d), y(v))) }
        val (ld, lv) = points.last()
        drawCircle(Palette.red, 4.dp.toPx(), Offset(x(ld), y(lv)))
    }
}

/** Mean of the weigh-ins in the [days]-day window ending at each weigh-in. */
fun rollingAverage(points: List<Pair<Long, Double>>, days: Int): List<Pair<Long, Double>> =
    points.map { (d, _) ->
        val win = points.filter { it.first in (d - days + 1)..d }
        d to win.sumOf { it.second } / win.size
    }

// ------------------------------------------------------------------ Streak grid

/**
 * GitHub-style activity grid: one column per week (Mon at top), as many weeks as fit,
 * ending with this week. [level] is 0..4 per day; today is outlined in red.
 */
@Composable
fun StreakGrid(level: (Long) -> Int, today: Long, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cell = 11.dp; val gap = 3.dp; val labelW = 18.dp; val head = 14.dp
        val weeks = ((maxWidth - labelW + gap) / (cell + gap)).toInt().coerceIn(4, 53)
        val thisMonday = today - (today.asDate().dayOfWeek.value - 1)
        val firstMonday = thisMonday - (weeks - 1) * 7L
        Canvas(Modifier.fillMaxWidth().height(head + (cell + gap) * 7)) {
            val c = cell.toPx(); val g = gap.toPx(); val lw = labelW.toPx(); val h = head.toPx()
            listOf(0 to "M", 2 to "W", 4 to "F").forEach { (row, s) ->
                val t = measurer.measure(s, Type.caption)
                drawText(t, topLeft = Offset(0f, h + row * (c + g) + (c - t.size.height) / 2))
            }
            var lastMonth = -1
            var lastLabelX = -1000f
            for (wk in 0 until weeks) {
                val monday = firstMonday + wk * 7
                val x = lw + wk * (c + g)
                val m = monday.asDate().plusDays(6).monthValue
                if (m != lastMonth) {
                    if (x - lastLabelX > 3 * (c + g)) {
                        val name = monday.asDate().plusDays(6).month.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ENGLISH)
                        drawText(measurer.measure(name, Type.caption), topLeft = Offset(x, -2f))
                        lastLabelX = x
                    }
                    lastMonth = m
                }
                for (d in 0 until 7) {
                    val day = monday + d
                    if (day > today) continue
                    val o = Offset(x, h + d * (c + g))
                    drawRect(Palette.ramp[level(day).coerceIn(0, 4)], o, Size(c, c))
                    if (day == today) drawRect(Palette.red, o, Size(c, c), style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
}

/** Current and longest run of active days. Today not yet logged doesn't break the current run. */
fun streaks(active: Set<Long>, today: Long): Pair<Int, Int> {
    var cur = 0
    var d = if (today in active) today else today - 1
    while (d in active) { cur++; d-- }
    var best = 0; var run = 0; var prev = Long.MIN_VALUE
    active.sorted().forEach { day -> run = if (day == prev + 1) run + 1 else 1; best = maxOf(best, run); prev = day }
    return cur to best
}

@Composable
fun LegendRow() = Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
    Cap("Less", color = Palette.ink3, style = Type.caption)
    Spacer(Modifier.width(6.dp))
    Swatches(Palette.ramp, size = 10.dp, gap = 2.dp)
    Spacer(Modifier.width(6.dp))
    Cap("More", color = Palette.ink3, style = Type.caption)
}
