package app.logbook

import app.logbook.core.TrackerModule
import app.logbook.feature.food.FoodModule
import app.logbook.feature.steps.StepsModule
import app.logbook.feature.weight.WeightModule
import app.logbook.feature.workout.WorkoutModule

/**
 * Every tracker in the app, in page order (after the Report page) and Report order.
 * Adding a tracker = one new package implementing TrackerModule + one line here
 * (+ its tables in LogbookDb if it stores data).
 */
val modules: List<TrackerModule> = listOf(WorkoutModule, FoodModule, WeightModule, StepsModule)
