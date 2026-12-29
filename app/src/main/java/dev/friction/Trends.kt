package dev.friction

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.time.*
import kotlin.math.*

data class Sample(val day: LocalDate, val value: Double?, val label: String)

fun List<Attempt>.rate(): Double? {
    val n = count { it.state == "declined" }
    val resolved = n + count { it.state == "granted" }
    return if (resolved == 0) null else 100.0 * n / resolved
}

fun List<Long>.median(): Long? {
    if (isEmpty()) return null
    val sorted = sorted()
    return (sorted[(size - 1) / 2] + sorted[size / 2]) / 2
}

@Composable
fun Trends(days: List<Verified>, rows: List<Attempt>) {
    val d = data.current
    val history = remember(d.rows) { d.rows.groupBy { it.day } }
    val complete = remember(days) { days.associateBy { it.date } }
    var metric by remember { mutableStateOf("Attempts") }
    var period by remember { mutableIntStateOf(7) }
    var tip by remember(metric, period) { mutableStateOf("") }
    val samples =
        remember(metric, period, history, complete) {
            (period - 1 downTo 0).map { i ->
                val date = LocalDate.now().minusDays(i.toLong())
                val group = history[date.toString()].orEmpty()
                val day = complete[date]
                val value =
                    when (metric) {
                        "Usage" -> day?.usage?.div(60000.0)
                        "Resistance" -> group.rate()
                        "Accuracy" ->
                            group
                                .sumOf { it.solved + it.errors }
                                .takeIf { it > 0 }
                                ?.let { 100.0 * group.sumOf { it.solved } / it }
                        "Attempts" ->
                            if (day != null || group.isNotEmpty()) group.size.toDouble() else null
                        "Budget" ->
                            if (day?.day?.budgets == true) if (day.day.within) 1.0 else 0.0
                            else null
                        else -> if (day == null) null else if (day.usage == 0L) 1.0 else 0.0
                    }
                Sample(date, value, "$date  ·  " + (value?.let { "%.1f".format(it) } ?: "—"))
            }
        }
    BoxCard {
        T("Trends", 20, bold = true)
        Choices(
            listOf("Attempts", "Usage", "Resistance", "Accuracy", "Budget", "Clear days"),
            metric,
        ) {
            metric = it
        }
        Choices(listOf("7", "30", "365"), period.toString()) { period = it.toInt() }
        val peak = samples.mapNotNull { it.value }.maxOrNull()?.coerceAtLeast(1.0)
        if (peak == null) T("No comparable records", 15, muted)
        else if (period == 365) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val offset = samples.first().day.dayOfWeek.value - 1
                (List<Sample?>(offset) { null } + samples).chunked(7).forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        week.forEach { cell ->
                            val color =
                                when {
                                    cell == null -> Color.Transparent
                                    cell.value == null -> inset
                                    else -> mint.copy((.17 + .83 * cell.value / peak).toFloat())
                                }
                            Box(
                                Modifier.size(18.dp)
                                    .background(color, RoundedCornerShape(4.dp))
                                    .semantics { contentDescription = cell?.label.orEmpty() }
                                    .clickable { tip = cell?.label.orEmpty() }
                            )
                        }
                    }
                }
            }
        } else {
            val c = mint
            Box(Modifier.fillMaxWidth().height(116.dp)) {
                Canvas(Modifier.matchParentSize().padding(vertical = 8.dp)) {
                    var previous: Offset? = null
                    samples.forEachIndexed { i, s ->
                        val point =
                            s.value?.let {
                                Offset(
                                    (i + .5f) * size.width / period,
                                    size.height * (1 - it / peak).toFloat(),
                                )
                            }
                        if (point != null) {
                            previous?.let { drawLine(c, it, point, 2.dp.toPx(), StrokeCap.Round) }
                            drawCircle(c, 3.dp.toPx(), point)
                        }
                        previous = point
                    }
                }
                Row(Modifier.matchParentSize()) {
                    samples.forEach { v ->
                        Box(
                            Modifier.weight(1f)
                                .fillMaxHeight()
                                .semantics { contentDescription = v.label }
                                .clickable { tip = v.label }
                        )
                    }
                }
            }
        }
        T(tip.ifEmpty { "${samples.first().day}  –  ${samples.last().day}" }, 14, muted)
        T(
            when (metric) {
                "Usage" -> "Minutes on complete days"
                "Resistance",
                "Accuracy" -> "Percent of resolved events"
                "Budget",
                "Clear days" -> "1 = met · 0 = missed"
                else -> "Openings per day"
            },
            13,
            muted,
        )
    }
    val sessions = rows.filter { it.granted > 0 }
    if (sessions.isNotEmpty())
        BoxCard {
            T("Session lengths", 20, bold = true)
            sessions
                .groupBy { it.granted }
                .toSortedMap()
                .forEach { (n, list) ->
                    Stat("$n min", list.size.toString())
                    LinearProgressIndicator(
                        progress = { list.size.toFloat() / sessions.size },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = inset,
                    )
                }
            Stat("Median recorded", duration(sessions.map { it.used }.median()!!))
            Stat("Mean recorded", duration(sessions.sumOf { it.used } / sessions.size))
            Stat(
                "Declined after solving",
                rows.count { it.state == "declined" && it.solved == it.needed }.toString(),
            )
            Stat(
                "Reopened within a minute",
                rows
                    .groupBy { it.pkg }
                    .values
                    .sumOf { it.zipWithNext().count { (a, b) -> b.at - a.at < 60000 } }
                    .toString(),
            )
        }
}
