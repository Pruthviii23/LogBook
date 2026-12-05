package app.logbook.core

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * One-time import of the bundled seed files (from the repo's data/ folder) on first launch.
 * Every file is optional: a build without data/ just starts empty.
 */
object Seed {
    private const val KEY = "seeded_v1"
    private const val TAG = "Seed"

    suspend fun runOnce(context: Context, db: LogbookDb) {
        if (db.prefs().get(KEY) != null) return
        val assets = context.assets
        fun read(name: String): List<Map<String, String>> =
            runCatching { assets.open(name).bufferedReader().use { Csv.parse(it.readText()) } }.getOrElse { emptyList() }

        db.withTransaction {
            read("targets.csv").let { rows ->
                if (rows.isNotEmpty()) db.prefs().put(rows.map { Pref(it.getValue("key"), it.getValue("value")) })
            }

            read("exercises.csv").forEach {
                db.workouts().insertExercise(Exercise(name = it.getValue("name"), muscleGroup = it["group"].orEmpty()))
            }
            var order = 0L
            val sets = read("workout_sets.csv").mapNotNull { r ->
                val name = r.getValue("exercise")
                val ex = db.workouts().exerciseByName(name)
                    ?: db.workouts().insertExercise(Exercise(name = name, muscleGroup = "")).let { db.workouts().exerciseByName(name) }
                    ?: return@mapNotNull null
                val day = LocalDate.parse(r.getValue("date"))
                WorkoutSet(
                    day = day.toEpochDay(), exerciseId = ex.id,
                    weightKg = r.getValue("weight_kg").toDouble(), reps = r.getValue("reps").toInt(),
                    createdAt = millis(day, LocalTime.of(18, 0)) + order++ * 1000,
                )
            }
            db.workouts().insertSets(sets)

            read("foods.csv").forEach { r ->
                db.food().insertFood(
                    Food(
                        name = r.getValue("name"), kind = r["kind"] ?: "item",
                        per = r.getValue("per").toDouble(), unit = r.getValue("unit"),
                        kcal = r.getValue("kcal").toDouble(), protein = r.getValue("protein_g").toDouble(),
                        carbs = r["carbs_g"]?.toDoubleOrNull(), fat = r["fat_g"]?.toDoubleOrNull(),
                        fiber = r["fiber_g"]?.toDoubleOrNull(),
                        defaultAmount = r.getValue("default_amount").toDouble(), notes = r["notes"].orEmpty(),
                    )
                )
            }
            order = 0
            val entries = read("food_log.csv").map { r ->
                val day = LocalDate.parse(r.getValue("date"))
                val name = r.getValue("food")
                val meal = r["meal"]?.takeIf { it.isNotBlank() }
                FoodEntry(
                    mealName = meal,
                    // Rows of the same meal on the same day share a group, so they show as one meal again.
                    mealGroup = meal?.let { day.toEpochDay() * 1_000_000 + (it.lowercase().hashCode().toLong() and 0xFFFFF) },
                    day = day.toEpochDay(),
                    createdAt = millis(day, LocalTime.parse(r.getValue("time"))) + order++ * 1000,
                    foodId = db.food().foodByName(name)?.id,
                    name = name, amount = r.getValue("amount").toDouble(), unit = r.getValue("unit"),
                    kcal = r.getValue("kcal").toDouble(), protein = r.getValue("protein_g").toDouble(),
                    carbs = r["carbs_g"]?.toDoubleOrNull(), fat = r["fat_g"]?.toDoubleOrNull(),
                )
            }
            db.food().insertEntries(entries)

            read("meals.csv").groupBy { it.getValue("meal") }.forEach { (meal, rows) ->
                val id = db.food().insertMeal(Meal(name = meal))
                db.food().insertMealItems(rows.mapIndexedNotNull { i, r ->
                    db.food().foodByName(r.getValue("food"))?.let { f -> MealItem(mealId = id, foodId = f.id, amount = r.getValue("amount").toDouble(), position = i) }
                })
            }

            db.weight().upsertAll(read("weight.csv").map {
                val d = LocalDate.parse(it.getValue("date"))
                BodyWeight(d.toEpochDay(), it.getValue("weight_kg").toDouble(), millis(d, LocalTime.of(8, 0)))
            })

            db.steps().upsert(read("steps.csv").map {
                StepDay(LocalDate.parse(it.getValue("date")).toEpochDay(), it.getValue("steps").toLong(), "import")
            })

            db.prefs().put(listOf(Pref(KEY, System.currentTimeMillis().toString())))
            Log.i(TAG, "seeded: ${sets.size} sets, ${entries.size} food entries")
        }
    }

    private fun millis(d: LocalDate, t: LocalTime) =
        LocalDateTime.of(d, t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
