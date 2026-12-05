package app.logbook.feature.workout

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.logbook.Graph
import app.logbook.core.*
import app.logbook.design.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import app.logbook.PAGE_COUNT
import app.logbook.pageNumber
import java.time.Instant
import java.time.ZoneId

/** The day the Train tab is showing. Shared by its screens; resets to today on app start. */
internal object TrainState { val day = mutableLongStateOf(today()) }

val MUSCLE_GROUPS = listOf("Chest", "Back", "Shoulders", "Arms", "Legs", "Core", "Other")

fun setText(w: Double, reps: Int) = "${num(w, 2)} × $reps"

object WorkoutModule : TrackerModule {
    override val route = "train"
    override val label = "Train"
    override val title = "Training log"

    @Composable override fun Screen(nav: NavController) = TrainDayScreen(nav)

    override fun NavGraphBuilder.subRoutes(nav: NavController) {
        composable("train/pick") { ExercisePickerScreen(nav) }
        composable("train/ex/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            ExerciseScreen(nav, it.arguments!!.getLong("id"))
        }
    }

    @Composable override fun ReportSection(period: Period, index: String, onOpen: () -> Unit) =
        TrainReport(period, onOpen)

    override fun activeDays(from: Long, to: Long): Flow<Set<Long>> =
        Graph.db.workouts().days(from, to).map { it.toSet() }

    override suspend fun export(): List<CsvTable> {
        val zone = ZoneId.systemDefault()
        val sets = Graph.db.workouts().allSets()
        return listOf(
            CsvTable(
                "workout_sets.csv", listOf("date", "exercise", "group", "weight_kg", "reps", "logged_at"),
                sets.map { listOf(it.set.day.asDate(), it.exerciseName, it.muscleGroup, num(it.set.weightKg, 2), it.set.reps,
                    Instant.ofEpochMilli(it.set.createdAt).atZone(zone).toLocalDateTime().withSecond(0).withNano(0)) },
            ),
            CsvTable("exercises.csv", listOf("name", "group"),
                Graph.db.workouts().allExercises().map { listOf(it.name, it.muscleGroup) }),
        )
    }
}

// ------------------------------------------------------------------ Train tab: one day's session

@Composable
private fun TrainDayScreen(nav: NavController) {
    var day by TrainState.day
    val sets by remember(day) { Graph.db.workouts().setsForDay(day) }.collectAsStateWithLifecycle(null)
    val byExercise = sets.orEmpty().groupBy { it.set.exerciseId }.values.toList()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            val total = sets.orEmpty().size
            PageHeader(pageNumber(WorkoutModule.route), PAGE_COUNT, WorkoutModule.title,
                data = if (total == 0) "No sets yet" else "$total sets · ${byExercise.size} exercise${if (byExercise.size == 1) "" else "s"} · ${volumeLabel(sets.orEmpty().sumOf { it.set.weightKg * it.set.reps })}",
                meta = dayMeta(day))
        }
        item { DayBar(day) { day = it } }
        if (sets != null && byExercise.isEmpty()) item {
            Panel { Note(if (day == today()) "Nothing logged yet today. Add your first exercise below." else "No training logged on this day.") }
        }
        items(byExercise, key = { it.first().set.exerciseId }) { rows ->
            val first = rows.first()
            Panel(onClick = { nav.navigate("train/ex/${first.set.exerciseId}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(first.exerciseName.uppercase(), style = Type.num.copy(fontSize = 21.sp), modifier = Modifier.weight(1f))
                    Cap(first.muscleGroup, color = Palette.ink3)
                }
                Spacer(Modifier.height(Space.xs))
                Text(rows.joinToString("   ") { setText(it.set.weightKg, it.set.reps) }, style = Type.numSmall)
            }
        }
        item {
            Spacer(Modifier.height(Space.sm))
            PrimaryButton("Add exercise", { nav.navigate("train/pick") }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            Spacer(Modifier.height(Space.xl))
        }
    }
}

// ------------------------------------------------------------------ Pick (or create) an exercise

