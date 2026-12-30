package com.iqadam.english

/** سجل كل يوم أرقام صغيرة ("sec=600;sr=5")، ومنه يُحسب تقرير الأسبوع. */
object Weekly {
    fun parse(s: String?): Map<String, Int> = s.orEmpty().split(';').mapNotNull { p -> p.substringAfter('=', "").toIntOrNull()?.let { p.substringBefore('=') to it } }.toMap()
    fun format(m: Map<String, Int>) = m.entries.joinToString(";") { "${it.key}=${it.value}" }
    fun add(s: String?, more: Map<String, Int>): String = format(sum(listOf(parse(s), more)))
    fun sum(days: List<Map<String, Int>>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        days.forEach { d -> d.forEach { (k, v) -> out[k] = (out[k] ?: 0) + v } }
        return out
    }

    /** أسبوع التقويم من الاثنين إلى الأحد كما في صفحة اليوم؛ [back] = 1 للأسبوع الفائت. */
    fun week(today: Long, back: Int = 0): LongRange {
        val monday = today - (java.time.LocalDate.ofEpochDay(today).dayOfWeek.value - 1) - 7L * back
        return monday..monday + 6
    }

    fun percent(right: Int, wrong: Int): Int? = if (right + wrong == 0) null else right * 100 / (right + wrong)

    /** أكثر صوت تحسّن وأكثر صوت تراجع بين أسبوعين (رقم الدرس، قبل، بعد)؛ الفرق الأصغر من 5 لا يُذكر. */
    fun change(before: Map<String, Int>, now: Map<String, Int>, count: Int): Pair<Triple<Int, Int, Int>?, Triple<Int, Int, Int>?> {
        val all = (0 until count).filter { HardSounds.total(before, it) >= 3 && HardSounds.total(now, it) >= 3 }
            .map { Triple(it, HardSounds.percent(before, it)!!, HardSounds.percent(now, it)!!) }
        return all.filter { it.third - it.second >= 5 }.maxByOrNull { it.third - it.second } to all.filter { it.second - it.third >= 5 }.maxByOrNull { it.second - it.third }
    }
}
