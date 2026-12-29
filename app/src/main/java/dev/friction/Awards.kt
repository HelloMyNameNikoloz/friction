package dev.friction

import java.time.*

val medals =
    ("First Pause|Second Thoughts|Short and Sweet|Enough for Today|A Little Space|No Seconds|The First No|Intentional|Self Control|A Different Choice|" +
            "Deep Breath|Half a Day|One Clear Day|Forty-Eight|Three Days of Clarity|A Week of Freedom|Two Weeks Free|Twenty-One|A Month Reclaimed|Untouchable|" +
            "Good Morning|A Quiet Start|Morning Person|Before the World|Master of Mornings|Good Night|Quiet Evenings|Peaceful Week|Moonlight|Sun and Moon|" +
            "A Small Change|One Quarter Back|Half the Habit|Three Quarters Free|Almost There|Under an Hour|Thirty Minutes|Fifteen Minutes|Five Minutes|A New Normal|" +
            "Within Limits|Keeping Promises|Consistent|Disciplined|Hundred Days|Offline Weekend|Four Quiet Weekends|No Temptation|Digital Independence|Frictionless")
        .split("|")
val rarity = "00000101120111223344011230123401234012340123423344".map { it.digitToInt() }
val ranks = listOf("Common", "Uncommon", "Rare", "Epic", "Legendary")
val categories = listOf("Choices", "Clarity", "Rhythm", "Reduction", "Consistency")
val criteria =
    listOf(
        "Leave a protected app voluntarily.",
        "Solve, then decline a session.",
        "Only sessions of five minutes or less, without extensions, for a day.",
        "Stay within all budgets for a day.",
        "Four clear waking hours.",
        "Seven days without requesting extra time.",
        "Resist the first opening of a day.",
        "Up to three attempts in a day.",
        "Up to three attempts daily for three days.",
        "Up to three attempts daily for a week.",
        "Six clear waking hours.",
        "Twelve clear hours.",
    ) +
        listOf(1, 2, 3, 7, 14, 21, 30, 90).map { "Zero protected use for $it full day(s)." } +
        listOf(1, 3, 7, 14, 30).map {
            "Keep the first ${if(it<14)60 else 90} minutes clear for $it morning(s)."
        } +
        listOf(1, 3, 7, 30).map { "Keep Night Shield clear for $it night(s)." } +
        "Thirty clear nights and 90-minute mornings." +
        listOf(10, 25, 50, 75, 90).map {
            "Reduce use by $it% over seven days against your baseline."
        } +
        listOf(
            "Under one hour in a day.",
            "Under 30 minutes daily for a week.",
            "Under 15 minutes daily for a week.",
            "Under five minutes daily for a week.",
            "Reduce use by 75% over 30 days.",
        ) +
        listOf(3, 7, 14, 30, 100).map { "Stay within all budgets for $it days." } +
        listOf(
            "A weekend without protected use.",
            "Four consecutive clear weekends.",
            "Seven days with no attempts or use.",
            "Thirty days with no attempts or use.",
            "Under 15 minutes daily for 365 days, including 100 clear days.",
        )

data class Verified(val day: Day, val rows: List<Attempt>) {
    val date = LocalDate.parse(day.date)
    val zone = ZoneId.of(day.zone)
    val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val full = day.valid && day.packages.isNotEmpty() && day.start <= start && day.through >= end
    val usage = rows.sumOf { it.used }

    fun free(from: Long, to: Long) = rows.none {
        it.used > 0 && it.authorized < to && it.authorized + it.granted * 60000L > from
    }

    fun at(min: Int) =
        date.atStartOfDay().plusMinutes(min.toLong()).atZone(zone).toInstant().toEpochMilli()

    fun morning(minutes: Int) =
        day.wake in start until end &&
            day.wake + minutes * 60000L <= end &&
            free(day.wake, day.wake + minutes * 60000L)

    fun night(previous: Verified?): Boolean {
        val s = day.nightStart
        val e = day.nightEnd
        if (s < 0 || (1440 + e - s) % 1440 < 240) return false
        if (s < e) return free(at(s), at(e))
        return previous != null &&
            previous.day.nightStart == s &&
            previous.day.nightEnd == e &&
            previous.free(previous.at(s), start) &&
            free(start, at(e))
    }

    fun gap(waking: Boolean): Long {
        var mark = if (waking) at(420) else start
        val stop = if (waking) at(1320) else end
        var best = 0L
        for (a in rows.filter { it.used > 0 }.sortedBy { it.authorized }) {
            best = maxOf(best, minOf(stop, a.authorized) - mark)
            mark = maxOf(mark, a.authorized + a.granted * 60000L)
        }
        return maxOf(best, stop - mark)
    }
}

