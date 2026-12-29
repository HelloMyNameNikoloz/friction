package dev.friction

import java.time.*
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    @Test
    fun arithmetic() {
        fun calculate(e: Expr): Long {
            if (e is Expr.N) return e.value.toLong()
            e as Expr.Pair
            val l = calculate(e.a)
            val r = calculate(e.b)
            val v =
                when (e.op) {
                    "+" -> l + r
                    "−" -> l - r
                    "×" -> {
                        assertTrue(l > 1 && r > 1)
                        l * r
                    }
                    else -> {
                        assertEquals(0L, l % r)
                        l / r
                    }
                }
            assertTrue(v in 1..Int.MAX_VALUE.toLong())
            return v
        }
        for (level in 1..5) {
            val gen = Generator(Random(level))
            val recent = ArrayDeque<String>()
            repeat(10000) {
                val q = gen.next(level)
                assertEquals(calculate(q), q.value.toLong())
                assertFalse(q.label in recent)
                assertTrue(q.label.matches(Regex("[0-9+−×÷ ()]+")))
                if (level == 5) assertTrue(q.label.startsWith("(") && "×" in q.label)
                recent.add(q.label)
                if (recent.size > 16) recent.removeFirst()
            }
        }
    }

    @Test
    fun progression() {
        listOf(1, 2, 3, 4, 5, 20, 21, 30, 31, 100).forEachIndexed { i, n ->
            assertEquals(
                Demand(minOf(i + 1, 5), listOf(1, 1, 1, 1, 1, 1, 2, 2, 3, 3)[i]),
                demand(n),
            )
        }
        assertEquals(Demand(4, 2), demand(1, min = 4, questions = 2))
        assertEquals(Demand(5, 3), demand(31, questions = 2))
        assertEquals(Demand(2, 1), demand(31, false, 2))
        assertTrue(inside(0, 1320, 300))
        assertFalse(inside(300, 1320, 300))
    }

    @Test
    fun limits() {
        val rows = listOf(Attempt(pkg = "a", used = 60000), Attempt(pkg = "b", used = 30000))
        assertEquals(30000L, rows.remaining("a", mapOf("shared" to "2")))
        assertEquals(0L, rows.remaining("a", mapOf("budget" to "1")))
    }
}

class AwardTest {
    val days =
        (0..400).map {
            val d = LocalDate.of(2024, 1, 1).plusDays(it.toLong())
            val z = ZoneId.of("Europe/Berlin")
            val t = d.atStartOfDay(z).toInstant().toEpochMilli()
            Day(
                d.toString(),
                "a",
                z.id,
                t,
                d.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli(),
                budgets = true,
                wake = t + 25200000,
                nightStart = 1320,
                nightEnd = 300,
            )
        }
    val rows =
        days.take(28).map {
            Attempt(
                pkg = "a",
                day = it.date,
                at = it.start + 45000000,
                authorized = it.start + 45000000,
                used = 300000,
                granted = 5,
                state = "granted",
            )
        } +
            Attempt(
                pkg = "a",
                day = days.first().date,
                at = days.first().start,
                solved = 1,
                state = "declined",
            )

    private fun check(id: Int) {
        assertEquals(50, medals.distinct().size)
        assertEquals(50, criteria.size)
        assertEquals(50, rarity.size)
        assertEquals(1, evaluate(rows, days).count { it.number == id })
        assertFalse(
            evaluate(emptyList(), days.map { it.copy(valid = false) }).any { it.number == id }
        )
        assertFalse(
            evaluate(emptyList(), days.map { it.copy(packages = "") }).any { it.number == id }
        )
    }

    @Test
    fun boundary() {
        assertFalse(evaluate(emptyList(), days.take(364)).any { it.number == 50 })
        assertTrue(evaluate(emptyList(), days.take(365)).any { it.number == 50 })
        assertFalse(evaluate(emptyList(), days.take(364) + days.first()).any { it.number == 50 })
        assertFalse(evaluate(emptyList(), days).any { it.number in 31..35 })
    }

