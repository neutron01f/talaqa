package com.iqadam.english

/** أي كلمة تُنطق الآن: من توقيتات الكلمات المحسوبة من التسجيل نفسه. */
object Karaoke {
    class Clip(val duration: Long, val starts: IntArray)

    /** سطر لكل تسجيل: الاسم، المدة، بدايات الكلمات مفصولة بفواصل (بالميلي ثانية). */
    fun parse(text: String): Map<String, Clip> = text.lineSequence().mapNotNull { line ->
        val p = line.trim().split('\t')
        if (p.size < 3) null else p[0] to Clip(p[1].toLong(), p[2].split(',').map { it.toInt() }.toIntArray())
    }.toMap()

    private fun words(key: String) = key.split(' ').count { it.isNotEmpty() }

    /** يسبق التلوين الصوت بقليل ليبدو متزامنًا معه. */
    private const val LEAD = 40

    /** رقم الكلمة المنطوقة (من الصفر) عبر كل الأجزاء؛ ‎-1 قبل أول كلمة. */
    fun spoken(parts: List<String>, index: Int, ms: Int, voice: Map<String, String>, timings: Map<String, Clip>): Int {
        if (index !in parts.indices) return -1
        val before = parts.take(index).sumOf { if (it.startsWith("§")) words(it.substring(1)) else 1 }
        val part = parts[index]
        if (!part.startsWith("§")) return before
        val starts = voice[part.substring(1)]?.let { timings[it] }?.starts ?: return before
        return before + starts.count { it <= ms + LEAD } - 1
    }

    /** عدد الوحدات المنطوقة في كلمة معروضة: صوت منفرد ‎/x/‎ يُعدّ واحدًا، والأرقام والرموز لا تُعدّ. */
    private fun units(token: String) = Library.speechParts(token).sumOf { p ->
        if (Library.soundRanges(p).firstOrNull() == p.indices) 1 else words(Library.voiceKey(p))
    }

    /** بداية الكلمة المعروضة عند [offset] كنسبة من مدة الجملة كلها، لبدء القراءة من عندها. */
    fun fractionAt(text: String, offset: Int, parts: List<String>, voice: Map<String, String>, timings: Map<String, Clip>): Float {
        val unit = Regex("\\S+").findAll(text).takeWhile { it.range.last < offset }.sumOf { units(it.value) }
        var seen = 0; var total = 0L; var at = -1L
        for (p in parts) {
            val key = if (p.startsWith("§")) p.substring(1) else null
            val clip = key?.let { voice[it] }?.let { timings[it] }
            val n = key?.let { words(it) } ?: 1
            if (at < 0 && unit < seen + n) at = total + (clip?.starts?.getOrNull(unit - seen) ?: 0)
            seen += n; total += clip?.duration ?: 400L
        }
        return if (total == 0L || at < 0) 0f else (at - 80).coerceAtLeast(0) / total.toFloat()
    }

    /** موضع الكلمة المعروضة التي تقابل الكلمة المنطوقة رقم [spoken]. */
    fun wordAt(text: String, spoken: Int): IntRange? {
        if (spoken < 0) return null
        var seen = 0; var last: IntRange? = null
        for (m in Regex("\\S+").findAll(text)) {
            val n = units(m.value)
            if (n == 0) continue
            seen += n; last = m.range
            if (seen > spoken) return m.range
        }
        return last
    }
}
