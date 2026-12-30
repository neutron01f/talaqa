package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CourseTest {
    private val lessons = Course.parse(File("src/main/assets/a1.txt").readText())

    @Test fun thirtyCompleteLessons() {
        assertEquals(30, lessons.size)
        lessons.forEach { l ->
            assertEquals(l.title, 8, l.words.size); assertEquals(l.title, 6, l.sentences.size); assertEquals(l.title, 3, l.questions.size)
            assertTrue(l.title, l.explain.isNotBlank() && l.reading.isNotBlank() && l.task.isNotBlank())
            l.questions.forEach { q -> assertEquals(3, (q.wrong + q.answer).distinct().size) }
            assertEquals(l.title, 8, l.words.map { it.ar }.distinct().size)
        }
    }

    @Test fun nextLessonOpensRightAfterThePrevious() {
        assertTrue(Course.open(0, 0))
        assertFalse(Course.open(1, 0))
        assertTrue(Course.open(1, 1))
        assertTrue(Course.open(0, 1))
    }

    @Test fun reviewIntervalsGrowAndResetOnMistake() {
        var c = Course.review(null, true, 10); assertEquals(11, c.due)
        c = Course.review(c, true, c.due); assertEquals(13, c.due)
        c = Course.review(c, false, c.due); assertEquals(Course.Card(0, 14), c)
        assertTrue(Course.passed(8, 10)); assertFalse(Course.passed(7, 10))
    }

    @Test fun sentenceMatching() {
        assertEquals(100, Course.match("I can't understand.", "i cannot understand"))
        assertTrue(Course.match("I live in Baghdad.", "I leave in Baghdad") >= 70)
        assertTrue(Course.match("I live in Baghdad.", "good morning") < 30)
    }
}