    @Test fun award1() = check(1)

    @Test fun award2() = check(2)

    @Test fun award3() = check(3)

    @Test fun award4() = check(4)

    @Test fun award5() = check(5)

    @Test fun award6() = check(6)

    @Test fun award7() = check(7)

    @Test fun award8() = check(8)

    @Test fun award9() = check(9)

    @Test fun award10() = check(10)

    @Test fun award11() = check(11)

    @Test fun award12() = check(12)

    @Test fun award13() = check(13)

    @Test fun award14() = check(14)

    @Test fun award15() = check(15)

    @Test fun award16() = check(16)

    @Test fun award17() = check(17)

    @Test fun award18() = check(18)

    @Test fun award19() = check(19)

    @Test fun award20() = check(20)

    @Test fun award21() = check(21)

    @Test fun award22() = check(22)

    @Test fun award23() = check(23)

    @Test fun award24() = check(24)

    @Test fun award25() = check(25)

    @Test fun award26() = check(26)

    @Test fun award27() = check(27)

    @Test fun award28() = check(28)

    @Test fun award29() = check(29)

    @Test fun award30() = check(30)

    @Test fun award31() = check(31)

    @Test fun award32() = check(32)

    @Test fun award33() = check(33)

    @Test fun award34() = check(34)

    @Test fun award35() = check(35)

    @Test fun award36() = check(36)

    @Test fun award37() = check(37)

    @Test fun award38() = check(38)

    @Test fun award39() = check(39)

    @Test fun award40() = check(40)

    @Test fun award41() = check(41)

    @Test fun award42() = check(42)

    @Test fun award43() = check(43)

    @Test fun award44() = check(44)

    @Test fun award45() = check(45)

    @Test fun award46() = check(46)

    @Test fun award47() = check(47)

    @Test fun award48() = check(48)

    @Test fun award49() = check(49)

    @Test fun award50() = check(50)
}

class HistoryTest {
    @Test
    fun rates() {
        val pending = Attempt(pkg = "a")
        assertNull(listOf(pending).rate())
        assertEquals(
            50.0,
            listOf(pending, pending.copy(state = "declined"), pending.copy(state = "granted"))
                .rate()!!,
            0.01,
        )
        assertEquals(20L, listOf(10L, 30L).median())
    }

    @Test
    fun boundaries() {
        val days = AwardTest().days
        val limits =
            mapOf(
                4 to 1,
                5 to 1,
                6 to 7,
                8 to 1,
                9 to 3,
                10 to 7,
                11 to 1,
                12 to 1,
                13 to 1,
                14 to 2,
                15 to 3,
                16 to 7,
                17 to 14,
                18 to 21,
                19 to 30,
                20 to 90,
                21 to 1,
                22 to 3,
                23 to 7,
                24 to 14,
                25 to 30,
                26 to 2,
                27 to 4,
                28 to 8,
                29 to 31,
                30 to 31,
                36 to 1,
                37 to 7,
                38 to 7,
                39 to 7,
                41 to 3,
                42 to 7,
                43 to 14,
                44 to 30,
                45 to 100,
                46 to 7,
                47 to 28,
                48 to 7,
                49 to 30,
                50 to 365,
            )
        for ((id, n) in limits) {
            for (delta in -1..1) assertEquals(
                "Award $id at $delta",
                delta >= 0,
                evaluate(emptyList(), days.take(n + delta)).any { it.number == id },
            )
        }
    }

    @Test
    fun comparableSets() {
        val input = AwardTest()
        val days = input.days.take(35)
        assertFalse(
            evaluate(input.rows, days.take(34) + days.last().copy(packages = "b")).any {
                it.number == 31
            }
        )
        assertFalse(
            evaluate(input.rows, days.map { it.copy(budgets = false) }).any { it.number == 4 }
        )
        assertFalse(
            evaluate(input.rows, days.map { it.copy(nightStart = 120, nightEnd = 121) }).any {
                it.number == 26
            }
        )
    }
}
