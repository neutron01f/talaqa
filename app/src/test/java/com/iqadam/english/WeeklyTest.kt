package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WeeklyTest {
    @Test fun countersAddUpAndSurviveSaving() {
        val a = Weekly.add(null, mapOf("sec" to 60)); val b = Weekly.add(a, mapOf("sec" to 30, "new" to 2))
        assertEquals(mapOf("sec" to 90, "new" to 2), Weekly.parse(b))
        assertEquals(emptyMap<String, Int>(), Weekly.parse("")); assertEquals(mapOf("x" to 1), Weekly.parse("bad;x=1;y=z"))
    }

    @Test fun weekRunsFromMondayToSunday() {
        val wed = LocalDate.of(2026, 12, 23).toEpochDay(); val w = Weekly.week(wed)
        assertEquals(LocalDate.of(2026, 12, 21), LocalDate.ofEpochDay(w.first)); assertEquals(LocalDate.of(2026, 12, 27), LocalDate.ofEpochDay(w.last))
        assertEquals(w, Weekly.week(w.first)); assertEquals(w, Weekly.week(w.last)); assertEquals(w.first - 7, Weekly.week(wed, 1).first)
    }

    @Test fun changeNamesTheBiggestMoves() {
        val before = mapOf("r1" to 5, "w1" to 5, "r2" to 9, "w2" to 1, "r3" to 1); val now = mapOf("r1" to 8, "w1" to 2, "r2" to 6, "w2" to 4, "r3" to 0, "w3" to 9)
        assertEquals(Triple(1, 50, 80) to Triple(2, 90, 60), Weekly.change(before, now, 5))
        assertEquals(null to null, Weekly.change(emptyMap(), now, 5))
    }
}
