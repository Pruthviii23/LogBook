package app.logbook.feature.food

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.room.withTransaction
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.logbook.PAGE_COUNT
import app.logbook.pageNumber
import app.logbook.feature.workout.dayMeta
import java.time.Instant
import java.time.ZoneId

internal object FoodState { val day = mutableLongStateOf(today()) }

val UNITS = listOf("g", "ml", "piece", "serving")
fun perFor(unit: String) = if (unit == "g" || unit == "ml") 100.0 else 1.0
fun stepFor(unit: String) = if (unit == "g" || unit == "ml") 10.0 else 1.0

object FoodModule : TrackerModule {
    override val route = "food"
    override val label = "Food"
    override val title = "Food log"

    @Composable override fun Screen(nav: NavController) = FoodDayScreen(nav)

    override fun NavGraphBuilder.subRoutes(nav: NavController) {
        composable("food/pick") { FoodPickerScreen(nav) }
        composable("food/meals") { MealsScreen(nav) }
        composable("food/meal/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            MealBuilderScreen(nav, it.arguments!!.getLong("id"))
        }
        composable(
            "food/edit/{id}?name={name}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }, navArgument("name") { defaultValue = "" }),
        ) { FoodEditorScreen(nav, it.arguments!!.getLong("id"), it.arguments!!.getString("name").orEmpty()) }
    }

    @Composable override fun ReportSection(period: Period, index: String, onOpen: () -> Unit) = FoodReport(period, onOpen)

    override fun activeDays(from: Long, to: Long): Flow<Set<Long>> = Graph.db.food().days(from, to).map { it.toSet() }

    override suspend fun export(): List<CsvTable> {
        val zone = ZoneId.systemDefault()
        val db = Graph.db.food()
        val foodsById = db.allFoods().associateBy { it.id }
        val mealsById = db.allMeals().associateBy { it.id }
        return listOf(
            CsvTable("food_log.csv", listOf("date", "time", "food", "amount", "unit", "kcal", "protein_g", "carbs_g", "fat_g", "meal"),
                db.allEntries().map {
                    listOf(it.day.asDate(), Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalTime().withSecond(0).withNano(0),
                        it.name, num(it.amount, 2), it.unit, num(it.kcal), num(it.protein), it.carbs?.let { c -> num(c) }, it.fat?.let { f -> num(f) },
                        it.mealName)
                }),
            CsvTable("foods.csv", listOf("name", "kind", "per", "unit", "kcal", "protein_g", "carbs_g", "fat_g", "fiber_g", "default_amount", "notes"),
                db.allFoods().map { listOf(it.name, it.kind, it.per, it.unit, it.kcal, it.protein, it.carbs, it.fat, it.fiber, it.defaultAmount, it.notes) }),
            CsvTable("meals.csv", listOf("meal", "food", "amount", "unit"),
                db.allMealItems().mapNotNull { mi ->
                    val f = foodsById[mi.foodId] ?: return@mapNotNull null
                    listOf(mealsById[mi.mealId]?.name, f.name, num(mi.amount, 2), f.unit)
                }),
        )
    }
}

// ------------------------------------------------------------------ Grouping a day's entries into meals

/** A day's food, in logging order: loose entries, and entries logged together as one meal. */
sealed interface DayItem {
    data class Single(val e: FoodEntry) : DayItem
    data class MealBlock(val name: String, val group: Long, val items: List<FoodEntry>) : DayItem {
        val kcal get() = items.sumOf { it.kcal }
        val protein get() = items.sumOf { it.protein }
    }
}

fun groupEntries(list: List<FoodEntry>): List<DayItem> {
    val out = mutableListOf<DayItem>()
    val seen = HashSet<Long>()
    val byGroup = list.filter { it.mealGroup != null }.groupBy { it.mealGroup!! }
    list.forEach { e ->
        val g = e.mealGroup
        if (g == null) out += DayItem.Single(e)
        else if (seen.add(g)) out += DayItem.MealBlock(e.mealName ?: "Meal", g, byGroup.getValue(g))
    }
    return out
}

// ------------------------------------------------------------------ Food tab: one day

