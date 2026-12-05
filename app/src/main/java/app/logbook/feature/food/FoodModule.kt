package app.logbook.feature.food

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.logbook.Graph
import app.logbook.core.*
import app.logbook.design.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

internal object FoodState { val day = mutableLongStateOf(today()) }

val UNITS = listOf("g", "ml", "piece", "serving")
fun perFor(unit: String) = if (unit == "g" || unit == "ml") 100.0 else 1.0
fun stepFor(unit: String) = if (unit == "g" || unit == "ml") 10.0 else 1.0

object FoodModule : TrackerModule {
    override val route = "food"
    override val label = "Food"
    override val icon = Icons.Filled.Restaurant

    @Composable override fun Screen(nav: NavController) = FoodDayScreen(nav)

    override fun NavGraphBuilder.subRoutes(nav: NavController) {
        composable("food/pick") { FoodPickerScreen(nav) }
        composable(
            "food/edit/{id}?name={name}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }, navArgument("name") { defaultValue = "" }),
        ) { FoodEditorScreen(nav, it.arguments!!.getLong("id"), it.arguments!!.getString("name").orEmpty()) }
    }

    @Composable override fun TodayCard(onOpen: () -> Unit) {
        val entries by remember { Graph.db.food().entriesForDay(today()) }.collectAsStateWithLifecycle(emptyList())
        val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
        Panel(onClick = onOpen) {
            RangeMeter("Calories", entries.sumOf { it.kcal }, t.kcalMin, t.kcalMax, "kcal", ::kcal)
            Spacer(Modifier.height(Space.lg))
            RangeMeter("Protein", entries.sumOf { it.protein }, t.proteinMin, t.proteinMax, "g") { num(it, 0) }
        }
    }

    override suspend fun export(): List<CsvTable> {
        val zone = ZoneId.systemDefault()
        val db = Graph.db.food()
        return listOf(
            CsvTable("food_log.csv", listOf("date", "time", "food", "amount", "unit", "kcal", "protein_g", "carbs_g", "fat_g"),
                db.allEntries().map {
                    listOf(it.day.asDate(), Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalTime().withSecond(0).withNano(0),
                        it.name, num(it.amount, 2), it.unit, num(it.kcal), num(it.protein), it.carbs?.let { c -> num(c) }, it.fat?.let { f -> num(f) })
                }),
            CsvTable("foods.csv", listOf("name", "kind", "per", "unit", "kcal", "protein_g", "carbs_g", "fat_g", "fiber_g", "default_amount", "notes"),
                db.allFoods().map { listOf(it.name, it.kind, it.per, it.unit, it.kcal, it.protein, it.carbs, it.fat, it.fiber, it.defaultAmount, it.notes) }),
        )
    }
}

// ------------------------------------------------------------------ Food tab: one day

@Composable
private fun FoodDayScreen(nav: NavController) {
    var day by FoodState.day
    val entries by remember(day) { Graph.db.food().entriesForDay(day) }.collectAsStateWithLifecycle(null)
    val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
    var editing by remember { mutableStateOf<FoodEntry?>(null) }
    val list = entries.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        item { Header("Food", if (list.isEmpty()) null else "${list.size} item${if (list.size == 1) "" else "s"}") }
        item { DayBar(day) { day = it } }
        item {
            Panel {
                RangeMeter("Calories", list.sumOf { it.kcal }, t.kcalMin, t.kcalMax, "kcal", ::kcal)
                Spacer(Modifier.height(Space.lg))
                RangeMeter("Protein", list.sumOf { it.protein }, t.proteinMin, t.proteinMax, "g") { num(it, 0) }
                Spacer(Modifier.height(Space.md))
                Text("Carbs ${num(list.sumOf { it.carbs ?: 0.0 }, 0)} g  ·  Fat ${num(list.sumOf { it.fat ?: 0.0 }, 0)} g", style = Type.numSmall)
            }
        }
        if (entries != null && list.isEmpty()) item {
            Panel { Note(if (day == today()) "Nothing logged yet today." else "Nothing logged on this day.") }
        }
        if (list.isNotEmpty()) item {
            Panel {
                list.forEachIndexed { i, e ->
                    if (i > 0) Divider()
                    Row3(e.name, amountLabel(e.amount, e.unit), "${kcal(e.kcal)} kcal", "${num(e.protein)} g protein", onClick = { editing = e })
                }
            }
        }
        item {
            Spacer(Modifier.height(Space.sm))
            PrimaryButton("Add food", { nav.navigate("food/pick") }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            Spacer(Modifier.height(Space.xl))
        }
    }

    editing?.let { e ->
        val scope = rememberCoroutineScope()
        AmountSheet(
            title = e.name, unit = e.unit, initial = e.amount,
            preview = { a -> val f = a / e.amount; Macros(e.kcal * f, e.protein * f, e.carbs?.times(f), e.fat?.times(f)) },
            confirmLabel = "Save",
            onConfirm = { a ->
                val f = a / e.amount
                scope.launch { Graph.db.food().updateEntry(e.copy(amount = a, kcal = e.kcal * f, protein = e.protein * f,
                    carbs = e.carbs?.times(f), fat = e.fat?.times(f))) }
                editing = null
            },
            onDelete = { scope.launch { Graph.db.food().deleteEntry(e) }; editing = null },
            onDismiss = { editing = null },
        )
    }
}

