package app.logbook.feature.food

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.room.withTransaction
import app.logbook.Graph
import app.logbook.core.*
import app.logbook.design.*
import kotlinx.coroutines.launch

/** One food in a meal being built, with this time's amount. */
private data class MealLine(val food: Food, val amount: Double)

private fun List<MealLine>.totals(): Macros {
    val m = map { it.food.scaled(it.amount) }
    return Macros(m.sumOf { it.kcal }, m.sumOf { it.protein },
        m.mapNotNull { it.carbs }.takeIf { it.isNotEmpty() }?.sum(), m.mapNotNull { it.fat }.takeIf { it.isNotEmpty() }?.sum())
}

val MEAL_NAMES = listOf("Breakfast", "Lunch", "Dinner", "Snack")

// ------------------------------------------------------------------ Saved meals

@Composable
internal fun MealsScreen(nav: NavController) {
    val meals by remember { Graph.db.food().meals() }.collectAsStateWithLifecycle(null)
    val items by remember { Graph.db.food().mealItems() }.collectAsStateWithLifecycle(emptyList())
    val foods by remember { Graph.db.food().foodsByUse() }.collectAsStateWithLifecycle(emptyList())
    val byId = foods.associate { it.food.id to it.food }
    val byMeal = items.groupBy { it.mealId }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm)) {
        item { Header("Add a meal", "Log to ${dayLabel(FoodState.day.longValue)}") }
        item {
            Row3("Build a new meal", "Pick several foods, log them together", null, onClick = { nav.navigate("food/meal/0") },
                titleStyle = Type.body.copy(color = Palette.red, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
            Divider()
        }
        val list = meals.orEmpty()
        if (list.isNotEmpty()) item { SectionLabel("Saved meals", index = "${list.size}") }
        items(list, key = { it.id }) { m ->
            val lines = byMeal[m.id].orEmpty().mapNotNull { mi -> byId[mi.foodId]?.let { MealLine(it, mi.amount) } }
            val t = lines.totals()
            Row3(m.name.uppercase(), lines.joinToString(", ") { it.food.name }.ifEmpty { "No foods" },
                "${kcal(t.kcal)} kcal", "${num(t.protein)} g protein", onClick = { nav.navigate("food/meal/${m.id}") },
                titleStyle = Type.num.copy(fontSize = 21.sp))
            Divider()
        }
        if (meals != null && list.isEmpty()) item {
            Note("No saved meals yet. Build one once, save it, and next time it's a single tap.", Modifier.padding(top = Space.lg))
        }
        item { Spacer(Modifier.height(Space.xxl)) }
    }
}

// ------------------------------------------------------------------ Build / log a meal

@Composable
internal fun MealBuilderScreen(nav: NavController, id: Long) {
    val scope = rememberCoroutineScope()
    var mealId by remember { mutableLongStateOf(id) }
    var name by rememberSaveable { mutableStateOf("") }
    val lines = remember { mutableStateListOf<MealLine>() }
    var loaded by remember { mutableStateOf(id == 0L) }
    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    val day = FoodState.day.longValue

    LaunchedEffect(id) {
        if (id != 0L) {
            val dao = Graph.db.food()
            dao.meal(id)?.let { m -> name = m.name }
            lines.clear()
            dao.itemsOf(id).forEach { mi -> dao.food(mi.foodId)?.let { lines += MealLine(it, mi.amount) } }
        }
        loaded = true
    }
    if (!loaded) return
    val t = lines.toList().totals()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.page, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        item { Header(if (mealId == 0L) "New meal" else name.ifBlank { "Meal" }, "Log to ${dayLabel(day)}") }
        item {
            Cap("Name")
            Field(name, { name = it }, "e.g. Breakfast, Post-workout")
            Row(Modifier.padding(top = Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                MEAL_NAMES.forEach { n -> FilterChip(name == n, { name = n }, label = { Cap(n, color = Palette.ink) }) }
            }
        }
        item { SectionLabel("Foods in this meal", index = "${lines.size}") }
        item {
            Panel {
                if (lines.isEmpty()) Note("Add the foods that go in this meal.")
                lines.forEachIndexed { i, l ->
                    if (i > 0) Divider()
                    val m = l.food.scaled(l.amount)
                    Row3(l.food.name, amountLabel(l.amount, l.food.unit), "${kcal(m.kcal)} kcal", "${num(m.protein)} g protein",
                        onClick = { editing = i })
                }
            }
        }
        item { QuietButton("Add food to meal", { picking = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add) }
        item {
            Panel {
                Row {
                    Stat("Calories", kcal(t.kcal), Modifier.weight(1f))
                    Stat("Protein", "${num(t.protein, 0)} g", Modifier.weight(1f))
                    Stat("Carbs", t.carbs?.let { "${num(it, 0)} g" } ?: "–", Modifier.weight(1f))
                    Stat("Fat", t.fat?.let { "${num(it, 0)} g" } ?: "–", Modifier.weight(1f))
                }
            }
        }
        item {
            Spacer(Modifier.height(Space.sm))
            PrimaryButton("Log meal", {
                val group = System.currentTimeMillis()
                val base = entryTime(day)
                val label = name.trim().ifEmpty { "Meal" }
                val entries = lines.mapIndexed { i, l ->
                    val m = l.food.scaled(l.amount)
                    FoodEntry(day = day, createdAt = base + i, foodId = l.food.id, name = l.food.name, amount = l.amount, unit = l.food.unit,
                        kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, mealName = label, mealGroup = group)
                }
                scope.launch { Graph.db.food().insertEntries(entries); nav.popBackStack("home", inclusive = false) }
            }, Modifier.fillMaxWidth(), enabled = lines.isNotEmpty())
            Spacer(Modifier.height(Space.sm))
            QuietButton(if (mealId == 0L) "Save meal for next time" else "Save changes to meal", {
                val n = name.trim()
                if (n.isEmpty()) { msg = "Give the meal a name to save it."; return@QuietButton }
                scope.launch {
                    msg = runCatching {
                        val dao = Graph.db.food()
                        Graph.db.withTransaction {
                            val mid = if (mealId == 0L) dao.insertMeal(Meal(name = n)) else { dao.updateMeal(Meal(mealId, n)); mealId }
                            dao.clearMeal(mid)
                            dao.insertMealItems(lines.mapIndexed { i, l -> MealItem(mealId = mid, foodId = l.food.id, amount = l.amount, position = i) })
                            mealId = mid
                        }
                    }.fold({ "Saved. It's under Add meal now." }, { "You already have a meal called “$n”." })
                }
            }, Modifier.fillMaxWidth())
            msg?.let { Text(it, style = Type.caption.copy(color = Palette.ink), modifier = Modifier.padding(top = Space.sm)) }
            if (mealId != 0L) LinkButton("Delete saved meal", {
                scope.launch { Graph.db.food().meal(mealId)?.let { Graph.db.food().deleteMeal(it) }; nav.popBackStack() }
            }, color = Palette.red, modifier = Modifier.fillMaxWidth())
            Text("Logging adds each food as its own entry, grouped under the meal's name. Amounts changed here apply to " +
                "this time only, unless you save the meal.", style = Type.caption, modifier = Modifier.padding(top = Space.sm))
            Spacer(Modifier.height(Space.xxl))
        }
    }

    if (picking) FoodPickSheet(onPick = { f -> lines += MealLine(f, f.defaultAmount); picking = false }, onDismiss = { picking = false })
    editing?.let { i ->
        val l = lines.getOrNull(i) ?: return@let
        AmountSheet(
            title = l.food.name, unit = l.food.unit, initial = l.amount, preview = { l.food.scaled(it) }, confirmLabel = "Update",
            onConfirm = { a -> lines[i] = l.copy(amount = a); editing = null },
            onDelete = { lines.removeAt(i); editing = null }, deleteLabel = "Remove from meal",
            onDismiss = { editing = null },
        )
    }
}

/** Search your foods in a sheet and pick one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPickSheet(onPick: (Food) -> Unit, onDismiss: () -> Unit) {
    val foods by remember { Graph.db.food().foodsByUse() }.collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    val words = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
    val shown = if (words.isEmpty()) foods else foods.filter { u -> words.all { u.food.name.lowercase().contains(it) } }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.paperHi, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = Space.page).fillMaxHeight(0.85f)) {
            Text("ADD TO MEAL", style = Type.title)
            Spacer(Modifier.height(Space.sm))
            Field(query, { query = it }, "Search your foods", leading = Icons.Filled.Search)
            LazyColumn(Modifier.fillMaxWidth()) {
                items(shown, key = { it.food.id }) { u ->
                    val f = u.food; val m = f.scaled(f.defaultAmount)
                    Row3(f.name, amountLabel(f.defaultAmount, f.unit), "${kcal(m.kcal)} kcal", "${num(m.protein)} g protein", onClick = { onPick(f) })
                    Divider()
                }
                if (shown.isEmpty()) item { Note("No food matches. Add new foods from Add food first.", Modifier.padding(top = Space.lg)) }
                item { Spacer(Modifier.height(Space.xl)) }
            }
        }
    }
}
