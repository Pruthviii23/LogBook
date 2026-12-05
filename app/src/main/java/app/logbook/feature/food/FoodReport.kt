package app.logbook.feature.food

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.logbook.Graph
import app.logbook.core.*
import app.logbook.design.*

@Composable
internal fun FoodReport(period: Period, onOpen: () -> Unit) {
    val entries by remember(period) { Graph.db.food().entriesBetween(period.from, period.to) }.collectAsStateWithLifecycle(null)
    val t by remember { Graph.db.prefs().targets() }.collectAsStateWithLifecycle(Targets())
    val list = entries ?: return Panel { Text(" ", style = Type.numLarge) }

    Panel(onClick = onOpen) {
        if (period.span == Span.Day) {
            RangeMeter("Calories", list.sumOf { it.kcal }, t.kcalMin, t.kcalMax, "kcal", ::kcal)
            Spacer(Modifier.height(Space.lg))
            RangeMeter("Protein", list.sumOf { it.protein }, t.proteinMin, t.proteinMax, "g") { num(it, 0) }
            val items = groupEntries(list)
            if (items.isNotEmpty()) {
                Spacer(Modifier.height(Space.md))
                Cap("What you ate")
                items.forEach { item ->
                    val (name, k, p) = when (item) {
                        is DayItem.MealBlock -> Triple(item.name.uppercase(), item.kcal, item.protein)
                        is DayItem.Single -> Triple(item.e.name, item.e.kcal, item.e.protein)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text(name, style = if (item is DayItem.MealBlock) Type.num else Type.body, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${kcal(k)} kcal · ${num(p, 0)} g", style = Type.numSmall, modifier = Modifier.padding(start = Space.sm))
                    }
                }
            } else Text("Nothing logged.", style = Type.numSmall, modifier = Modifier.padding(top = Space.sm))
        } else {
            val byDay = list.groupBy { it.day }
            val kcalByDay = byDay.mapValues { (_, v) -> v.sumOf { it.kcal } }
            val protByDay = byDay.mapValues { (_, v) -> v.sumOf { it.protein } }
            val logged = byDay.size
            val avgK = kcalByDay.values.average().takeIf { logged > 0 }
            val avgP = protByDay.values.average().takeIf { logged > 0 }
            val inRange = kcalByDay.values.count { it in t.kcalMin..t.kcalMax }
            fun tone(v: Double?, lo: Double, hi: Double) = when { v == null -> Palette.ink; v > hi -> Palette.red; v >= lo -> Palette.good; else -> Palette.ink }
            Row {
                Stat("Avg kcal", avgK?.let(::kcal) ?: "–", Modifier.weight(1f), tone(avgK, t.kcalMin, t.kcalMax), sub = "per logged day")
                Stat("Avg protein", avgP?.let { "${num(it, 0)} g" } ?: "–", Modifier.weight(1f), tone(avgP, t.proteinMin, t.proteinMax))
                Stat("Kcal in range", if (logged == 0) "–" else "$inRange / $logged", Modifier.weight(1f), sub = "logged days")
            }
            Spacer(Modifier.height(Space.md))
            Bars(period.bucketValues(kcalByDay, Agg.Avg), bandFrom = t.kcalMin, bandTo = t.kcalMax, highlight = period.todayBucket(),
                color = { v -> tone(v, t.kcalMin, t.kcalMax) })
            val (a, m, b) = period.axis(); AxisLabels(a, b, m)
            Text(if (period.span == Span.Year) "Average kcal per day, by month · dots are your range" else "Kcal per day · dots are your range",
                style = Type.caption, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