// ------------------------------------------------------------------ Pick a food

@Composable
private fun FoodPickerScreen(nav: NavController) {
    val foods by remember { Graph.db.food().foodsByUse() }.collectAsStateWithLifecycle(null)
    var query by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<Food?>(null) }
    val scope = rememberCoroutineScope()
    val q = query.trim()
    val all = foods.orEmpty()
    // Match every word, so "chi bre" finds "Chicken Breast".
    val words = q.lowercase().split(' ').filter { it.isNotBlank() }
    val shown = if (words.isEmpty()) all else all.filter { u -> words.all { u.food.name.lowercase().contains(it) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm)) {
        item { Header("Add food", "Most eaten first") }
        item { Field(query, { query = it }, "Search your foods", leading = Icons.Filled.Search); Spacer(Modifier.height(Space.sm)) }
        if (all.none { it.food.name.equals(q, ignoreCase = true) }) item {
            Row3(if (q.isEmpty()) "New food" else "New food “$q”", "Add it to your list once, reuse it after", null,
                onClick = { nav.navigate("food/edit/0?name=${android.net.Uri.encode(q)}") },
                titleStyle = Type.body.copy(color = Palette.accent))
            Divider()
        }
        items(shown, key = { it.food.id }) { u ->
            val f = u.food; val m = f.scaled(f.defaultAmount)
            Row3(f.name, amountLabel(f.defaultAmount, f.unit), "${kcal(m.kcal)} kcal", "${num(m.protein)} g protein", onClick = { picked = f })
            Divider()
        }
        if (foods != null && shown.isEmpty() && q.isNotEmpty()) item { Note("No food called “$q” yet. Add it with New food above.", Modifier.padding(top = Space.lg)) }
        item { Spacer(Modifier.height(Space.xxl)) }
    }

    picked?.let { f ->
        AmountSheet(
            title = f.name, unit = f.unit, initial = f.defaultAmount, preview = { f.scaled(it) },
            confirmLabel = "Add",
            onConfirm = { a ->
                val m = f.scaled(a); val day = FoodState.day.longValue
                scope.launch {
                    Graph.db.food().insertEntry(FoodEntry(day = day, createdAt = entryTime(day), foodId = f.id, name = f.name,
                        amount = a, unit = f.unit, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat))
                }
                picked = null; nav.popBackStack()
            },
            onEditFood = { picked = null; nav.navigate("food/edit/${f.id}") },
            onDismiss = { picked = null },
        )
    }
}