@Composable
private fun ExercisePickerScreen(nav: NavController) {
    val all by remember { Graph.db.workouts().exercisesByRecent() }.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var creating by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val q = query.trim()
    val shown = if (q.isEmpty()) all else all.filter { it.exercise.name.contains(q, ignoreCase = true) || it.exercise.muscleGroup.equals(q, true) }
    val exact = all.any { it.exercise.name.equals(q, ignoreCase = true) }

    fun open(id: Long) = nav.navigate("train/ex/$id") { popUpTo("train/pick") { inclusive = true } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm)) {
        item { Header("Add exercise", "Most recent first") }
        item { Field(query, { query = it }, "Search or type a new name", leading = Icons.Filled.Search); Spacer(Modifier.height(Space.sm)) }
        if (q.isNotEmpty() && !exact) item {
            Row3("Create “$q”", "New exercise", null, onClick = { creating = q }, titleStyle = Type.body.copy(color = Palette.accent))
            Divider()
        }
        items(shown, key = { it.exercise.id }) { u ->
            Row3(
                u.exercise.name,
                listOf(u.exercise.muscleGroup.ifEmpty { null }, u.lastDay?.let { "last ${dayLabel(it)}" } ?: "not done yet")
                    .filterNotNull().joinToString(" · "),
                null, onClick = { open(u.exercise.id) },
            )
            Divider()
        }
        if (q.isEmpty() && all.isEmpty()) item { Note("No exercises yet. Type a name above to create one.", Modifier.padding(top = Space.lg)) }
    }

    creating?.let { name ->
        AlertDialog(
            onDismissRequest = { creating = null },
            title = { Text("Which muscle group is “$name”?", style = Type.heading) },
            text = {
                Column {
                    MUSCLE_GROUPS.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            row.forEach { g ->
                                FilterChip(false, onClick = {
                                    scope.launch {
                                        val id = Graph.db.workouts().insertExercise(Exercise(name = name, muscleGroup = g))
                                        val real = if (id > 0) id else Graph.db.workouts().exerciseByName(name)!!.id
                                        creating = null; open(real)
                                    }
                                }, label = { Text(g) })
                            }
                        }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ creating = null }) { Text("Cancel") } },
            containerColor = Palette.paperHi, shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.control),
        )
    }
}

// ------------------------------------------------------------------ One exercise: log sets against last time

