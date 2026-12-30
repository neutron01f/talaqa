package com.iqadam.english

data class Story(val title: String, val ar: String, val level: Int, val parts: List<Pair<String, String>>)
data class Line(val who: String, val en: String, val ar: String)
data class Talk(val title: String, val ar: String, val kind: String, val level: Int, val lines: List<Line>)

/** قراءة القصص والمحادثات (بلا أندرويد كي تُختبر). */
object Library {
    private fun blocks(text: String) = text.replace("\r", "").split(Regex("(?m)^@")).filter { it.isNotBlank() }
        .map { b -> b.trim().lines().filter { it.isNotBlank() }.map { it.split('|') } }

    fun stories(text: String) = blocks(text).map { b -> Story(b[0][0], b[0][1], b[0][2].trim().toInt(), b.drop(1).map { it[0] to it[1] }) }
    fun talks(text: String) = blocks(text).map { b -> Talk(b[0][0], b[0][1], b[0][2], b[0][3].trim().toInt(), b.drop(1).map { Line(it[0], it[1], it[2]) }) }

    const val LEVELS = 5
    const val TO_PASS = 10
    val NAMES = listOf("مبتدئ", "سهل", "متوسط", "متقدم", "صعب")

    /** أعلى درجة مفتوحة: كل درجة تُفتح بعد إنجاز [TO_PASS] من التي قبلها. */
    fun unlocked(levels: List<Int>, done: List<Boolean>): Int {
        var open = 1
        while (open < LEVELS) {
            val mine = levels.indices.filter { levels[it] == open }
            if (mine.count { done[it] } < minOf(TO_PASS, mine.size)) break
            open++
        }
        return open
    }

    /** التالي في السلّم: أول غير منجز في أسهل درجة، وإلا أول عنصر. */
    fun next(levels: List<Int>, done: List<Boolean>): Int =
        levels.indices.filter { !done[it] }.minByOrNull { levels[it] } ?: 0

    fun glossary(text: String) = text.lineSequence().filter { '|' in it }.associate { it.substringBefore('|').trim().lowercase() to it.substringAfter('|').trim() }

    private val MARKS = Regex("[\u064B-\u0652\u0640]")
    private val ALEFS = Regex("[أإآ]")
    private fun plain(a: String) = a.replace(MARKS, "").replace(ALEFS, "ا").replace('ة', 'ه').replace('ى', 'ي').trim()
    private val cache = HashMap<String, String>()
    private fun norm(a: String) = cache.getOrPut(a) { plain(a) }

