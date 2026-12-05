package app.logbook.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

fun today(): Long = LocalDate.now().toEpochDay()
fun Long.asDate(): LocalDate = LocalDate.ofEpochDay(this)

private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val longDayFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)

/** "Today", "Yesterday", or "Tue 25 Nov". */
fun dayLabel(day: Long): String = when (today() - day) {
    0L -> "Today"
    1L -> "Yesterday"
    -1L -> "Tomorrow"
    else -> day.asDate().format(dayFmt)
}
fun longDayLabel(day: Long): String = day.asDate().format(longDayFmt)

/** 12.5 -> "12.5", 40.0 -> "40". */
fun num(v: Double, decimals: Int = 1): String {
    val rounded = Math.round(v * Math.pow(10.0, decimals.toDouble())) / Math.pow(10.0, decimals.toDouble())
    return if (abs(rounded - rounded.roundToLong()) < 1e-9) rounded.roundToLong().toString()
    else String.format(Locale.US, "%.${decimals}f", rounded).trimEnd('0').trimEnd('.')
}

/** 2540.4 -> "2,540". */
fun kcal(v: Double): String = String.format(Locale.US, "%,d", v.roundToLong())
fun steps(v: Long): String = String.format(Locale.US, "%,d", v)

fun amountLabel(amount: Double, unit: String): String = when (unit) {
    "g", "ml" -> "${num(amount)} $unit"
    "piece" -> if (amount == 1.0) "1 piece" else "${num(amount)} pieces"
    "serving" -> if (amount == 1.0) "1 serving" else "${num(amount)} servings"
    else -> "${num(amount)} $unit"
}

/** Estimated one-rep max, Epley (1985): w * (1 + reps / 30). Used only to compare sets. */
fun e1rm(weightKg: Double, reps: Int): Double = if (reps <= 0) 0.0 else weightKg * (1 + reps / 30.0)