@Composable
private fun ExerciseScreen(nav: NavController, exerciseId: Long) {
    val day by TrainState.day
    val ex by remember { Graph.db.workouts().exercise(exerciseId) }.collectAsStateWithLifecycle(null)
    val all by remember { Graph.db.workouts().setsForExercise(exerciseId) }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val history = all ?: return

    val now = history.filter { it.day == day }.sortedWith(compareBy({ it.createdAt }, { it.id }))
    val prevDay = history.firstOrNull { it.day < day }?.day
    val last = history.filter { it.day == prevDay }.sortedWith(compareBy({ it.createdAt }, { it.id }))
    val bestBefore = history.filter { it.day < day && it.weightKg > 0 }.maxOfOrNull { e1rm(it.weightKg, it.reps) } ?: 0.0
    val bestEver = history.filter { it.weightKg > 0 }.maxByOrNull { e1rm(it.weightKg, it.reps) }
    val older = history.filter { prevDay != null && it.day < prevDay }.groupBy { it.day }.toList()

    // Pre-fill: your last set today, otherwise the first set of last time, otherwise empty bar x 10.
    var weight by rememberSaveable(exerciseId, day) { mutableStateOf("") }
    var reps by rememberSaveable(exerciseId, day) { mutableStateOf("") }
    LaunchedEffect(exerciseId, day, all != null) {
        if (weight.isEmpty() && reps.isEmpty()) {
            val seed = now.lastOrNull() ?: last.firstOrNull()
            weight = num(seed?.weightKg ?: 0.0, 2); reps = (seed?.reps ?: 10).toString()
        }
    }
    var editing by remember { mutableStateOf<WorkoutSet?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item { Header(ex?.name ?: "", listOfNotNull(ex?.muscleGroup?.ifEmpty { null }, dayLabel(day)).joinToString(" · ")) }

        // What to beat
        item {
            Panel {
                if (prevDay == null) {
                    Cap("Last time")
                    Note("First time logging this one. Whatever you do today becomes the number to beat.")
                } else {
                    Cap("Last time · ${dayLabel(prevDay)}")
                    Spacer(Modifier.height(Space.xs))
                    Text(last.joinToString("   ") { setText(it.weightKg, it.reps) }, style = Type.num)
                    // Always present once there is history, so logging a new best never shifts the input below.
                    if (bestEver != null) {
                        Spacer(Modifier.height(Space.xs))
                        Text("Best set: ${num(bestEver.weightKg, 2)} kg × ${bestEver.reps} · ${dayLabel(bestEver.day)}", style = Type.numSmall)
                    }
                }
            }
        }

        // Log a set
        item {
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    StepperField("Weight", weight, { weight = it }, step = 2.5, suffix = "kg", modifier = Modifier.weight(1.15f))
                    StepperField("Reps", reps, { reps = it }, step = 1.0, suffix = "", decimals = false, modifier = Modifier.weight(1f), min = 1.0)
                }
                Spacer(Modifier.height(Space.md))
                val w = weight.toDoubleOrNull(); val r = reps.toIntOrNull()
                PrimaryButton("Log set ${now.size + 1}", {
                    if (w != null && r != null && r > 0) scope.launch {
                        Graph.db.workouts().insertSet(WorkoutSet(day = day, exerciseId = exerciseId, weightKg = w, reps = r,
                            createdAt = createdAtFor(day)))
                    }
                }, Modifier.fillMaxWidth(), enabled = w != null && r != null && r > 0)
                Text("0 kg means empty bar, bodyweight or the lightest stack.", style = Type.caption, modifier = Modifier.padding(top = Space.sm))
            }
        }

        // This session
        if (now.isNotEmpty()) item { SectionLabel(if (day == today()) "Today" else dayLabel(day)) }
        itemsIndexedSets(now, last, bestBefore) { editing = it }

        // Older sessions
        if (older.isNotEmpty()) item { SectionLabel("Earlier") }
        items(older, key = { it.first }) { (d, sets) ->
            Row3(dayLabel(d), null, null, trailing = {
                Text(sets.sortedWith(compareBy({ it.createdAt }, { it.id })).joinToString("   ") { setText(it.weightKg, it.reps) },
                    style = Type.numSmall, maxLines = 2)
            })
            Divider()
        }
        item { Spacer(Modifier.height(Space.xxl)) }
    }

    editing?.let { s -> EditSetDialog(s, onDismiss = { editing = null }) }
}

private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedSets(
    now: List<WorkoutSet>, last: List<WorkoutSet>, bestBefore: Double, onTap: (WorkoutSet) -> Unit,
) {
    var runningBest = bestBefore
    val tags = now.mapIndexed { i, s ->
        val e = e1rm(s.weightKg, s.reps)
        val prev = last.getOrNull(i)
        val tag = when {
            s.weightKg > 0 && e > runningBest && runningBest > 0 -> "Best ever"
            prev != null && (s.weightKg > prev.weightKg || (s.weightKg == prev.weightKg && s.reps > prev.reps)) -> "Beat last"
            prev != null && s.weightKg == prev.weightKg && s.reps == prev.reps -> "= last"
            else -> null
        }
        runningBest = maxOf(runningBest, if (s.weightKg > 0) e else 0.0)
        tag
    }
    now.forEachIndexed { i, s ->
        item(key = "set-${s.id}") {
            Row3("Set ${i + 1}", null, null, onClick = { onTap(s) }, titleStyle = Type.body.copy(color = Palette.text2), trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    tags[i]?.let { t -> when (t) {
                        "= last" -> Cap(t, color = Palette.ink3, style = Type.caption)
                        "Best ever" -> Tag(t, Palette.oliveDeep, filled = true)
                        else -> Tag(t, Palette.good)
                    } }
                    Text("${setText(s.weightKg, s.reps)}", style = Type.num, modifier = Modifier.widthIn(min = 88.dp))
                }
            })
            Divider()
        }
    }
}