    /** بحث القاموس بالاتجاهين: إنكليزي ببداية الكلمة، وعربي داخل المعنى. المطابق تمامًا أولًا. */
    fun search(query: String, dict: Map<String, String>, limit: Int = 40): List<Pair<String, String>> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        if (q.none { it in 'a'..'z' }) {
            val a = plain(q)
            return dict.entries.filter { a in norm(it.value) }
                .sortedWith(compareBy({ norm(it.value) != a }, { it.value.length }, { it.key })).take(limit).map { it.key to it.value }
        }
        val exact = meaning(q, dict)?.let { q to it }
        val more = dict.entries.filter { it.key.startsWith(q) && it.key != q }.sortedWith(compareBy({ it.key.length }, { it.key }))
        return (listOfNotNull(exact) + more.map { it.key to it.value }).take(limit)
    }

    /** معنى الكلمة، مع ردّ الجمع والأزمنة إلى أصلها إن لم توجد بلفظها. */
    fun meaning(word: String, dict: Map<String, String>): String? {
        val w = word.lowercase().replace('’', '\'')
        val tries = sequence {
            yield(w); yield(w.removeSuffix("'s"))
            for (end in listOf("s", "es", "ed", "d", "ing", "ly", "er", "est")) if (w.endsWith(end)) {
                val base = w.dropLast(end.length); yield(base); yield(base + "e")
                if (base.length > 2 && base.last() == base[base.length - 2]) yield(base.dropLast(1))
                if (base.endsWith("i")) yield(base.dropLast(1) + "y")
            }
        }
        return tries.firstNotNullOfOrNull { dict[it] }
    }

    private val END = Regex("(?<=[.!?؟][\"”'»]?)\\s+(?=[\"“«]?[A-Z\\u0621-\\u064A])")

    /** يقسّم الفقرة إلى أسطر (جملة وترجمتها)؛ وإن اختلف عدد الجمل تبقى الفقرة كاملة. */
    fun lines(en: String, ar: String): List<Pair<String, String>> {
        val e = en.trim().split(END); val a = ar.trim().split(END)
        return if (e.size == a.size) e.zip(a) else listOf(en.trim() to ar.trim())
    }

    /** قواعد القصص: "@العنوان" ثم "الجملة|الشرح". */
    fun rules(text: String): Map<String, List<Pair<String, String>>> {
        val out = HashMap<String, ArrayList<Pair<String, String>>>()
        var title = ""
        text.replace("\r", "").lineSequence().map { it.trim().removePrefix("\uFEFF") }.forEach { l ->
            if (l.startsWith("@")) title = l.drop(1).substringBefore('|').trim()
            else if ('|' in l) out.getOrPut(title) { ArrayList() }.add(l.substringBefore('|') to l.substringAfter('|'))
        }
        return out
    }

    private val SENTENCE = Regex("(?<=[.!?][\"”']?)\\s+(?=[\"“]?[A-Z])")

    /** مفتاح التسجيلات: الحروف فقط، بلا ترقيم ولا حالة أحرف. */
    fun voiceKey(t: String) = t.replace(Regex("[^A-Za-z' ]"), " ").split(' ').filter { it.isNotEmpty() }.joinToString(" ").lowercase()

    /** التسجيلات التي تغطي النص كله (جملة، أو خلايا صف مفصولة بفواصل)؛ وإلا فارغة. */
    fun recorded(text: String, voice: Map<String, String>): List<String> {
        if (soundRanges(text).isNotEmpty()) return emptyList()
        voice[voiceKey(text)]?.let { return listOf(voiceKey(text)) }
        val cells = text.split(", ").map { voiceKey(it) }.filter { it.isNotEmpty() } // خلية فيها سهم أو شرطة لا تُنطق
        if (cells.isNotEmpty() && cells.all { it in voice }) return cells
        // فقرة كاملة تُجمع من تسجيلات جملها
        val sentences = text.trim().split(SENTENCE).map { voiceKey(it) }
        return if (sentences.size > 1 && sentences.all { it in voice }) sentences else emptyList()
    }

    /** ما يُشغَّل بصوت جمناي فقط: مفاتيح التسجيلات ورموز الأصوات؛ فارغة إن نقص أي جزء. */
    fun geminiParts(text: String, voice: Map<String, String>): List<String> {
        val all = recorded(text, voice)
        if (all.isNotEmpty()) return all.map { "§$it" }
        val parts = speechParts(text).map { p -> if (soundRanges(p).firstOrNull() == p.indices) p else recorded(p, voice).singleOrNull()?.let { "§$it" } }
        return if (parts.all { it != null }) parts.filterNotNull() else emptyList()
    }

    /** رموز الأصوات المكتوبة بين خطين، مع اسم ملف تسجيلها. */
    val SOUNDS = mapOf("s" to "s", "z" to "z", "t" to "t", "m" to "m", "n" to "n", "θ" to "th", "ʒ" to "zh", "g" to "g", "ð" to "dh", "ʃ" to "sh",
        "ʌ" to "uh", "dʒ" to "j", "d" to "d", "tʃ" to "ch", "k" to "k", "f" to "f", "ŋ" to "ng", "i" to "ih", "ɪ" to "ih", "iz" to "iz", "p" to "p", "b" to "b",
        "v" to "v", "a" to "ae", "æ" to "ae", "e" to "e", "u:" to "uu", "uː" to "uu", "r" to "r", "ɒ" to "o", "ʊ" to "oo", "l" to "l", "i:" to "ii", "iː" to "ii", "ɑː" to "aa")
    private val SOUND = Regex("(?<![A-Za-z0-9/])/(" + SOUNDS.keys.sortedByDescending { it.length }.joinToString("|") + ")/(?![A-Za-z0-9])")

    fun soundRanges(text: String): List<IntRange> = SOUND.findAll(text).map { it.range }.toList()

    /** يقطّع النص إلى كلام عادي وأصوات منفردة "/x/" بترتيبها. */
    fun speechParts(text: String): List<String> {
        val out = ArrayList<String>(); var at = 0
        fun plain(t: String) { if (voiceKey(t).isNotEmpty()) out.add(t.trim()) } // رقم السطر «1.» وحده لا يُنطق
        soundRanges(text).forEach { plain(text.substring(at, it.first)); out.add(text.substring(it)); at = it.last + 1 }
        plain(text.substring(at))
        return out
    }

    /** مواضع الكلمات الإنكليزية داخل النص (لجعل كل كلمة قابلة للضغط). */
    fun wordRanges(text: String): List<IntRange> = Regex("[A-Za-z]+(?:['’][A-Za-z]+)*").findAll(text).map { it.range }.toList()
}