fun verified(rows: List<Attempt>, days: List<Day>): List<Verified> {
    val grouped = rows.groupBy { it.day }
    return days
        .distinctBy { it.date }
        .sortedBy { it.date }
        .map { Verified(it, grouped[it.date].orEmpty()) }
        .filter { it.full }
}

fun evaluate(rows: List<Attempt>, days: List<Day>): List<Award> {
    val result = mutableMapOf<Int, Award>()
    fun award(n: Int, date: String, from: String = date) {
        result.getOrPut(n) { Award(n, from = from, until = date) }
    }
    val first = rows.groupBy { it.day }.mapValues { it.value.minBy { a -> a.at }.id }
    rows
        .filter { it.state == "declined" }
        .forEach {
            award(1, it.day)
            if (it.needed == it.solved) award(2, it.day)
            if (first[it.day] == it.id) award(7, it.day)
        }
    val run = mutableListOf<Verified>()
    val mornings = mutableListOf<Boolean>()
    val nights = mutableListOf<Boolean>()
    for (v in verified(rows, days)) {
        val date = v.day.date
        val last = run.lastOrNull()
        if (
            last?.end != v.start ||
                last.day.zone != v.day.zone ||
                last.day.packages != v.day.packages
        ) {
            run.clear()
            mornings.clear()
            nights.clear()
        }
        nights += v.night(run.lastOrNull())
        mornings += v.morning(90)
        run += v
        fun give(n: Int, len: Int = 1) {
            award(n, date, run[run.size - len].day.date)
        }
        fun streak(n: Int, len: Int, test: (Verified) -> Boolean) {
            if (run.size >= len && run.takeLast(len).all(test)) give(n, len)
        }
        if (v.rows.any { it.granted > 0 } && v.rows.none { it.extra || it.granted > 5 }) give(3)
        if (v.gap(true) >= 14400000) give(5)
        if (v.gap(true) >= 21600000) give(11)
        if (v.gap(false) >= 43200000) give(12)
        streak(6, 7) { it.rows.none { a -> a.extra } }
        listOf(1, 3, 7).forEachIndexed { i, n -> streak(8 + i, n) { it.rows.size <= 3 } }
        listOf(1, 2, 3, 7, 14, 21, 30, 90).forEachIndexed { i, n ->
            streak(13 + i, n) { it.usage == 0L }
        }
        listOf(1, 3, 7, 14, 30).forEachIndexed { i, n ->
            streak(21 + i, n) { it.morning(if (n < 14) 60 else 90) }
        }
        listOf(1, 3, 7, 30).forEachIndexed { i, n ->
            if (run.size >= n && nights.takeLast(n).all { it }) give(26 + i, n)
        }
        if (run.size >= 30 && nights.takeLast(30).all { it } && mornings.takeLast(30).all { it })
            give(30, 30)
        for (len in listOf(7, 30)) if (run.size >= 28 + len) {
            val baseline = run.take(28).sumOf { it.usage }
            val actual = run.takeLast(len).sumOf { it.usage }
            if (baseline >= 28 * 60000L)
                (if (len == 7) listOf(10, 25, 50, 75, 90) else listOf(75)).forEachIndexed {
                    i,
                    percent ->
                    if (actual * 2800 <= baseline * len * (100 - percent))
                        give(if (len == 7) 31 + i else 40, len)
                }
        }
        listOf(60, 30, 15, 5).forEachIndexed { i, n ->
            streak(36 + i, if (i == 0) 1 else 7) { it.usage < n * 60000L }
        }
        listOf(1, 3, 7, 14, 30, 100).forEachIndexed { i, n ->
            streak(if (i == 0) 4 else 40 + i, n) { it.day.budgets && it.day.within }
        }
        if (v.date.dayOfWeek == DayOfWeek.SUNDAY) {
            streak(46, 2) { it.usage == 0L }
            streak(47, 23) { it.date.dayOfWeek.value < 6 || it.usage == 0L }
        }
        listOf(7, 30).forEachIndexed { i, n ->
            streak(48 + i, n) { it.usage == 0L && it.rows.isEmpty() }
        }
        if (run.size >= 365 && run.takeLast(365).count { it.usage == 0L } >= 100)
            streak(50, 365) { it.usage < 900000 }
    }
    return result.values.toList()
}
