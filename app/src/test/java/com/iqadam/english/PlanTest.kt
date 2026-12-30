package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlanTest {
    @Test fun stepsOpenInOrder() {
        val done = listOf(true, false, false)
        assertEquals(1, Plan.current(done)); assertTrue(Plan.open(1, done)); assertFalse(Plan.open(2, done))
        assertEquals(2, Plan.current(listOf(true, true)))
    }

    @Test fun fourteenSoundLessons() {
        val s = Institute.parse(File("src/main/assets/sounds.txt").readText())
        assertEquals(14, s.size)
        s.forEach { l ->
            assertEquals(l.title, 5, l.rows.size); assertEquals(l.title, 3, l.sentences.size)
            l.rows.forEach { row ->
                assertEquals(l.title, l.heads.size, row.distinct().size)
                // الحرف المميَّز بالأحمر موجود في كلمته
                row.forEachIndexed { i, w -> if (w != "Bore" && w != "Curd" && w != "Stir" && w != "Burn" && w != "Bird" && w != "Fir") assertTrue("${l.title} $w", w.lowercase().contains(l.heads[i])) }
            }
        }
    }

    @Test fun weekOfDayAndWordCount() {
        assertEquals(listOf(false, false, false, false, true, false, true), Plan.week(setOf(98L, 100L, 50L), 100))
        assertEquals("b", Plan.ofDay(listOf("a", "b", "c"), 4))
        assertEquals(4, Plan.spoken(" I  am from Iraq "))
        assertEquals(0, Plan.spoken(""))
    }
}
