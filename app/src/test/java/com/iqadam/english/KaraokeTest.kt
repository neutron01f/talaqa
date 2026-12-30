package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KaraokeTest {
    private val voice = mapOf("he is here" to "v_1", "good bye" to "v_2")
    private val timings = Karaoke.parse("v_1\t1500\t200,600,900\nv_2\t900\t100,500\n")

    private fun word(text: String, parts: List<String>, index: Int, ms: Int): String? =
        Karaoke.wordAt(text, Karaoke.spoken(parts, index, ms, voice, timings))?.let { text.substring(it) }

    @Test fun followsTheRecording() {
        val parts = listOf("§he is here")
        assertNull(word("He is here.", parts, 0, 50))
        assertEquals("He", word("He is here.", parts, 0, 300))
        assertEquals("is", word("He is here.", parts, 0, 600))
        assertEquals("here.", word("He is here.", parts, 0, 1400))
    }

    @Test fun countsEarlierPartsAndSkipsNumbers() {
        val parts = listOf("§he is here", "§good bye")
        assertEquals("Good", word("He is here. 2. Good bye", parts, 1, 120))
        assertEquals("bye", word("He is here. 2. Good bye", parts, 1, 700))
    }

    @Test fun startsReadingAtTheChosenWord() {
        assertEquals((600 - 80) / 1500f, Karaoke.fractionAt("He is here.", 3, listOf("§he is here"), voice, timings), 0.001f)
    }

    @Test fun acceptsTheWordAndItsHomophones() {
        assertEquals(true, Words.pronounced("sun", listOf("Son")))
        assertEquals(true, Words.pronounced("cat", listOf("a cat")))
        assertEquals(false, Words.pronounced("cat", listOf("cut")))
    }
}
