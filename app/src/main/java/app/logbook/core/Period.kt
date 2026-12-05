package app.logbook.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

enum class Span(val label: String, val adjective: String) {
    Day("Day", "Daily"), Week("Week", "Weekly"), Month("Month", "Monthly"), Year("Year", "Yearly")
}

/**
 * A report period: a whole day, Monday–Sunday week, calendar month or calendar year, as epoch days.
 * [upTo] is the last day that has happened, so averages over this week don't count days still ahead.
 */
data class Period(val span: Span, val from: Long, val to: Long) {
    val upTo: Long get() = minOf(to, today())
    val elapsedDays: Int get() = (upTo - from + 1).toInt().coerceAtLeast(0)
    val isCurrent: Boolean get() = today() in from..to

    fun shift(n: Int): Period {
        val a = from.asDate()
        return of(span, when (span) {
            Span.Day -> a.plusDays(n.toLong())
            Span.Week -> a.plusWeeks(n.toLong())
            Span.Month -> a.plusMonths(n.toLong())
            Span.Year -> a.plusYears(n.toLong())
        }.toEpochDay())
    }

    /** "Today", "This week", "Week 47 · 17–23 Nov", "November 2026", "2026". */
    val label: String get() {
        val a = from.asDate(); val b = to.asDate()
        return when (span) {
            Span.Day -> dayLabel(from)
            Span.Week -> if (isCurrent) "This week" else
                "Week ${a.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)} · ${a.format(dm)}–${b.format(dm)}"
            Span.Month -> if (isCurrent) "This month" else a.format(monthFmt)
            Span.Year -> if (isCurrent) "This year" else a.year.toString()
        }
    }

    /** Caps meta lines for the page header, e.g. ["WEEK 49", "30 NOV – 06 DEC", "2026"]. */
    val meta: List<String> get() {
        val a = from.asDate(); val b = to.asDate()
        return when (span) {
            Span.Day -> listOf(a.format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)), a.format(dm), a.year.toString())
            Span.Week -> listOf("Week ${a.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}", "${a.format(dm)} – ${b.format(dm)}", b.year.toString())
            Span.Month -> listOf("Month", a.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)), a.year.toString())
            Span.Year -> listOf("Year", "Jan – Dec", a.year.toString())
        }
    }

    companion object {
        private val dm = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

        fun of(span: Span, anchor: Long): Period {
            val d = anchor.asDate()
            val (a, b) = when (span) {
                Span.Day -> d to d
                Span.Week -> d.minusDays(d.dayOfWeek.value - 1L).let { it to it.plusDays(6) }
                Span.Month -> d.withDayOfMonth(1).let { it to it.plusMonths(1).minusDays(1) }
                Span.Year -> d.withDayOfYear(1).let { it to it.plusYears(1).minusDays(1) }
            }
            return Period(span, a.toEpochDay(), b.toEpochDay())
        }
    }
}

/**
 * The chart buckets for a period: days for a week or month, months for a year.
 * Each bucket is (first day, last day, short label).
 */
fun Period.buckets(): List<Triple<Long, Long, String>> = when (span) {
    Span.Day -> listOf(Triple(from, to, ""))
    Span.Week, Span.Month -> (from..to).map { Triple(it, it, it.asDate().dayOfMonth.toString()) }
    Span.Year -> (0 until 12).map { m ->
        val a: LocalDate = from.asDate().plusMonths(m.toLong())
        Triple(a.toEpochDay(), a.plusMonths(1).minusDays(1).toEpochDay(), a.month.name.take(1))
    }
}

/** Index of the bucket holding today, for the red tick under the chart. */
fun Period.todayBucket(): Int? = buckets().indexOfFirst { today() in it.first..it.second }.takeIf { it >= 0 }

enum class Agg { Sum, Avg }

/** One value per chart bucket from per-day values; buckets with no data are null, not zero. */
fun Period.bucketValues(byDay: Map<Long, Double>, agg: Agg): List<Double?> = buckets().map { (a, b) ->
    val v = (a..b).mapNotNull { byDay[it] }
    when {
        v.isEmpty() -> null
        agg == Agg.Sum -> v.sum()
        else -> v.average()
    }
}

/** Short axis labels for a period's chart: first, middle, last bucket. */
fun Period.axis(): Triple<String, String?, String> {
    val b = buckets()
    return when (span) {
        Span.Year -> Triple("Jan", "Jul", "Dec")
        Span.Week -> Triple("Mon", null, "Sun")
        else -> Triple(b.first().third, b[b.size / 2].third, b.last().third)
    }
}
