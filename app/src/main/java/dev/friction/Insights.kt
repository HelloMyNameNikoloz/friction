package dev.friction

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.time.*
import kotlin.math.*

@Composable
fun ActivityChart(rows: List<Attempt>) {
    var metric by remember { mutableStateOf("Resisted") }
    var selected by remember { mutableIntStateOf(-1) }
    val series =
        (0..23).map { h ->
            val bucket = rows.filter { it.at.local.hour == h }
            when (metric) {
                "Usage" -> bucket.sumOf { it.used } / 60000f
                "Sessions" -> bucket.count { it.granted > 0 }.toFloat()
                else -> bucket.count { it.state == "declined" }.toFloat()
            }
        }
    val max = series.max().coerceAtLeast(1f)
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ready = true }
    val progress by
        animateFloatAsState(
            if (ready) 1f else 0f,
            tween(if (prefs.current.on("motion")) 0 else 520),
        )
    BoxCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("Daily activity", 20, bold = true, m = Modifier.weight(1f))
            if (selected >= 0) T("%02d:00  ·  %.1f".format(selected, series[selected]), 14, mint)
        }
        Choices(listOf("Resisted", "Sessions", "Usage"), metric) { metric = it }
        if (rows.isEmpty()) T("No recorded openings", 15, muted)
        else {
            Row(
                Modifier.fillMaxWidth().height(100.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                series.forEachIndexed { i, v ->
                    Box(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .semantics { contentDescription = "$i:00 $metric $v" }
                            .clickable { selected = i },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier.fillMaxWidth()
                                .height((4 + 96 * v / max * progress).dp)
                                .background(
                                    if (i == selected) ink else if (v > 0) mint else inset,
                                    CircleShape,
                                )
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00", "06", "12", "18", "23").forEach { T(it, 12, muted) }
            }
        }
    }
}

@Composable
fun Stat(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(label, 15, muted, m = Modifier.weight(1f))
        T(value, 17, bold = true)
    }
}

@Composable
fun Insights() {
    val d = data.current
    val periods = listOf("Today", "Yesterday", "Week", "Month", "90 days", "Year", "All time")
    var range by remember { mutableStateOf("Week") }
    Choices(periods, range) { range = it }
    val count = listOf(1, 2, 7, 30, 90, 365, 100000)[periods.indexOf(range)]
    val from = LocalDate.now().minusDays(count - 1L).toString()
    val rows = d.rows.filter { it.day >= from && (range != "Yesterday" || it.day != today) }
    val grants = rows.filter { it.granted > 0 }
    val refused = rows.count { it.state == "declined" }
    val resolved = grants.size + refused
    val used = rows.sumOf { it.used }
    BoxCard {
        T("Recorded use", 16, muted)
        T(usage(rows, d.live && range != "Yesterday"), 46, bold = true)
        Stat("Opening attempts", rows.size.toString())
        Stat("Resisted", "$refused")
        Stat("Resistance rate", if (resolved == 0) "—" else "${100*refused/resolved}%")
        Stat("Granted sessions", grants.size.toString())
        Stat("Time granted", duration(grants.sumOf { it.granted } * 60000L))
        Stat("Extra time requests", rows.count { it.extra }.toString())
        T("Observed intervals only. Gaps in monitoring can lower totals.", 13, muted)
    }
    ActivityChart(rows)
    BoxCard {
        T("Distraction heatmap", 20, bold = true)
        var selected by remember { mutableStateOf("Openings by weekday and hour") }
        val buckets =
            rows.groupingBy { it.at.local.dayOfWeek.value * 24 + it.at.local.hour }.eachCount()
        val max = buckets.values.maxOrNull() ?: 1
        for (i in 1..7) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T(DayOfWeek.of(i).name.take(1), 11, muted, m = Modifier.width(14.dp))
                repeat(24) { h ->
                    val n = buckets[i * 24 + h] ?: 0
                    val label = "${DayOfWeek.of(i)} $h:00  ·  $n"
                    Box(
                        Modifier.weight(1f)
                            .aspectRatio(.65f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (n == 0) inset else mint.copy(.25f + .75f * n / max))
                            .semantics { contentDescription = label }
                            .clickable { selected = label }
                    )
                }
            }
        }
        T(selected, 14, muted)
    }
    if (rows.isNotEmpty())
        BoxCard {
            T("Applications", 20, bold = true)
            rows
                .groupBy { it.pkg }
                .toList()
                .sortedByDescending { it.second.sumOf { a -> a.used } }
                .forEach { (pkg, r) ->
                    Stat(LocalContext.current.title(pkg), duration(r.sumOf { it.used }))
                    LinearProgressIndicator(
                        progress = { r.sumOf { it.used }.toFloat() / used.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = inset,
                    )
                }
        }
    BoxCard {
        T("Mental math", 20, bold = true)
        val correct = rows.sumOf { it.solved }
        val wrong = rows.sumOf { it.errors }
        Stat("Correct", "$correct")
        Stat("Incorrect", "$wrong")
        levels.forEachIndexed { i, name ->
            val group = rows.filter { it.level == i + 1 }
            val n = group.sumOf { it.solved + it.errors }
            if (n > 0)
                Stat(
                    name,
                    "${100*group.sumOf{it.solved}/n}%  ·  ${group.sumOf{it.elapsed}/n/1000}s avg",
                )
        }
    }
    val days = remember(d.days, d.rows) { verified(d.rows, d.days) }
    Trends(days, rows)
    BoxCard {
        T("Time recovered", 20, bold = true)
        val base = days.take(28)
        val comparable =
            days.drop(28).filter {
                it.day.date >= from && it.day.packages == base.first().day.packages
            }
        if (
            base.size < 28 ||
                comparable.isEmpty() ||
                base.map { it.day.packages }.distinct().size != 1
        )
            T(
                "Collecting a baseline · ${base.size} of 28 complete days. Estimates need later comparable days.",
                15,
                muted,
            )
        else {
            val estimate = comparable.sumOf { day ->
                base.filter { it.date.dayOfWeek == day.date.dayOfWeek }.map { it.usage }.average() -
                    day.usage
            }
            T("≈ " + duration(estimate.toLong().coerceAtLeast(0)), 32, mint, true)
            T(
                "Complete days compared with matching weekdays in your first 28 monitored days.",
                14,
                muted,
            )
        }
        var best = 0
        var run = 0
        days.forEachIndexed { i, v ->
            run = if (v.usage > 0) 0 else if (days.getOrNull(i - 1)?.end == v.start) run + 1 else 1
            best = maxOf(run, best)
        }
        Stat("Longest clear streak", "$best d")
        Link("Reports", "Review")
    }
}