private fun entryTime(day: Long): Long =
    if (day == today()) System.currentTimeMillis()
    else day.asDate().atTime(23, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + (System.currentTimeMillis() % 3_600_000)

// ------------------------------------------------------------------ Amount sheet (add or edit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountSheet(
    title: String, unit: String, initial: Double, preview: (Double) -> Macros, confirmLabel: String,
    onConfirm: (Double) -> Unit, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onEditFood: (() -> Unit)? = null,
) {
    var text by remember { mutableStateOf(num(initial, 2)) }
    val amount = text.toDoubleOrNull()?.takeIf { it > 0 }
    val m = amount?.let(preview)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.surface) {
        Column(Modifier.padding(horizontal = Space.lg).padding(bottom = Space.xl)) {
            Text(title, style = Type.title)
            Spacer(Modifier.height(Space.lg))
            StepperField("Amount", text, { text = it }, step = stepFor(unit), suffix = unit, min = 0.0)
            Spacer(Modifier.height(Space.lg))
            Row {
                Column(Modifier.weight(1f)) {
                    Text("Calories", style = Type.label)
                    Text(m?.let { kcal(it.kcal) } ?: "–", style = Type.numLarge)
                }
                Column(Modifier.weight(1f)) {
                    Text("Protein", style = Type.label)
                    Text(m?.let { "${num(it.protein)} g" } ?: "–", style = Type.numLarge)
                }
                Column(Modifier.weight(1f)) {
                    Text("Carbs · Fat", style = Type.label)
                    Text(m?.let { "${it.carbs?.let { c -> num(c, 0) } ?: "–"} · ${it.fat?.let { f -> num(f, 0) } ?: "–"}" } ?: "–", style = Type.num,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(Space.xl))
            PrimaryButton(confirmLabel, { amount?.let(onConfirm) }, Modifier.fillMaxWidth(), enabled = amount != null)
            if (onDelete != null || onEditFood != null) Row(Modifier.fillMaxWidth().padding(top = Space.sm), horizontalArrangement = Arrangement.SpaceBetween) {
                if (onEditFood != null) TextButton(onEditFood) { Text("Edit food details", color = Palette.text2) }
                if (onDelete != null) TextButton(onDelete) { Text("Remove from day", color = Palette.danger) }
            }
        }
    }
}


// ------------------------------------------------------------------ Create / edit a food

@Composable
private fun FoodEditorScreen(nav: NavController, id: Long, initialName: String) {
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(id == 0L) }
    var existing by remember { mutableStateOf<Food?>(null) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    var unit by rememberSaveable { mutableStateOf("g") }
    var kcalT by rememberSaveable { mutableStateOf("") }
    var proteinT by rememberSaveable { mutableStateOf("") }
    var carbsT by rememberSaveable { mutableStateOf("") }
    var fatT by rememberSaveable { mutableStateOf("") }
    var defT by rememberSaveable { mutableStateOf("100") }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) Graph.db.food().food(id)?.let { f ->
            existing = f; name = f.name; unit = f.unit; kcalT = num(f.kcal, 2); proteinT = num(f.protein, 2)
            carbsT = f.carbs?.let { num(it, 2) }.orEmpty(); fatT = f.fat?.let { num(it, 2) }.orEmpty(); defT = num(f.defaultAmount, 2)
        }
        loaded = true
    }
    if (!loaded) return
    val per = perFor(unit)
    val perLabel = if (per == 100.0) "per 100 $unit" else "per 1 $unit"
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        item { Header(if (existing == null) "New food" else "Edit food") }
        item { Text("Name", style = Type.label); Field(name, { name = it }, "e.g. Chicken Breast (cooked)") }
        item {
            Text("Measured in", style = Type.label)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                UNITS.forEach { u ->
                    FilterChip(unit == u, onClick = {
                        if (perFor(u) != perFor(unit)) defT = if (perFor(u) == 100.0) "100" else "1"
                        unit = u
                    }, label = { Text(u) })
                }
            }
        }
        item { SectionLabel("Nutrition $perLabel") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Column(Modifier.weight(1f)) { Text("Calories (kcal)", style = Type.label); Field(kcalT, { kcalT = it }, "required", keyboard = numKb) }
                Column(Modifier.weight(1f)) { Text("Protein (g)", style = Type.label); Field(proteinT, { proteinT = it }, "required", keyboard = numKb) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Column(Modifier.weight(1f)) { Text("Carbs (g)", style = Type.label); Field(carbsT, { carbsT = it }, "optional", keyboard = numKb) }
                Column(Modifier.weight(1f)) { Text("Fat (g)", style = Type.label); Field(fatT, { fatT = it }, "optional", keyboard = numKb) }
            }
        }
        item { Text("Usual amount ($unit)", style = Type.label); Field(defT, { defT = it }, "what you normally have", keyboard = numKb) }
        item { Text("The usual amount is filled in for you each time you log this food.", style = Type.caption) }
        error?.let { e -> item { Text(e, style = Type.body.copy(color = Palette.danger)) } }
        item {
            Spacer(Modifier.height(Space.sm))
            PrimaryButton("Save food", {
                val k = kcalT.toDoubleOrNull(); val p = proteinT.toDoubleOrNull(); val d = defT.toDoubleOrNull()
                error = when {
                    name.isBlank() -> "Give the food a name."
                    k == null || p == null -> "Calories and protein are needed (use 0 if there is none)."
                    d == null || d <= 0 -> "Usual amount must be more than 0."
                    else -> null
                }
                if (error == null) scope.launch {
                    val f = Food(id = existing?.id ?: 0, name = name.trim(), kind = existing?.kind ?: "item", per = per, unit = unit,
                        kcal = k!!, protein = p!!, carbs = carbsT.toDoubleOrNull(), fat = fatT.toDoubleOrNull(),
                        fiber = existing?.fiber, defaultAmount = d!!, notes = existing?.notes.orEmpty())
                    val ok = runCatching { if (existing == null) Graph.db.food().insertFood(f) else Graph.db.food().updateFood(f) }.isSuccess
                    if (ok) nav.popBackStack() else error = "You already have a food called “${f.name}”."
                }
            }, Modifier.fillMaxWidth())
            existing?.let { f ->
                TextButton({ scope.launch { Graph.db.food().deleteFood(f); nav.popBackStack() } }, Modifier.fillMaxWidth()) {
                    Text("Delete from my foods (past days keep their entries)", color = Palette.danger)
                }
            }
            if (existing?.notes?.isNotBlank() == true) Text("Note: ${existing!!.notes}", style = Type.caption, modifier = Modifier.padding(top = Space.sm))
            Spacer(Modifier.height(Space.xxl))
        }
    }
}