@Composable
private fun FoodDayScreen(nav: NavController) {
    var day by FoodState.day
    val entries by remember(day) { Graph.db.food().entriesForDay(day) }.collectAsStateWithLifecycle(null)
    val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
    var editing by remember { mutableStateOf<FoodEntry?>(null) }
    var mealMenu by remember { mutableStateOf<DayItem.MealBlock?>(null) }
    val list = entries.orEmpty()
    val items = remember(list) { groupEntries(list) }
    val meals = items.count { it is DayItem.MealBlock }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            PageHeader(pageNumber(FoodModule.route), PAGE_COUNT, FoodModule.title,
                data = if (list.isEmpty()) "Nothing logged" else
                    "${list.size} item${if (list.size == 1) "" else "s"}" + (if (meals > 0) " · $meals meal${if (meals == 1) "" else "s"}" else "") +
                        " · ${kcal(list.sumOf { it.kcal })} kcal",
                meta = dayMeta(day))
        }
        item { DayBar(day) { day = it } }
        item {
            Panel {
                RangeMeter("Calories", list.sumOf { it.kcal }, t.kcalMin, t.kcalMax, "kcal", ::kcal)
                Spacer(Modifier.height(Space.lg))
                RangeMeter("Protein", list.sumOf { it.protein }, t.proteinMin, t.proteinMax, "g") { num(it, 0) }
                Spacer(Modifier.height(Space.md))
                Text("CARBS ${num(list.sumOf { it.carbs ?: 0.0 }, 0)} G  ·  FAT ${num(list.sumOf { it.fat ?: 0.0 }, 0)} G", style = Type.numSmall)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                PrimaryButton("Add food", { nav.navigate("food/pick") }, Modifier.weight(1f), icon = Icons.Filled.Add)
                QuietButton("Add meal", { nav.navigate("food/meals") }, Modifier.weight(1f), icon = Icons.Filled.Add)
            }
        }
        if (entries != null && list.isEmpty()) item {
            Panel { Note(if (day == today()) "Nothing logged yet today." else "Nothing logged on this day.") }
        }
        if (items.isNotEmpty()) item {
            SectionLabel("Eaten", index = dayLabel(day))
            Panel {
                items.forEachIndexed { i, it ->
                    if (i > 0) Divider()
                    when (it) {
                        is DayItem.Single -> Row3(it.e.name, amountLabel(it.e.amount, it.e.unit), "${kcal(it.e.kcal)} kcal",
                            "${num(it.e.protein)} g protein", onClick = { editing = it.e })
                        is DayItem.MealBlock -> MealBlockRows(it, onHeader = { mealMenu = it }, onItem = { e -> editing = e })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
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
    mealMenu?.let { m -> MealBlockDialog(m, onDismiss = { mealMenu = null }) }
}

/** A logged meal: a header row with its totals, and its foods indented on a rule beneath. */
@Composable
private fun MealBlockRows(m: DayItem.MealBlock, onHeader: () -> Unit, onItem: (FoodEntry) -> Unit) {
    Row3(m.name.uppercase(), "Meal · ${m.items.size} item${if (m.items.size == 1) "" else "s"}", "${kcal(m.kcal)} kcal",
        "${num(m.protein)} g protein", onClick = onHeader, titleStyle = Type.num.copy(fontSize = 21.sp))
    Column(Modifier.padding(start = Space.sm).drawBehind {
        drawLine(Palette.ink, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(0f, size.height - 8.dp.toPx()), 1.dp.toPx())
    }.padding(start = Space.md)) {
        m.items.forEach { e ->
            Row(Modifier.fillMaxWidth().heightIn(min = Space.touch).clickable { onItem(e) }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = Type.body.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(amountLabel(e.amount, e.unit), style = Type.caption)
                }
                Text("${kcal(e.kcal)} · ${num(e.protein, 0)} g", style = Type.numSmall)
            }
        }
    }
}

@Composable
private fun MealBlockDialog(m: DayItem.MealBlock, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val saved by remember { Graph.db.food().meals() }.collectAsStateWithLifecycle(null)
    val isSaved = saved?.any { it.name.equals(m.name, ignoreCase = true) } == true
    var msg by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Palette.paperHi, shape = androidx.compose.foundation.shape.RoundedCornerShape(Radius.control),
        title = { Text(m.name.uppercase(), style = Type.title) },
        text = {
            Column {
                Text("${m.items.size} items · ${kcal(m.kcal)} kcal · ${num(m.protein, 0)} g protein", style = Type.numSmall)
                Text("Tap a food in the meal to change its amount.", style = Type.caption, modifier = Modifier.padding(top = Space.sm))
                if (!isSaved && saved != null) LinkButton("Save as a meal for next time", {
                    scope.launch {
                        val items = m.items.filter { it.foodId != null }
                        msg = runCatching {
                            Graph.db.withTransaction {
                                val id = Graph.db.food().insertMeal(Meal(name = m.name))
                                Graph.db.food().insertMealItems(items.mapIndexed { i, e -> MealItem(mealId = id, foodId = e.foodId!!, amount = e.amount, position = i) })
                            }
                        }.fold({ "Saved. Find it under Add meal." }, { "Couldn't save it." })
                    }
                }, color = Palette.ink, modifier = Modifier.padding(top = Space.sm))
                msg?.let { Text(it, style = Type.caption.copy(color = Palette.good)) }
            }
        },
        confirmButton = { LinkButton("Done", onDismiss, color = Palette.ink) },
        dismissButton = { LinkButton("Remove meal", { scope.launch { Graph.db.food().deleteMealGroup(m.group) }; onDismiss() }, color = Palette.red) },
    )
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm)) {
        item { Header("Add food", "Most eaten first") }
        item { Field(query, { query = it }, "Search your foods", leading = Icons.Filled.Search); Spacer(Modifier.height(Space.sm)) }
        if (all.none { it.food.name.equals(q, ignoreCase = true) }) item {
            Row3(if (q.isEmpty()) "New food" else "New food “$q”", "Add it to your list once, reuse it after", null,
                onClick = { nav.navigate("food/edit/0?name=${android.net.Uri.encode(q)}") },
                titleStyle = Type.body.copy(color = Palette.red, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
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

internal fun entryTime(day: Long): Long =
    if (day == today()) System.currentTimeMillis()
    else day.asDate().atTime(23, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + (System.currentTimeMillis() % 3_600_000)

// ------------------------------------------------------------------ Amount sheet (add or edit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AmountSheet(
    title: String, unit: String, initial: Double, preview: (Double) -> Macros, confirmLabel: String,
    onConfirm: (Double) -> Unit, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onEditFood: (() -> Unit)? = null,
    deleteLabel: String = "Remove from day",
) {
    var text by remember { mutableStateOf(num(initial, 2)) }
    val amount = text.toDoubleOrNull()?.takeIf { it > 0 }
    val m = amount?.let(preview)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.paperHi) {
        Column(Modifier.padding(horizontal = Space.page).padding(bottom = Space.xl)) {
            Text(title.uppercase(), style = Type.title)
            Spacer(Modifier.height(Space.lg))
            StepperField("Amount", text, { text = it }, step = stepFor(unit), suffix = unit, min = 0.0)
            Spacer(Modifier.height(Space.lg))
            Row {
                Column(Modifier.weight(1f)) {
                    Cap("Calories")
                    Text(m?.let { kcal(it.kcal) } ?: "–", style = Type.numLarge)
                }
                Column(Modifier.weight(1f)) {
                    Cap("Protein")
                    Text(m?.let { "${num(it.protein)} g" } ?: "–", style = Type.numLarge)
                }
                Column(Modifier.weight(1f)) {
                    Cap("Carbs · Fat")
                    Text(m?.let { "${it.carbs?.let { c -> num(c, 0) } ?: "–"} · ${it.fat?.let { f -> num(f, 0) } ?: "–"}" } ?: "–", style = Type.num,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(Space.xl))
            PrimaryButton(confirmLabel, { amount?.let(onConfirm) }, Modifier.fillMaxWidth(), enabled = amount != null)
            if (onDelete != null || onEditFood != null) Row(Modifier.fillMaxWidth().padding(top = Space.sm), horizontalArrangement = Arrangement.SpaceBetween) {
                if (onEditFood != null) LinkButton("Edit food details", onEditFood)
                if (onDelete != null) LinkButton(deleteLabel, onDelete, color = Palette.red)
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        item { Header(if (existing == null) "New food" else "Edit food") }
        item { Cap("Name"); Field(name, { name = it }, "e.g. Chicken Breast (cooked)") }
        item {
            Cap("Measured in")
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                UNITS.forEach { u ->
                    FilterChip(unit == u, onClick = {
                        if (perFor(u) != perFor(unit)) defT = if (perFor(u) == 100.0) "100" else "1"
                        unit = u
                    }, label = { Cap(u, color = Palette.ink) })
                }
            }
        }
        item { SectionLabel("Nutrition $perLabel") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Column(Modifier.weight(1f)) { Cap("Calories (kcal)"); Field(kcalT, { kcalT = it }, "required", keyboard = numKb) }
                Column(Modifier.weight(1f)) { Cap("Protein (g)"); Field(proteinT, { proteinT = it }, "required", keyboard = numKb) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Column(Modifier.weight(1f)) { Cap("Carbs (g)"); Field(carbsT, { carbsT = it }, "optional", keyboard = numKb) }
                Column(Modifier.weight(1f)) { Cap("Fat (g)"); Field(fatT, { fatT = it }, "optional", keyboard = numKb) }
            }
        }
        item { Cap("Usual amount ($unit)"); Field(defT, { defT = it }, "what you normally have", keyboard = numKb) }
        item { Text("The usual amount is filled in for you each time you log this food.", style = Type.caption) }
        error?.let { e -> item { Text(e, style = Type.body.copy(color = Palette.red)) } }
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
                LinkButton("Delete from my foods (past days keep their entries)", { scope.launch { Graph.db.food().deleteFood(f); nav.popBackStack() } },
                    color = Palette.red, modifier = Modifier.fillMaxWidth())
            }
            if (existing?.notes?.isNotBlank() == true) Text("Note: ${existing!!.notes}", style = Type.caption, modifier = Modifier.padding(top = Space.sm))
            Spacer(Modifier.height(Space.xxl))
        }
    }
}