@Composable
fun Reports() {
    val d = data.current
    var period by remember { mutableStateOf("Week") }
    Choices(listOf("Week", "Month", "Year"), period) { period = it }
    T(
        when (period) {
            "Week" -> "Your week in review."
            "Month" -> "Your month in review."
            else -> "Your Year in Focus"
        },
        34,
        bold = true,
    )
    val date = LocalDate.now()
    val start =
        when (period) {
            "Week" -> date.minusDays(date.dayOfWeek.value - 1L)
            "Month" -> date.withDayOfMonth(1)
            else -> date.withDayOfYear(1)
        }
    val rows = d.rows.filter { it.day >= start.toString() }
    val cards =
        listOf(
            "Recorded usage" to usage(rows, d.live),
            "Opening attempts" to rows.size.toString(),
            "Times you chose to stop" to rows.count { it.state == "declined" }.toString(),
            "Sessions" to rows.count { it.granted > 0 }.toString(),
            "New awards" to d.wins.count { it.at.local.toLocalDate() >= start }.toString(),
        )
    val pager = rememberPagerState { cards.size }
    HorizontalPager(pager, pageSpacing = 12.dp) { i ->
        BoxCard {
            T(if (period == "Year") "Your Year in Focus" else "$start   —   $date", 16, muted)
            Spacer(Modifier.height(52.dp))
            T(cards[i].second, 56, mint, true)
            T(cards[i].first, 25, bold = true)
            Spacer(Modifier.height(52.dp))
            T("${i+1}  /  ${cards.size}", 15, muted)
        }
    }
    ActivityChart(rows)
}

@Composable
fun Medal(n: Int, won: Boolean, size: Int) {
    val c =
        if (won)
            listOf(
                Color(0xff9faebd),
                mint,
                Color(0xff498ff8),
                Color(0xffa388ee),
                Color(0xffe6b95d),
            )[rarity[n - 1]]
        else muted
    Canvas(Modifier.size(size.dp).semantics { contentDescription = medals[n - 1] }) {
        val r = this.size.minDimension / 2
        val pen = Stroke(r * .055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(i: Int, total: Int, radius: Float): Offset {
            val angle = i * 2 * PI / total - PI / 2
            return center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * r * radius
        }
        val sides = 5 + (n - 1) % 10
        val path = Path()
        repeat(sides) {
            val v = point(it, sides, .94f)
            if (it == 0) path.moveTo(v.x, v.y) else path.lineTo(v.x, v.y)
        }
        path.close()
        if (won) drawPath(path, Brush.linearGradient(listOf(c, Color.White, c, c.copy(.45f))))
        drawPath(path, c, style = pen)
        drawCircle(if (won) c.copy(.9f) else c.copy(.09f), r * .66f)
        val fg = if (won) Color.Black.copy(.7f) else c
        repeat((n - 1) / 10 + 2) { i ->
            rotate(i * 360f / ((n - 1) / 10 + 2)) {
                drawLine(
                    fg,
                    center + Offset(-.13f * r, -.18f * r),
                    center + Offset(.04f * r, -.43f * r),
                    r * .08f,
                    StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
fun Featured(n: Int, win: Award?) {
    BoxCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Medal(n, win != null, 88)
            Column {
                T(ranks[rarity[n - 1]], 14, mint)
                T(medals[n - 1], 20, bold = true)
                T(criteria[n - 1], 14, muted)
                if (win != null) T("${win.from} – ${win.until}", 12, muted)
            }
        }
    }
}

@Composable
fun Achievements() {
    val wins = data.current.wins
    var detail by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf("All") }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Ring(wins.size, 50, 78)
        T("${wins.size} of 50 unlocked", 20, bold = true)
    }
    wins.lastOrNull()?.let { Featured(it.number, it) }
    Choices(listOf("All", "Unlocked", "Locked") + ranks + categories, filter) { filter = it }
    (1..50)
        .filter { n ->
            val won = wins.any { it.number == n }
            filter in
                listOf(
                    "All",
                    if (won) "Unlocked" else "Locked",
                    ranks[rarity[n - 1]],
                    categories[(n - 1) / 10],
                )
        }
        .chunked(3)
        .forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                line.forEach { n ->
                    val won = wins.any { it.number == n }
                    Column(
                        Modifier.weight(1f)
                            .clip(round)
                            .background(panel)
                            .clickable { detail = n }
                            .padding(9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Medal(n, won, 76)
                        T(medals[n - 1], 13, if (won) ink else muted, true, center = true)
                    }
                }
                repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    if (detail > 0)
        androidx.compose.ui.window.Dialog({ detail = 0 }) {
            Featured(detail, wins.find { it.number == detail })
        }
}
