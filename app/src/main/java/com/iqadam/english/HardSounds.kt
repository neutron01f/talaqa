package com.iqadam.english

/** أيُّ صوت يخطئ به المتعلّم: يُستنتج من الفرق بين الكلمة المطلوبة وما سُمع أو كُتب بدلها. */
object HardSounds {
    /** عناوين دروس الأصوات القصيرة بترتيبها في sounds.txt، كما تُعرض في القوائم. */
    fun label(l: ClassLesson, index: Int) = when (index) { 6 -> "a / a…e"; 7 -> "i / i…e"; else -> l.heads.joinToString(" / ") }

    private val UNITS = listOf("tch", "sh", "ch", "th", "ph", "wh", "ck", "ng", "nk", "ee", "ea", "ai", "ay", "oa", "oo", "ou", "ow", "ar", "or", "ir", "er", "ur", "igh")
    private val SAME = mapOf("tch" to "ch", "ph" to "f", "wh" to "w", "ea" to "ee", "ay" to "ai", "ow" to "ou", "er" to "ir", "ur" to "ir", "c" to "k")

    /** حروف الكلمة، والحروف التي تُلفظ معًا وحدةٌ واحدة. */
    fun units(word: String): List<String> {
        val w = Words.norm(word); val out = ArrayList<String>(); var i = 0
        while (i < w.length) {
            val u = UNITS.firstOrNull { w.startsWith(it, i) } ?: w[i].toString()
            out.add(SAME[u] ?: u); i += u.length
        }
        return out
    }

    /** ما استُبدل بين الكلمتين (المطلوب، المسموع)، و"" لما زاد أو نقص. كلمتان بعيدتان لا تُحسبان خطأ صوت. */
    fun diffs(target: String, heard: String): List<Pair<String, String>> {
        val a = units(target); val b = units(heard)
        if (a.isEmpty() || b.isEmpty()) return emptyList()
        val t = Array(a.size + 1) { i -> IntArray(b.size + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
        for (i in 1..a.size) for (j in 1..b.size)
            t[i][j] = minOf(t[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1, t[i - 1][j] + 1, t[i][j - 1] + 1)
        if (t[a.size][b.size] == 0 || t[a.size][b.size] > 2 || t[a.size][b.size] >= a.size) return emptyList()
        val out = ArrayList<Pair<String, String>>(); var i = a.size; var j = b.size
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && t[i][j] == t[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1) {
                if (a[i - 1] != b[j - 1]) out.add(a[i - 1] to b[j - 1]); i--; j--
            } else if (i > 0 && t[i][j] == t[i - 1][j] + 1) { out.add(a[i - 1] to ""); i-- } else { out.add("" to b[j - 1]); j-- }
        }
        return out.reversed()
    }

    /** صوت لا مقابل له في الدروس يُردّ إلى الدرس الذي يعلّمه (think سُمعت sink: درس th). */
    private val OWN = listOf("th", "sh", "ch", "ng", "nk", "v", "p")

    /** رقم درس الصوت الذي يعالج هذا الخطأ، أو null إن لم يكن خطأ صوت معروف. */
    fun lessonOf(target: String, heard: String, lessons: List<ClassLesson>): Int? {
        val d = diffs(target, heard)
        // hat بدل hate: الحرف e الصامت في آخر الكلمة
        if (d.size == 1 && (d[0] == ("e" to "") || d[0] == ("" to "e"))) {
            val long = if (d[0].first == "e") Words.norm(target) else Words.norm(heard)
            if (long.endsWith("e") && long.length > 2) {
                val v = long.dropLast(1).lastOrNull { it in "aiou" }
                return lessons.indices.firstOrNull { k -> lessons[k].heads.let { h -> h.size == 2 && h[0] == h[1] && (h[0] == v.toString() || (h[0] == "i" && v == 'o')) } }
            }
        }
        for ((x, y) in d) lessons.indices.firstOrNull { k -> lessons[k].heads.let { h -> x != y && x in h && y in h } }?.let { return it }
        for ((x, _) in d) if (x in OWN) lessons.indices.firstOrNull { k -> x in lessons[k].heads }?.let { return it }
        return null
    }

    /** دروس الأصوات التي تدرّبت عليها كلمة لُفظت صحيحة (الأصوات المميزة فقط، لا الحركات القصيرة). */
    fun inWord(word: String, lessons: List<ClassLesson>): Set<Int> {
        val clear = OWN + listOf("b", "f", "ee", "ai", "oa", "oo", "ou")
        val u = units(word).filter { it in clear }.toSet()
        return lessons.indices.filter { k -> lessons[k].heads.any { it in u } }.toSet()
    }

    const val ENOUGH = 4
    const val MASTERED = 90
    /** الأصوات التي تحتاج تمرينًا، الأضعف أولًا: صوتٌ جُرّب [ENOUGH] مرات ونسبته دون [MASTERED]. */
    fun weak(log: Map<String, Int>, count: Int): List<Int> = (0 until count)
        .filter { k -> total(log, k) >= ENOUGH && percent(log, k)!! < MASTERED }.sortedBy { percent(log, it) }

    fun total(log: Map<String, Int>, k: Int) = (log["r$k"] ?: 0) + (log["w$k"] ?: 0)
    fun percent(log: Map<String, Int>, k: Int): Int? = Weekly.percent(log["r$k"] ?: 0, log["w$k"] ?: 0)
}
