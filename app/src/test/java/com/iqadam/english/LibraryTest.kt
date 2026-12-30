package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LibraryTest {
    @Test fun storiesAreComplete() {
        val s = Library.stories(File("src/main/assets/stories.txt").readText())
        assertTrue(s.size >= 100)
        assertEquals(s.size, s.map { it.title }.distinct().size)
        (1..5).forEach { l -> assertTrue("level $l", s.count { it.level == l } >= 20) }
        s.forEach { assertTrue(it.title, it.parts.size >= 4 && it.parts.all { p -> p.first.isNotBlank() && p.second.isNotBlank() }) }
    }

    @Test fun talksAreLongAndHaveSpeakers() {
        val t = Library.talks(File("src/main/assets/talks.txt").readText())
        assertTrue(t.size >= 100)
        assertEquals(t.size, t.map { it.title }.distinct().size)
        (1..5).forEach { l -> assertTrue("level $l", t.count { it.level == l } >= 20) }
        assertTrue(t.all { it.kind == "نقاش" || it.kind == "محادثة" })
        t.forEach { assertTrue(it.title, it.lines.size >= 10 && it.lines.map { l -> l.who }.distinct().size >= 2) }
    }

    @Test fun ladderOpensByFinishing() {
        val levels = List(20) { 1 } + List(20) { 2 }
        val done = MutableList(40) { false }
        assertEquals(1, Library.unlocked(levels, done)); assertEquals(0, Library.next(levels, done))
        repeat(10) { done[it] = true }
        assertEquals(2, Library.unlocked(levels, done)); assertEquals(10, Library.next(levels, done))
    }

    @Test fun almostEveryWordHasAMeaning() {
        fun read(f: String) = File("src/main/assets/$f").readText()
        val own = Course.parse(read("a1.txt")).flatMap { it.words }.associate { it.en.lowercase() to it.ar } +
            Words.parse(read("words.tsv")).flatMap { it.words }.associate { it.en.lowercase() to it.ar }
        val dict = own + Library.glossary(read("glossary.tsv"))
        val text = Library.stories(read("stories.txt")).flatMap { it.parts.map { p -> p.first } } +
            Library.talks(read("talks.txt")).flatMap { it.lines.map { l -> l.en } }
        val words = text.flatMap { t -> Library.wordRanges(t).map { t.substring(it) } }.distinct()
        val missing = words.filter { Library.meaning(it, dict) == null }
        assertTrue("missing: ${missing.take(20)}", missing.size * 100 < words.size)
    }

    @Test fun everyWordIsTappable() {
        val text = "I can't go, John."
        assertEquals(listOf("I", "can't", "go", "John"), Library.wordRanges(text).map { text.substring(it) })
    }

    @Test fun dictionarySearchesBothWays() {
        val d = mapOf("book" to "كتاب", "books" to "كتب", "bookshop" to "مكتبة", "school" to "مدرسة", "apple" to "تفاحة")
        assertEquals(listOf("book", "books", "bookshop"), Library.search("Book", d).map { it.first })
        assertEquals("school", Library.search("مَدرسه", d).first().first)
        assertEquals("apples" to d["apple"], Library.search("apples", d).first())
        assertEquals(emptyList<Pair<String, String>>(), Library.search("  ", d))
    }

    @Test fun soundSymbolsAreSeparatedFromWords() {
        assertEquals(listOf("The sound", "/a/", "in cat and", "/θ/"), Library.speechParts("The sound /a/ in cat and /θ/."))
        assertEquals(listOf("and/or", "he/she"), listOf("and/or", "he/she").flatMap { Library.speechParts(it) })
        assertEquals(listOf("/s/", "/z/"), Library.speechParts("/s/ /z/"))
    }

    @Test fun storyParagraphsSplitIntoLines() {
        assertEquals(listOf("He ran." to "ركض.", "\"Stop!\" she said." to "قالت: قف!"), Library.lines("He ran. \"Stop!\" she said.", "ركض. قالت: قف!"))
        assertEquals(1, Library.lines("One. Two.", "جملة واحدة فقط.").size)
    }

    @Test fun everyStoryHasGrammarNotes() {
        val notes = Library.rules(File("src/main/assets/story_rules.txt").readText())
        Library.stories(File("src/main/assets/stories.txt").readText()).forEach { st ->
            assertTrue(st.title, notes[st.title].orEmpty().size >= 2)
        }
    }

    @Test fun recordedVoiceMatchesIgnoringPunctuation() {
        val voice = mapOf("ben is on the bed" to "v_1", "pan" to "v_2", "pen" to "v_3")
        assertEquals(listOf("ben is on the bed"), Library.recorded("Ben is on the bed.", voice))
        assertEquals(listOf("pan", "pen"), Library.recorded("Pan, Pen", voice))
        assertEquals(emptyList<String>(), Library.recorded("Pan, Pin", voice))
        assertEquals(listOf("pan", "pen"), Library.recorded("Pan. Pen.", voice))
    }

    @Test fun everyRecordingHasItsFile() {
        File("src/main/assets/voice.tsv").readLines().filter { it.isNotBlank() }.forEach {
            assertTrue(it, File("src/main/assets/voice/${it.substringAfter('\t')}.m4a").length() > 1000)
        }
    }

    @Test fun onlyGeminiRecordingsArePlayed() {
        val voice = mapOf("pan" to "v_1", "the sound" to "v_2")
        assertEquals(listOf("§pan"), Library.geminiParts("Pan.", voice))
        assertEquals(listOf("§the sound", "/a/"), Library.geminiParts("The sound /a/", voice))
        assertEquals(listOf("/s/"), Library.geminiParts("/s/", voice))
        assertEquals(emptyList<String>(), Library.geminiParts("Pin", voice))
        assertEquals(emptyList<String>(), Library.geminiParts("Pin /a/", voice))
    }

    @Test fun emptyCellsAndLineNumbersDoNotSilenceARow() {
        val voice = mapOf("play" to "v_1", "played" to "v_2", "a soft sound" to "v_3")
        assertEquals(listOf("play", "played"), Library.recorded("play, →, played", voice))
        assertEquals(emptyList<String>(), Library.recorded("→, –", voice))
        assertEquals(listOf("/ʒ/", "§a soft sound"), Library.geminiParts("1. /ʒ/ a soft sound", voice))
    }

    private fun voice() = File("src/main/assets/voice.tsv").readLines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t').trim() }

    @Test fun everyStoryLineIsRecorded() {
        val voice = voice()
        val silent = Library.stories(File("src/main/assets/stories.txt").readText()).flatMap { it.parts }.map { it.first }.filter { Library.recorded(it, voice).isEmpty() }
        assertEquals(emptyList<String>(), silent)
    }

    /** لكل كلمة منطوقة وقت بداية واحد داخل التسجيل، وإلا سبق التلوين الصوت أو تأخر عنه. */
    @Test fun everyRecordingIsTimedWordByWord() {
        val times = File("src/main/assets/timings.tsv").readLines().filter { it.isNotBlank() }.associate { l -> l.split('\t').let { it[0] to (it[1].toInt() to it[2].split(',').map(String::toInt)) } }
        val wrong = voice().filter { (key, name) ->
            val t = times[name] ?: return@filter true
            t.second.size != key.split(' ').size || t.second != t.second.sorted() || t.second.last() >= t.first
        }
        assertEquals(emptyMap<String, String>(), wrong)
    }
}
