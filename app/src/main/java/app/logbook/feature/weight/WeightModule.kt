package app.logbook.feature.weight

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import app.logbook.Graph
import app.logbook.PAGE_COUNT
import app.logbook.core.*
import app.logbook.design.*
import app.logbook.feature.workout.dayMeta
import app.logbook.pageNumber
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal object WeightState { val day = mutableLongStateOf(today()) }

/** "+0.4 kg" / "−1.2 kg" / "±0 kg". */
fun deltaLabel(d: Double): String = when {
    kotlin.math.abs(d) < 0.05 -> "±0 kg"
    d > 0 -> "+${num(d)} kg"
    else -> "−${num(-d)} kg"
}

object WeightModule : TrackerModule {
    override val route = "weight"
    override val label = "Weight"
    override val title = "Body weight"

    @Composable override fun Screen(nav: NavController) = WeightScreen()

    @Composable override fun ReportSection(period: Period, index: String, onOpen: () -> Unit) = WeightReport(period, onOpen)

    override fun activeDays(from: Long, to: Long): Flow<Set<Long>> =
        Graph.db.weight().range(from, to).map { l -> l.map { it.day }.toSet() }

    override suspend fun export() = listOf(
        CsvTable("weight.csv", listOf("date", "weight_kg"), Graph.db.weight().all().map { listOf(it.day.asDate(), num(it.kg, 2)) })
    )
}

private enum class Window(val label: String, val days: Long) { M1("1M", 30), M3("3M", 91), Y1("1Y", 365), All("All", 36500) }

