package com.numbernudge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ArithmeticTest {

    @Test fun gradeExactCloseWrong() {
        assertEquals(Verdict.EXACT, Grader.grade(5299, 5299, 10))
        assertEquals(Verdict.CLOSE, Grader.grade(5300, 5299, 10))
        assertEquals(Verdict.CLOSE, Grader.grade(900, 1000, 10))   // exactly 10% off
        assertEquals(Verdict.WRONG, Grader.grade(899, 1000, 10))
        assertEquals(Verdict.WRONG, Grader.grade(50, -50, 10))     // wrong sign
        assertEquals(Verdict.WRONG, Grader.grade(1, 0, 10))
    }

    @Test fun gradeLowTolerances() {
        assertEquals(Verdict.CLOSE, Grader.grade(1010, 1000, 1))   // exactly 1% off
        assertEquals(Verdict.WRONG, Grader.grade(1011, 1000, 1))
        assertEquals(Verdict.EXACT, Grader.grade(1000, 1000, 0))
        assertEquals(Verdict.WRONG, Grader.grade(1001, 1000, 0))   // 0 = exact only
    }

    @Test fun parsesWhatPeopleType() {
        assertEquals(5243L, Grader.parse("5,243"))
        assertEquals(5243L, Grader.parse(" 5 243 "))
        assertEquals(5243L, Grader.parse("₹5243"))
        assertEquals(5200L, Grader.parse("5.2k"))
        assertEquals(-312L, Grader.parse("−312"))
        assertEquals(12L, Grader.parse("=12"))
        assertNull(Grader.parse("abc"))
        assertNull(Grader.parse(""))
        assertNull(Grader.parse(null))
    }

    @Test fun generatedQuestionsAreConsistent() {
        val rnd = Random(42)
        val cfg = QuestionConfig(listOf(2, 3, 4), allowAdd = true, allowSub = true, maxTerms = 4)
        repeat(2000) {
            val q = QuestionGenerator.generate(cfg, rnd)
            // Re-evaluate the displayed text and check it matches the stored answer.
            val tokens = q.text.replace(",", "").split(Regex("\\s+")).filter { it.isNotBlank() }
            var total = tokens[0].toLong()
            var i = 1
            while (i < tokens.size) {
                val n = tokens[i + 1].toLong()
                total = if (tokens[i] == "+") total + n else total - n
                i += 2
            }
            assertEquals(q.text, q.answer, total)
            assertTrue("negative result with + allowed: ${q.text}", q.answer >= 0)
            val count = (tokens.size + 1) / 2
            assertTrue(count in 2..4)
        }
    }

    @Test fun digitSizes() {
        val rnd = Random(1)
        repeat(1000) {
            assertTrue(QuestionGenerator.randomWithDigits(2, rnd) in 10..99)
            assertTrue(QuestionGenerator.randomWithDigits(4, rnd) in 1000..9999)
        }
    }

    @Test fun windows() {
        assertTrue(Window.contains(9, 9, 22))
        assertTrue(!Window.contains(22, 9, 22))
        assertTrue(Window.contains(23, 22, 2))
        assertTrue(Window.contains(1, 22, 2))
        assertTrue(!Window.contains(12, 22, 2))
        assertTrue(Window.contains(5, 7, 7))
    }
}
