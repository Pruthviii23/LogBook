package app.logbook.feature.steps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.logbook.Graph
import app.logbook.core.*
import app.logbook.design.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import app.logbook.PAGE_COUNT
import app.logbook.pageNumber
import app.logbook.feature.workout.dayMeta

object StepsModule : TrackerModule {
    override val route = "steps"
    override val label = "Steps"
    override val title = "Daily steps"

    @Composable override fun Screen(nav: NavController) = StepsScreen()

    @Composable override fun ReportSection(period: Period, index: String, onOpen: () -> Unit) = StepsReport(period, onOpen)

    /** A steps day counts toward the streak only when it reaches the target. */
    override fun activeDays(from: Long, to: Long): Flow<Set<Long>> =
        combine(Graph.db.steps().range(from, to), Graph.db.prefs().targets()) { rows, t -> rows.filter { it.steps >= t.steps }.map { it.day }.toSet() }

    override suspend fun export() = listOf(
        CsvTable("steps.csv", listOf("date", "steps", "source"), Graph.db.steps().all().map { listOf(it.day.asDate(), it.steps, it.source) })
    )
}

/** What to show when steps can't be read yet. Explains the state and offers the one action that fixes it. */
@Composable
fun AccessNotice(access: StepsAccess, compact: Boolean = false) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        Graph.scope.launch { Graph.steps.refresh() }
    }
    Cap("Steps")
    Spacer(Modifier.height(Space.xs))
    when (access) {
        StepsAccess.Checking -> Text(" ", style = Type.numLarge)
        StepsAccess.Unavailable -> Note("Health Connect isn't available on this phone. Update Android or Google Play system updates, then reopen the app.")
        StepsAccess.NeedsPermission -> {
            Note(if (compact) "Allow step access to see your daily steps." else
                "Your phone counts steps through Health Connect. Allow this app to read your daily step total. It only reads steps, and nothing leaves your phone.")
            Spacer(Modifier.height(Space.md))
            PrimaryButton("Allow step access", { launcher.launch(setOf(Graph.steps.permission)) }, Modifier.fillMaxWidth())
            if (!compact) {
                Spacer(Modifier.height(Space.sm))
                QuietButton("Open Health Connect", { runCatching { context.startActivity(Graph.steps.manageIntent()) } }, Modifier.fillMaxWidth())
                Text("If the Allow button does nothing, Android has stopped asking. Turn steps on for Logbook in Health Connect instead.",
                    style = Type.caption, modifier = Modifier.padding(top = Space.sm))
            }
        }
        StepsAccess.Granted -> {}
    }
}

@Composable
private fun StepsScreen() {
    val access by Graph.steps.access.collectAsStateWithLifecycle()
    val error by Graph.steps.lastError.collectAsStateWithLifecycle()
    val end = today(); val start = end - 29
    val rows by remember { Graph.db.steps().range(start, end) }.collectAsStateWithLifecycle(emptyList())
    val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
    val byDay = rows.associate { it.day to it.steps }
    val todaySteps = byDay[end]
    fun avg(days: Int): String { val v = (end - days + 1..end).mapNotNull { byDay[it] }; return if (v.isEmpty()) "–" else steps(v.sum() / v.size) }
    val hit = (start..end).count { (byDay[it] ?: 0) >= t.steps }
    val recorded = (start..end).count { byDay.containsKey(it) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            PageHeader(pageNumber(StepsModule.route), PAGE_COUNT, StepsModule.title,
                data = "From Health Connect · target ${steps(t.steps)}", meta = dayMeta(today()))
        }
        if (access != StepsAccess.Granted) item { Panel { AccessNotice(access) } }
        if (access == StepsAccess.Granted || todaySteps != null) item { Panel { GoalMeter("Today", todaySteps ?: 0, t.steps, ::steps) } }
        error?.let { e -> item { Panel { Note(e) } } }
        item {
            Panel {
                Cap("Last 30 days")
                Spacer(Modifier.height(Space.md))
                Bars((start..end).map { byDay[it]?.toDouble() }, line = t.steps.toDouble(), highlight = (end - start).toInt(),
                    color = { if (it >= t.steps) Palette.good else Palette.ink })
                AxisLabels(dayLabel(start), "Today")
                Spacer(Modifier.height(Space.lg))
                Row {
                    Stat("7-day avg", avg(7), Modifier.weight(1f))
                    Stat("30-day avg", avg(30), Modifier.weight(1f))
                    Stat("Target hit", if (recorded == 0) "–" else "$hit of $recorded days", Modifier.weight(1f))
                }
            }
        }
        item {
            Text("Days with no data are blank, not zero. Averages only count days that have a step total.",
                style = Type.caption, modifier = Modifier.padding(top = Space.sm, bottom = Space.xl))
        }
    }
}

@Composable
private fun StepsReport(period: Period, onOpen: () -> Unit) {
    val access by Graph.steps.access.collectAsStateWithLifecycle()
    val rows by remember(period) { Graph.db.steps().range(period.from, period.to) }.collectAsStateWithLifecycle(null)
    val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
    val r = rows ?: return Panel { Text(" ", style = Type.numLarge) }
    Panel(onClick = onOpen) {
        if (period.span == Span.Day) {
            if (access == StepsAccess.Granted || r.isNotEmpty()) GoalMeter("Steps", r.firstOrNull()?.steps ?: 0, t.steps, ::steps)
            else AccessNotice(access, compact = true)
        } else {
            val byDay = r.associate { it.day to it.steps.toDouble() }
            val hit = r.count { it.steps >= t.steps }
            Row {
                Stat("Total", if (r.isEmpty()) "–" else steps(r.sumOf { it.steps }), Modifier.weight(1f))
                Stat("Daily avg", if (r.isEmpty()) "–" else steps(r.sumOf { it.steps } / r.size), Modifier.weight(1f),
                    valueColor = if (r.isNotEmpty() && r.sumOf { it.steps } / r.size >= t.steps) Palette.good else Palette.ink)
                Stat("Target hit", if (r.isEmpty()) "–" else "$hit / ${r.size}", Modifier.weight(1f), sub = "recorded days")
            }
            Spacer(Modifier.height(Space.md))
            Bars(period.bucketValues(byDay, Agg.Avg), line = t.steps.toDouble(), highlight = period.todayBucket(),
                color = { if (it >= t.steps) Palette.good else Palette.ink })
            val (a, m, b) = period.axis(); AxisLabels(a, b, m)
            Text(if (period.span == Span.Year) "Average steps per day, by month · dashes are your target" else "Steps per day · dashes are your target",
                style = Type.caption, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
