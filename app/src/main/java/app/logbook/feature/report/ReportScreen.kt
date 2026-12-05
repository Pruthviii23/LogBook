package app.logbook.feature.report

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.logbook.LocalOpenPage
import app.logbook.PAGE_COUNT
import app.logbook.REPORT
import app.logbook.core.*
import app.logbook.design.*
import app.logbook.modules
import app.logbook.pageNumber
import kotlinx.coroutines.flow.combine

/** Which report is showing. Kept while the app runs, reset to today's daily report on start. */
internal object ReportState {
    val span = mutableStateOf(Span.Day)
    val anchor = mutableLongStateOf(today())
}

@Composable
fun ReportScreen(nav: NavController) {
    var span by ReportState.span
    var anchor by ReportState.anchor
    val period = Period.of(span, anchor)
    val open = LocalOpenPage.current

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            PageHeader(
                pageNumber(REPORT), PAGE_COUNT, "${span.adjective} report",
                data = if (span == Span.Day) longDayLabel(period.from) else "${period.elapsedDays} of ${period.to - period.from + 1} days so far",
                meta = period.meta, sun = true,
            ) {
                IconButton({ nav.navigate("settings") }) { Icon(Icons.Outlined.Settings, "Settings", tint = Palette.ink) }
            }
        }
        item { Segmented(Span.entries.map { it.label }, span.ordinal, { span = Span.entries[it] }) }
        item {
            StepBar(period.label, { anchor = period.shift(-1).from }, { anchor = period.shift(1).from },
                canNext = period.to < today(), onLabel = if (period.isCurrent) null else ({ anchor = today() }))
        }
        item { StreakPanel() }
        modules.forEachIndexed { i, m ->
            val idx = "A%02d".format(i + 1)
            item(key = m.route) {
                Column {
                    SectionLabel(m.title, index = idx)
                    Spacer(Modifier.height(Space.xs))
                    m.ReportSection(period, idx) { open(m.route) }
                }
            }
        }
        item { Colophon(period.from) }
    }
}

/** The GitHub-style grid: one square per day, darker the more trackers you kept up that day. */
@Composable
private fun StreakPanel() {
    val t = today()
    val from = t - 3 * 366   // enough history for "longest streak"
    val active by remember(t) {
        combine(modules.map { it.activeDays(from, t) }) { sets -> sets.toList() }
    }.collectAsStateWithLifecycle(null)
    val levels = remember(active) {
        val m = HashMap<Long, Int>()
        active?.forEach { s -> s.forEach { d -> m[d] = (m[d] ?: 0) + 1 } }
        m
    }
    val (cur, best) = remember(levels) { streaks(levels.keys, t) }
    val last30 = (t - 29..t).count { (levels[it] ?: 0) > 0 }

    Panel {
        Row {
            Stat("Streak", if (active == null) "–" else "$cur ${if (cur == 1) "day" else "days"}", Modifier.weight(1f),
                valueColor = if (cur > 0) Palette.red else Palette.ink)
            Stat("Longest", if (active == null) "–" else "$best days", Modifier.weight(1f))
            Stat("Last 30 d", if (active == null) "–" else "$last30 / 30", Modifier.weight(1f))
        }
        Spacer(Modifier.height(Space.md))
        StreakGrid({ levels[it] ?: 0 }, t)
        Spacer(Modifier.height(Space.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Shade = trackers done", style = Type.caption, modifier = Modifier.weight(1f))
            LegendRow()
        }
    }
}

/** The small print at the foot of the plate: a barcode, a caps colophon and the palette swatches. */
@Composable
private fun Colophon(seed: Long) {
    Row(Modifier.fillMaxWidth().padding(top = Space.lg, bottom = Space.xl), verticalAlignment = Alignment.Bottom) {
        Column {
            Barcode(seed, Modifier.width(84.dp).height(16.dp))
            Spacer(Modifier.height(Space.sm))
            listOf("Logbook", "Training · Food", "Weight · Steps", "Personal record").forEach { Cap(it, color = Palette.ink, style = Type.caption) }
        }
        Spacer(Modifier.weight(1f))
        Swatches(listOf(Palette.sand, Palette.olive, Palette.oliveDeep, Palette.red), size = 16.dp)
    }
}
