package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HardSoundsTest {
    private val lessons = Institute.parse(File("src/main/assets/sounds.txt").readText())
    private fun of(target: String, heard: String) = HardSounds.lessonOf(target, heard, lessons)?.let { lessons[it].heads.joinToString("/") }

    @Test fun aMistakePointsToItsSoundLesson() {
        assertEquals("p/b", of("pin", "bin")); assertEquals("p/b", of("Park", "bark"))
        assertEquals("f/v", of("van", "fan")); assertEquals("sh/ch", of("ship", "chip"))
        assertEquals("th/t", of("three", "tree")); assertEquals("th/t", of("think", "sink"))
        assertEquals("e/ee", of("met", "meat")); assertEquals("a/e/i", of("sat", "set"))
        assertEquals("a/a", of("hate", "hat")); assertEquals("i/i", of("bit", "bite"))
        assertEquals("ck/ng/nk", of("sing", "sink"))
    }

    @Test fun otherMistakesBlameNoSound() {
        assertEquals(null, of("cat", "cat")); assertEquals(null, of("elephant", "window")); assertEquals(null, of("table", ""))
        assertEquals(null, of("dog", "log"))
    }

    /** كل صف في الدروس: الخلط بين كلمتين منه يجب أن يُنسب إلى صوت من الأصوات. */
    @Test fun mostRowsAreRecognised() {
        val pairs = lessons.flatMapIndexed { k, l -> l.rows.flatMap { r -> r.flatMap { a -> r.filter { it != a }.map { b -> Triple(k, a, b) } } } }
        val same = pairs.count { (k, a, b) -> HardSounds.lessonOf(a, b, lessons) == k }
        val any = pairs.count { (_, a, b) -> HardSounds.lessonOf(a, b, lessons) != null }
        println("rows: own lesson $same, any $any of ${pairs.size}: " + pairs.filter { (k, a, b) -> HardSounds.lessonOf(a, b, lessons) != k }.joinToString { "${it.second}>${it.third}" })
        assertTrue("$same of ${pairs.size}", same * 100 >= pairs.size * 80)
    }

    @Test fun rightWordsCountForTheirClearSounds() {
        val names = HardSounds.inWord("ship", lessons).map { lessons[it].heads.first() }
        assertTrue("sh" in names && "p" in names)
        assertTrue(HardSounds.inWord("cat", lessons).isEmpty())
    }

    @Test fun weakestComesFirstAndNeedsEnoughTries() {
        val log = mapOf("r2" to 2, "w2" to 4, "r5" to 6, "w5" to 3, "r4" to 19, "w4" to 1, "w3" to 1)
        assertEquals(listOf(2, 5), HardSounds.weak(log, lessons.size))
    }
}
