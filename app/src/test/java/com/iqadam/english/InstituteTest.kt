package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class InstituteTest {
    @Test fun unitsAreCompleteAndOrdered() {
        val units = Course2.parse(File("src/main/assets/lessons.txt").readText())
        assertTrue(units.size >= 15)
        assertEquals(units.map { it.number }, units.map { it.number }.distinct().sorted())
        units.forEach { u ->
            assertTrue("lesson ${u.number}", u.sections.isNotEmpty() && u.quiz.size >= 6)
            u.sections.forEach { s -> s.items.forEach { assertTrue("lesson ${u.number}: ${it.text}", it.kind in "EWS") } }
            u.quiz.forEach { q -> assertTrue("lesson ${u.number}: ${q.q}", q.wrong.isNotEmpty() && (q.wrong + q.answer).distinct().size == q.wrong.size + 1) }
        }
    }

    @Test fun bookPagesKeepColorsAndAllHaveALesson() {
        fun read(f: String) = File("src/main/assets/$f").readText()
        val lessons = read("page_lessons.tsv").lines().filter { it.isNotBlank() }.associate { l -> l.trim().split('\t').let { it[0].toInt() to it[1].toInt() } }
        val pages = Book.parse(read("book.txt"), lessons)
        assertEquals(lessons.keys.sorted(), pages.map { it.id })
        pages.forEach { p -> p.rows.forEach { r ->
            assertTrue("page ${p.id}: ${r.text}", r.tag in "LTHPR")
            assertTrue("page ${p.id}: ${r.text}", r.text.split('|').none { c -> Book.colored(c).first.contains(Regex("\\{[rgbop]:")) })
        } }
        assertEquals("Sat" to listOf(Span(1, 2, 'r')), Book.colored("S{r:a}t"))
    }

    @Test fun homeworkSheetsAcceptTheirModelAnswers() {
        val sheets = Sheets.parse(File("src/main/assets/homework.txt").readText())
        assertTrue(sheets.isNotEmpty())
        sheets.forEach { h -> h.asks.forEach { assertTrue(it.q, it.right(it.model) && !it.right("I do not know")) } }
    }
}
