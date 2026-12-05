package app.logbook.core

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Daily targets. Calories and protein are ranges (aim between min and max); steps is a floor. */
data class Targets(
    val kcalMin: Double = 2000.0,
    val kcalMax: Double = 2500.0,
    val proteinMin: Double = 100.0,
    val proteinMax: Double = 140.0,
    val steps: Long = 8000,
) {
    fun toPrefs() = listOf(
        Pref("kcal_min", kcalMin.toString()), Pref("kcal_max", kcalMax.toString()),
        Pref("protein_min", proteinMin.toString()), Pref("protein_max", proteinMax.toString()),
        Pref("steps_target", steps.toString()),
    )

    companion object {
        fun from(p: Map<String, String>): Targets {
            val d = Targets()
            return Targets(
                kcalMin = p["kcal_min"]?.toDoubleOrNull() ?: d.kcalMin,
                kcalMax = p["kcal_max"]?.toDoubleOrNull() ?: d.kcalMax,
                proteinMin = p["protein_min"]?.toDoubleOrNull() ?: d.proteinMin,
                proteinMax = p["protein_max"]?.toDoubleOrNull() ?: d.proteinMax,
                steps = p["steps_target"]?.toLongOrNull() ?: d.steps,
            )
        }
    }
}

fun PrefsDao.targets(): Flow<Targets> = all().map { list -> Targets.from(list.associate { it.key to it.value }) }
