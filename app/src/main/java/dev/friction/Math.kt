package dev.friction

import kotlin.random.Random

sealed class Expr(val value: Int, val label: String) {
    class N(n: Int) : Expr(n, n.toString())

    class Pair(val a: Expr, val op: String, val b: Expr) :
        Expr(
            when (op) {
                "+" -> Math.addExact(a.value, b.value)
                "−" -> Math.subtractExact(a.value, b.value)
                "×" -> Math.multiplyExact(a.value, b.value)
                else -> {
                    require(op == "÷" && a.value % b.value == 0)
                    a.value / b.value
                }
            }.also { require(it > 0) },
            listOf(a, b).joinToString(" $op ") { if (it is N) it.label else "(${it.label})" },
        )
}

class Generator(private val random: Random = Random.Default) {
    private val last = ArrayDeque<String>()

    private fun n(low: Int, high: Int) = Expr.N(random.nextInt(low, high + 1))

    private fun product(low: Int, high: Int, min: Int, max: Int) =
        Expr.Pair(n(low, high), "×", n(min, max))

    private fun quotient(): Expr {
        val d = n(11, 24)
        return Expr.Pair(Expr.N(d.value * n(21, 89).value), "÷", d)
    }

    fun next(level: Int): Expr {
        while (true) {
            val q =
                when (level) {
                    1 -> Expr.Pair(n(24, 60), if (random.nextBoolean()) "+" else "−", n(4, 23))
                    2 ->
                        if (random.nextInt(4) == 0) product(4, 9, 4, 9)
                        else {
                            val b = n(12, 35)
                            val c = n(12, 35)
                            if (b.value == c.value) continue
                            Expr.Pair(Expr.Pair(n(41, 95), "−", b), "+", c)
                        }
                    3 ->
                        when (random.nextInt(3)) {
                            0 -> quotient()
                            1 -> product(13, 28, 12, 19)
                            else -> Expr.Pair(product(23, 49, 4, 9), "+", n(23, 77))
                        }
                    4 ->
                        if (random.nextBoolean())
                            Expr.Pair(product(41, 89, 7, 18), "−", n(103, 264))
                        else Expr.Pair(quotient(), "+", product(13, 39, 6, 13))
                    5 ->
                        Expr.Pair(
                            product(137, 349, 17, 37),
                            if (random.nextBoolean()) "+" else "−",
                            if (random.nextBoolean()) quotient() else product(103, 146, 11, 15),
                        )
                    else -> error("Invalid level")
                }
            if (q.label in last) continue
            last.addLast(q.label)
            if (last.size > 16) last.removeFirst()
            return q
        }
    }
}

data class Demand(val level: Int, val count: Int)

fun demand(
    index: Int,
    progressive: Boolean = true,
    min: Int = 1,
    max: Int = 5,
    questions: Int = 1,
    shield: Int = 0,
) =
    Demand(
        if (shield > 0) 5 else if (progressive) index.coerceIn(min, max) else min,
        maxOf(questions, shield, if (!progressive || index <= 20) 1 else if (index <= 30) 2 else 3),
    )

fun inside(now: Int, start: Int, end: Int) =
    if (start > end) now >= start || now < end else now in start until end
