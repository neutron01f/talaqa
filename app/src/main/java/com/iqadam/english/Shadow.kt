package com.iqadam.english

import kotlin.math.sqrt

/** مقارنة تسجيل المتعلّم بتسجيل جمناي: السرعة والوقفات. لا يحكم على لفظ الحروف. */
object Shadow {
    private const val FRAME_MS = 20
    const val PAUSE_MS = 350

    /** قوة الصوت كل 20 ميلي ثانية. */
    fun levels(pcm: ShortArray, rate: Int): FloatArray {
        val n = rate * FRAME_MS / 1000
        return FloatArray(pcm.size / n) { f ->
            var s = 0.0
            for (i in f * n until (f + 1) * n) s += pcm[i].toDouble() * pcm[i]
            sqrt(s / n).toFloat()
        }
    }

    /** أعمدة الرسم: من 0 إلى 1. */
    fun bars(levels: FloatArray, count: Int): FloatArray {
        val top = levels.maxOrNull() ?: 0f
        if (top <= 0f) return FloatArray(count)
        return FloatArray(count) { b ->
            val from = b * levels.size / count; val to = maxOf(from + 1, (b + 1) * levels.size / count)
            (from until minOf(to, levels.size)).maxOfOrNull { levels[it] / top } ?: 0f
        }
    }

    /** من أول الكلام إلى آخره، والوقفات الطويلة داخله (بالميلي ثانية). */
    class Shape(val speechMs: Int, val pauses: Int, val from: Int, val to: Int, val loud: Float)
    fun shape(levels: FloatArray): Shape {
        val sorted = levels.sortedArray()
        if (sorted.isEmpty()) return Shape(0, 0, 0, 0, 0f)
        // القمة من أعلى 5% حتى لا تحكمها طقة واحدة، والعتبة فوق ضجيج الغرفة
        val top = sorted[(sorted.size * 95 / 100).coerceAtMost(sorted.lastIndex)]; val floor = sorted[sorted.size / 10]
        val gate = maxOf(top * .12f, minOf(floor * 2.5f, top * .4f))
        val on = levels.indices.filter { levels[it] > gate }
        if (on.isEmpty()) return Shape(0, 0, 0, 0, top)
        var pauses = 0
        on.zipWithNext { a, b -> if ((b - a - 1) * FRAME_MS >= PAUSE_MS) pauses++ }
        return Shape((on.last() - on.first() + 1) * FRAME_MS, pauses, on.first(), on.last() + 1, top)
    }

    /** تسجيل المتعلّم بلا صمت أوله وآخره، وبصوت واضح مثل تسجيل جمناي. */
    fun clean(pcm: ShortArray, rate: Int, s: Shape): ShortArray {
        if (s.to <= s.from) return pcm
        val n = rate * FRAME_MS / 1000; val pad = rate * 150 / 1000
        val part = pcm.copyOfRange((s.from * n - pad).coerceAtLeast(0), (s.to * n + pad).coerceAtMost(pcm.size))
        val peak = part.maxOf { kotlin.math.abs(it.toInt()) }.coerceAtLeast(1)
        val gain = (24000f / peak).coerceIn(1f, 8f)
        return ShortArray(part.size) { (part[it] * gain).toInt().coerceIn(-32768, 32767).toShort() }
    }

    /** ملاحظة قصيرة (عنوان، نصيحة، هل المحاولة جيدة). */
    fun advice(model: Shape, me: Shape): Triple<String, String, Boolean> {
        if (me.speechMs < 250 || me.loud < 250f) return Triple("صوتك ما طلع واضح", "قرّب المايك وعيد التسجيل.", false)
        val ratio = me.speechMs / model.speechMs.coerceAtLeast(1).toFloat()
        val stopped = me.pauses > model.pauses
        return when {
            ratio < .6f -> Triple("تسجيلك قصير", "يمكن ما كمّلت الجملة. قولها كلها.", false)
            stopped && ratio > 1.35f -> Triple("وقفت بنص الجملة، وكنت أبطأ شوية", "جرّب تقولها بنفَس واحد.", false)
            stopped -> Triple("وقفت بنص الجملة", "جرّب تقولها بنفَس واحد.", false)
            ratio > 1.6f -> Triple("كنت أبطأ من جمناي", "اربط الكلمات ببعضها.", false)
            else -> Triple("سرعتك ووقفاتك قريبة من جمناي", "هسه اسمع الاثنين وركّز على لفظ الحروف.", true)
        }
    }
}
