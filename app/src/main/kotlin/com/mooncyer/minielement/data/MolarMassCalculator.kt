package com.mooncyer.minielement.data

data class MolarComponent(
    val symbol: String,
    val count: Int,
    val mass: Double,
    val percentage: Double,
)

data class MolarMassResult(
    val totalMass: Double,
    val components: List<MolarComponent>,
)

/**
 * Pure Kotlin recursive-descent parser for chemical formulas.
 * Supports (), [], hydrates separated by `·`, `•`, or `.`, and Unicode subscripts (`₀`–`₉`).
 */
object MolarMassCalculator {

    fun calculate(rawFormula: String, atomicWeights: Map<String, Double>): Result<MolarMassResult> {
        val cleaned = normalize(rawFormula)
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("empty"))
        }
        return try {
            val totalCounts = LinkedHashMap<String, Int>()
            val segments = cleaned.split('·')
            for (seg in segments) {
                val part = seg.trim()
                if (part.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Unexpected separator"))
                }
                val parser = SegmentParser(part, atomicWeights)
                val coef = parser.readOptionalMultiplier()
                if (coef <= 0) return Result.failure(IllegalArgumentException("Invalid multiplier"))
                val counts = parser.parseGroup(closing = null)
                if (counts.isEmpty()) {
                    return Result.failure(IllegalArgumentException(part))
                }
                for ((sym, cnt) in counts) {
                    totalCounts[sym] = (totalCounts[sym] ?: 0) + safeMultiply(cnt, coef)
                }
            }
            var totalMass = 0.0
            for ((sym, cnt) in totalCounts) {
                val w = atomicWeights[sym] ?: return Result.failure(IllegalArgumentException(sym))
                totalMass += w * cnt
            }
            val components = totalCounts.entries.map { (sym, cnt) ->
                val mass = (atomicWeights.getValue(sym)) * cnt
                val pct = if (totalMass > 0.0) mass / totalMass * 100.0 else 0.0
                MolarComponent(symbol = sym, count = cnt, mass = mass, percentage = pct)
            }.sortedByDescending { it.mass }
            Result.success(MolarMassResult(totalMass, components))
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }

    private fun normalize(raw: String): String = buildString(raw.length) {
        for (ch in raw.trim()) {
            when (ch) {
                '₀' -> append('0')
                '₁' -> append('1')
                '₂' -> append('2')
                '₃' -> append('3')
                '₄' -> append('4')
                '₅' -> append('5')
                '₆' -> append('6')
                '₇' -> append('7')
                '₈' -> append('8')
                '₉' -> append('9')
                '•', '.', '*', '∙' -> append('·')
                ' ' , '\t', '\n' -> Unit
                else -> append(ch)
            }
        }
    }

    private fun safeMultiply(a: Int, b: Int): Int {
        val prod = a.toLong() * b.toLong()
        if (prod > 1_000_000L || prod < 0L) {
            throw IllegalArgumentException("Count too large")
        }
        return prod.toInt()
    }

    private class SegmentParser(
        private val input: String,
        private val weights: Map<String, Double>,
    ) {
        private var pos = 0

        fun readOptionalMultiplier(): Int {
            val start = pos
            while (pos < input.length && input[pos].isDigit()) pos++
            if (pos == start) return 1
            val value = input.substring(start, pos).toLongOrNull()
                ?: throw IllegalArgumentException(input.substring(start, pos))
            if (value <= 0L || value > 10_000L) throw IllegalArgumentException(input.substring(start, pos))
            return value.toInt()
        }

        fun parseGroup(closing: Char?): Map<String, Int> {
            val counts = LinkedHashMap<String, Int>()
            while (pos < input.length) {
                val ch = input[pos]
                if (ch == closing) {
                    pos++
                    return counts
                }
                when (ch) {
                    '(' -> {
                        pos++
                        val inner = parseGroup(')')
                        if (inner.isEmpty()) throw IllegalArgumentException("()")
                        val mult = readOptionalMultiplier()
                        merge(counts, inner, mult)
                    }
                    '[' -> {
                        pos++
                        val inner = parseGroup(']')
                        if (inner.isEmpty()) throw IllegalArgumentException("[]")
                        val mult = readOptionalMultiplier()
                        merge(counts, inner, mult)
                    }
                    ')', ']' -> throw IllegalArgumentException(ch.toString())
                    in 'A'..'Z' -> {
                        val sym = readSymbol()
                        if (!weights.containsKey(sym)) {
                            throw IllegalArgumentException(sym)
                        }
                        val mult = readOptionalMultiplier()
                        counts[sym] = (counts[sym] ?: 0) + mult
                        if (counts[sym]!! > 1_000_000) throw IllegalArgumentException("Count too large")
                    }
                    else -> throw IllegalArgumentException(ch.toString())
                }
            }
            if (closing != null) throw IllegalArgumentException("Missing '$closing'")
            return counts
        }

        private fun readSymbol(): String {
            val start = pos++
            if (pos < input.length && input[pos] in 'a'..'z') pos++
            return input.substring(start, pos)
        }

        private fun merge(target: MutableMap<String, Int>, source: Map<String, Int>, mult: Int) {
            for ((k, v) in source) {
                val next = (target[k] ?: 0) + safeMultiply(v, mult)
                if (next > 1_000_000) throw IllegalArgumentException("Count too large")
                target[k] = next
            }
        }
    }
}
