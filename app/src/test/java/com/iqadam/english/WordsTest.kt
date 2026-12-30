package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WordsTest {
    private val topics = Words.parse(File("src/main/assets/words.tsv").readText())

    @Test fun everyTopicIsCompleteAndWordsAreUnique() {
        assertEquals(11, topics.size)
        topics.forEach { assertTrue(it.title, it.words.size >= 10) }
        val all = topics.flatMap { it.words }
        assertEquals(all.size, all.map { it.en }.distinct().size)
    }

    @Test fun choicesHoldTheAnswerAmongFourDifferentOnes() {
        topics.forEach { t -> t.words.forEach { w ->
            val c = Words.choices(w, t.words)
            assertEquals(4, c.map { it.en }.distinct().size); assertTrue(w in c)
        } }
    }

    @Test fun spokenAnswersMatchLoosely() {
        assertTrue(Words.said("Good morning", listOf("good morning.")))
        assertTrue(Words.said("Seven", listOf("7")))
        assertTrue(!Words.said("Red", listOf("bread")))
    }

    @Test fun numbersAreAcceptedAsDigits() {
        assertTrue(Words.said("Thirty", listOf("30")))
        assertTrue(Words.said("Twelve", listOf("12")))
        assertTrue(!Words.said("Thirty", listOf("13")))
    }

    @Test fun dictationAcceptsWordsThatSoundTheSame() {
        assertTrue(Words.written("two", "too"))
        assertTrue(Words.written("Sea", " see "))
        assertTrue(!Words.written("two", "ten"))
        assertTrue(!Words.written("two", ""))
    }
}
