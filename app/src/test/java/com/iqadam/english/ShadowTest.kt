package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class ShadowTest {
    private val rate = 16000
    /** مقاطع: (كلام؟، ميلي ثانية) مع ضجيج غرفة خفيف. */
    private fun sound(vararg parts: Pair<Boolean, Int>, loud: Int = 6000): ShortArray {
        val r = Random(1); val out = ArrayList<Short>()
        parts.forEach { (speech, ms) -> repeat(ms * rate / 1000) { i -> out.add(((if (speech) loud * sin(2 * PI * 180 * i / rate) * (.6 + .4 * sin(2 * PI * 4 * i / rate)) else 0.0) + r.nextInt(-60, 60)).toInt().toShort()) } }
        return out.toShortArray()
    }
    private fun shape(vararg parts: Pair<Boolean, Int>, loud: Int = 6000) = Shadow.shape(Shadow.levels(sound(*parts, loud = loud), rate))
    private val model = shape(false to 100, true to 2000, false to 200)

    @Test fun silenceAroundSpeechIsNotCounted() {
        val s = shape(false to 700, true to 1500, false to 900)
        assertTrue("${s.speechMs}", s.speechMs in 1440..1560); assertEquals(0, s.pauses)
    }

    @Test fun adviceFollowsWhatHappened() {
        assertTrue(Shadow.advice(model, shape(false to 400, true to 2200, false to 300)).third)
        assertEquals("وقفت بنص الجملة", Shadow.advice(model, shape(true to 1000, false to 500, true to 900)).first)
        assertEquals("كنت أبطأ من جمناي", Shadow.advice(model, shape(true to 3600)).first)
        assertEquals("تسجيلك قصير", Shadow.advice(model, shape(true to 700, false to 500)).first)
        assertEquals("صوتك ما طلع واضح", Shadow.advice(model, shape(false to 2500)).first)
    }

    @Test fun cleaningKeepsTheSpeechAndMakesItLoud() {
        val pcm = sound(false to 800, true to 1000, false to 800, loud = 4000); val s = Shadow.shape(Shadow.levels(pcm, rate)); val c = Shadow.clean(pcm, rate, s)
        assertTrue("${c.size}", c.size in rate * 12 / 10..rate * 14 / 10); assertTrue(c.maxOf { it.toInt() } > 20000)
        assertEquals(44, Shadow.bars(Shadow.levels(c, rate), 44).size)
        assertEquals(0, Shadow.shape(FloatArray(0)).speechMs)
    }
}
