package app.logbook.feature.steps

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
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
import kotlinx.coroutines.launch

object StepsModule : TrackerModule {
    override val route = "steps"
    override val label = "Steps"
    override val icon = Icons.AutoMirrored.Filled.DirectionsWalk

    @Composable override fun Screen(nav: NavController) = StepsScreen()

    @Composable override fun TodayCard(onOpen: () -> Unit) {
        val access by Graph.steps.access.collectAsStateWithLifecycle()
        val day = today()
        val rows by remember { Graph.db.steps().range(day, day) }.collectAsStateWithLifecycle(emptyList())
        val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
        Panel(onClick = onOpen) {
            if (access == StepsAccess.Granted || rows.isNotEmpty()) GoalMeter("Steps", rows.firstOrNull()?.steps ?: 0, t.steps, ::steps)
            else AccessNotice(access, compact = true)
        }
    }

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
    Text("Steps", style = Type.label)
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        item { Header("Steps", "From Health Connect") }
        if (access != StepsAccess.Granted) item { Panel { AccessNotice(access) } }
        if (access == StepsAccess.Granted || todaySteps != null) item { Panel { GoalMeter("Today", todaySteps ?: 0, t.steps, ::steps) } }
        error?.let { e -> item { Panel { Note(e) } } }
        item {
            Panel {
                Text("Last 30 days", style = Type.label)
                Spacer(Modifier.height(Space.md))
                StepBars(start, end, byDay, t.steps)
                Row(Modifier.fillMaxWidth().padding(top = Space.xs)) {
                    Text(dayLabel(start), style = Type.caption, modifier = Modifier.weight(1f))
                    Text("Today", style = Type.caption)
                }
                Spacer(Modifier.height(Space.lg))
                Row {
                    Stat("7-day average", avg(7), Modifier.weight(1f))
                    Stat("30-day average", avg(30), Modifier.weight(1f))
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
private fun Stat(label: String, value: String, modifier: Modifier) = Column(modifier) {
    Text(label, style = Type.caption)
    Text(value, style = Type.num)
}

/** One bar per day. Bars that reach the target are green; the dashed line is the target. */
@Composable
private fun StepBars(start: Long, end: Long, byDay: Map<Long, Long>, target: Long) {
    val maxV = maxOf(target * 1.25, (byDay.values.maxOrNull() ?: 0L) * 1.05).toFloat()
    val n = (end - start + 1).toInt()
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        for (i in 0 until n) {
            val v = byDay[start + i] ?: continue
            val h = (v / maxV * size.height).coerceAtLeast(2f)
            drawRect(if (v >= target) Palette.good else Palette.text3,
                topLeft = Offset(i * (w + gap), size.height - h), size = Size(w, h))
        }
        val y = size.height - target / maxV * size.height
        drawLine(Palette.text2, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
    }
}