@Composable
private fun EditSetDialog(s: WorkoutSet, onDismiss: () -> Unit) {
    var w by remember { mutableStateOf(num(s.weightKg, 2)) }
    var r by remember { mutableStateOf(s.reps.toString()) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Palette.paperHi, shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.control),
        title = { Text("Edit set", style = Type.heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                StepperField("Weight", w, { w = it }, 2.5, "kg")
                StepperField("Reps", r, { r = it }, 1.0, "", decimals = false, min = 1.0)
            }
        },
        confirmButton = {
            TextButton({
                val wd = w.toDoubleOrNull(); val ri = r.toIntOrNull()
                if (wd != null && ri != null && ri > 0) scope.launch { Graph.db.workouts().updateSet(s.copy(weightKg = wd, reps = ri)); onDismiss() }
            }) { Text("SAVE", style = Type.button, color = Palette.ink) }
        },
        dismissButton = {
            TextButton({ scope.launch { Graph.db.workouts().deleteSet(s); onDismiss() } }) { Text("DELETE SET", style = Type.button, color = Palette.red) }
        },
    )
}

/** Sets logged for a past day still sort after that day's existing sets. */
internal fun createdAtFor(day: Long): Long =
    if (day == today()) System.currentTimeMillis()
    else day.asDate().atTime(23, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + (System.currentTimeMillis() % 3_600_000)

// ------------------------------------------------------------------ Report section

fun volumeLabel(kg: Double): String = if (kg >= 1000) "${num(kg / 1000, 1)} t lifted" else "${num(kg, 0)} kg lifted"

/** "SATURDAY / 5 DEC / 2026" style meta lines for a day page. */
fun dayMeta(day: Long): List<String> {
    val d = day.asDate()
    return listOf(if (day == today()) "Today" else d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH),
        "${d.dayOfMonth} ${d.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)}", d.year.toString())
}

@Composable
private fun TrainReport(period: Period, onOpen: () -> Unit) {
    val sets by remember(period) { Graph.db.workouts().setsBetween(period.from, period.to) }.collectAsStateWithLifecycle(null)
    val s = sets ?: return Panel { Text(" ", style = Type.numLarge) }
    val volume = s.sumOf { it.set.weightKg * it.set.reps }
    val byName = s.groupBy { it.exerciseName }
    Panel(onClick = onOpen) {
        if (period.span == Span.Day) {
            if (s.isEmpty()) {
                Text("REST DAY", style = Type.numLarge.copy(color = Palette.ink2))
                Text("No sets logged. Tap to start a session.", style = Type.numSmall)
            } else {
                Row {
                    Stat("Sets", s.size.toString(), Modifier.weight(1f))
                    Stat("Exercises", byName.size.toString(), Modifier.weight(1f))
                    Stat("Volume", volumeLabel(volume).removeSuffix(" lifted"), Modifier.weight(1f))
                }
                Spacer(Modifier.height(Space.md))
                byName.forEach { (name, rows) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(name, style = Type.body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(rows.joinToString("  ") { setText(it.set.weightKg, it.set.reps) }, style = Type.numSmall, maxLines = 1,
                            modifier = Modifier.padding(start = Space.sm))
                    }
                }
            }
        } else {
            val days = s.map { it.set.day }.distinct()
            Row {
                Stat("Sessions", days.size.toString(), Modifier.weight(1f), sub = "of ${period.elapsedDays} days")
                Stat("Sets", s.size.toString(), Modifier.weight(1f))
                Stat("Volume", volumeLabel(volume).removeSuffix(" lifted"), Modifier.weight(1f))
            }
            Spacer(Modifier.height(Space.md))
            val perDay = s.groupBy { it.set.day }.mapValues { it.value.size.toDouble() }
            Bars(period.bucketValues(perDay, Agg.Sum), color = { Palette.ink }, highlight = period.todayBucket())
            val (a, m, b) = period.axis(); AxisLabels(a, b, m)
            Text("Sets per ${if (period.span == Span.Year) "month" else "day"}", style = Type.caption, modifier = Modifier.padding(top = 2.dp))
            if (byName.isNotEmpty()) {
                Spacer(Modifier.height(Space.md))
                Cap("Most trained")
                byName.entries.sortedByDescending { it.value.size }.take(3).forEach { (name, rows) ->
                    val best = rows.filter { it.set.weightKg > 0 }.maxByOrNull { e1rm(it.set.weightKg, it.set.reps) }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(name, style = Type.body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${rows.size} sets" + (best?.let { " · top ${setText(it.set.weightKg, it.set.reps)}" } ?: ""),
                            style = Type.numSmall, modifier = Modifier.padding(start = Space.sm))
                    }
                }
            }
        }
    }
}
