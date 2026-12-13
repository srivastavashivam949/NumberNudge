package com.numbernudge

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.random.Random

/** Pure logic (no Android APIs) so it can be unit-tested on the JVM. */

data class Question(val text: String, val answer: Long)

data class QuestionConfig(
    val digitSizes: List<Int>,   // subset of 2,3,4
    val allowAdd: Boolean,
    val allowSub: Boolean,
    val maxTerms: Int,           // 2..4 numbers per question
)

object QuestionGenerator {

    fun generate(cfg: QuestionConfig, rnd: Random = Random.Default): Question {
        val sizes = cfg.digitSizes.filter { it in 2..4 }.ifEmpty { listOf(2, 3) }
        val ops = buildList {
            if (cfg.allowAdd) add('+')
            if (cfg.allowSub) add('-')
        }.ifEmpty { listOf('+') }

        val n = rnd.nextInt(2, cfg.maxTerms.coerceIn(2, 4) + 1)
        val nums = MutableList(n) { randomWithDigits(sizes.random(rnd), rnd) }

        // Put the largest number first so subtractions mostly stay positive,
        // like a real budget: start with what you have, then take things away.
        if ('-' in ops) {
            val maxIdx = nums.indices.maxBy { nums[it] }
            nums[0] = nums[maxIdx].also { nums[maxIdx] = nums[0] }
        }

        var total = nums[0].toLong()
        val sb = StringBuilder(fmt(nums[0].toLong()))
        for (i in 1 until n) {
            var op = ops.random(rnd)
            if (op == '-' && total - nums[i] < 0 && '+' in ops) op = '+'
            total = if (op == '+') total + nums[i] else total - nums[i]
            sb.append(if (op == '+') "  +  " else "  −  ").append(fmt(nums[i].toLong()))
        }
        return Question(sb.toString(), total)
    }

    fun randomWithDigits(digits: Int, rnd: Random): Int {
        var lo = 1
        repeat(digits - 1) { lo *= 10 }
        return rnd.nextInt(lo, lo * 10)
    }
}

enum class Verdict { EXACT, CLOSE, WRONG }

object Grader {

    fun grade(given: Long, correct: Long, tolerancePct: Int): Verdict {
        val diff = abs(given - correct)
        if (diff == 0L) return Verdict.EXACT
        if (correct != 0L && diff * 100 <= tolerancePct.toLong() * abs(correct)) return Verdict.CLOSE
        return Verdict.WRONG
    }

    /** Percent off from the correct answer, e.g. 2.4. */
    fun percentOff(given: Long, correct: Long): Double =
        if (correct == 0L) (if (given == 0L) 0.0 else 100.0)
        else abs(given - correct) * 100.0 / abs(correct)

    /**
     * Accepts things people actually type: "5,243", "5243", " 5 243 ", "₹5243",
     * "5.2k", "-312", "−312". Returns null if it isn't a number.
     */
    fun parse(raw: String?): Long? {
        if (raw == null) return null
        var s = raw.trim()
            .replace('−', '-')
            .replace(Regex("[\\s,_'₹$=]"), "")
        if (s.isEmpty()) return null
        var multiplier = 1.0
        if (s.endsWith("k", ignoreCase = true)) {
            multiplier = 1000.0
            s = s.dropLast(1)
        }
        val d = s.toDoubleOrNull() ?: return null
        if (d.isNaN() || d.isInfinite()) return null
        return (d * multiplier).roundToLong()
    }
}

object Window {
    /** Hours are 0..23. start == end means "all day". Supports overnight windows (e.g. 22 → 2). */
    fun contains(hour: Int, start: Int, end: Int): Boolean = when {
        start == end -> true
        start < end -> hour in start until end
        else -> hour >= start || hour < end
    }
}

fun fmt(n: Long): String = "%,d".format(n)