@Composable
private fun WeightScreen() {
    var day by WeightState.day
    val all by remember { Graph.db.weight().allDesc() }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var window by rememberSaveable { mutableStateOf(Window.M3) }
    val list = all.orEmpty()
    val onDay = list.firstOrNull { it.day == day }
    val latest = list.firstOrNull()

    // Pre-fill with that day's weigh-in, else the latest one before it.
    var text by rememberSaveable(day) { mutableStateOf("") }
    LaunchedEffect(day, all != null) {
        if (text.isEmpty() && all != null) text = num((onDay ?: list.firstOrNull { it.day < day } ?: latest)?.kg ?: 70.0, 2)
    }

    fun changeOver(days: Int): Double? {
        val l = latest ?: return null
        val then = list.firstOrNull { it.day <= l.day - days } ?: return null
        return l.kg - then.kg
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            PageHeader(pageNumber(WeightModule.route), PAGE_COUNT, WeightModule.title,
                data = latest?.let { "Last weigh-in · ${dayLabel(it.day)} · ${list.size} total" } ?: "No weigh-ins yet",
                meta = dayMeta(today()))
        }
        // Headline: the latest weight, and where it's heading
        item {
            Panel {
                Cap("Current")
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(latest?.let { num(it.kg) } ?: "–", style = Type.display)
                    Text("  KG", style = Type.label.copy(color = Palette.ink), modifier = Modifier.padding(bottom = 9.dp))
                }
                Spacer(Modifier.height(Space.sm))
                Row {
                    listOf("7 days" to 7, "30 days" to 30, "90 days" to 90).forEach { (l, d) ->
                        val c = changeOver(d)
                        Stat(l, c?.let(::deltaLabel) ?: "–", Modifier.weight(1f))
                    }
                }
            }
        }
        // Log
        item { SectionLabel("Weigh in") }
        item { DayBar(day) { day = it } }
        item {
            Panel {
                StepperField("Weight", text, { text = it }, step = 0.1, suffix = "kg")
                Spacer(Modifier.height(Space.md))
                val kg = text.toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
                PrimaryButton(if (onDay == null) "Save weight" else "Update weight", {
                    if (kg != null) scope.launch { Graph.db.weight().upsert(BodyWeight(day, kg, System.currentTimeMillis())) }
                }, Modifier.fillMaxWidth(), enabled = kg != null && kg != onDay?.kg)
                if (onDay != null) LinkButton("Delete this weigh-in", { scope.launch { Graph.db.weight().delete(onDay) } },
                    color = Palette.red, modifier = Modifier.fillMaxWidth())
                Text("Weigh at the same time each day, ideally after waking. One entry per day; saving again replaces it.",
                    style = Type.caption, modifier = Modifier.padding(top = Space.sm))
            }
        }
        // Trend
        if (list.size >= 2) {
            item { SectionLabel("Trend") }
            item {
                val to = today(); val from = maxOf(to - window.days + 1, list.last().day)
                val pts = list.filter { it.day >= from }.reversed().map { it.day to it.kg }
                Panel {
                    Segmented(Window.entries.map { it.label }, window.ordinal, { window = Window.entries[it] })
                    Spacer(Modifier.height(Space.md))
                    if (pts.size < 2) Note("Not enough weigh-ins in this window.")
                    else {
                        WeightChart(pts, from, to)
                        AxisLabels(dayLabel(from), "Today")
                        Text("Dots are weigh-ins · the line is the 7-day average", style = Type.caption, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
        // History
        if (list.isNotEmpty()) {
            item { SectionLabel("History", index = "${list.size}") }
            items(list.take(60), key = { it.day }) { w ->
                val prev = list.firstOrNull { it.day < w.day }
                Row3(dayLabel(w.day), null, "${num(w.kg)} kg", prev?.let { deltaLabel(w.kg - it.kg) },
                    onClick = { day = w.day; text = num(w.kg, 2) })
                Divider()
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
    }
}

@Composable
private fun WeightReport(period: Period, onOpen: () -> Unit) {
    val rows by remember(period) { Graph.db.weight().range(period.from, period.to) }.collectAsStateWithLifecycle(null)
    val before by remember(period) { Graph.db.weight().latestOnOrBefore(period.from - 1) }.collectAsStateWithLifecycle(null)
    val r = rows ?: return Panel { Text(" ", style = Type.numLarge) }
    Panel(onClick = onOpen) {
        if (period.span == Span.Day) {
            val w = r.firstOrNull()
            Row(verticalAlignment = Alignment.Bottom) {
                Text(w?.let { num(it.kg) } ?: before?.let { num(it.kg) } ?: "–", style = Type.numLarge.copy(color = if (w == null) Palette.ink3 else Palette.ink))
                Text("  KG", style = Type.label, modifier = Modifier.padding(bottom = 6.dp))
                Spacer(Modifier.weight(1f))
                if (w != null && before != null) Cap("${deltaLabel(w.kg - before!!.kg)} since ${dayLabel(before!!.day)}", color = Palette.ink2)
            }
            Text(if (w != null) "Weighed in" else if (before != null) "Not weighed · last ${dayLabel(before!!.day)}" else "No weigh-ins yet",
                style = Type.numSmall)
        } else if (r.isEmpty()) {
            Text("No weigh-ins", style = Type.num.copy(color = Palette.ink2))
            Text(before?.let { "Last: ${num(it.kg)} kg on ${dayLabel(it.day)}" } ?: "Log one on the Weight page.", style = Type.numSmall)
        } else {
            val first = r.first(); val last = r.last()
            val change = last.kg - (before?.kg ?: first.kg)
            Row {
                Stat("Latest", "${num(last.kg)} kg", Modifier.weight(1f))
                Stat("Change", deltaLabel(change), Modifier.weight(1f), sub = if (before != null) "vs before period" else "within period")
                Stat("Range", "${num(r.minOf { it.kg })}–${num(r.maxOf { it.kg })}", Modifier.weight(1f), sub = "${r.size} weigh-ins")
            }
            if (r.size >= 2) {
                Spacer(Modifier.height(Space.md))
                // Scale to the weigh-ins themselves, so a few recent ones aren't squeezed into a year-wide axis.
                WeightChart(r.map { it.day to it.kg }, first.day, last.day)
                AxisLabels(dayLabel(first.day), dayLabel(last.day))
            }
        }
    }
}
