package com.iqadam.english

data class Question(val q: String, val answer: String, val wrong: List<String>)
data class Lesson(val title: String, val grammar: String, val explain: String, val words: List<Word>,
                  val sentences: List<Pair<String, String>>, val reading: String, val questions: List<Question>, val task: String)

/** المسار الإلزامي: قراءة الدروس وقواعد الفتح والمراجعة المتباعدة (بلا أندرويد كي تُختبر). */
object Course {
    fun parse(text: String): List<Lesson> = text.replace("\r", "").split(Regex("(?m)^@")).filter { it.isNotBlank() }.map { block ->
        val lines = block.trim().lines()
        val (title, grammar) = lines.first().split('|')
        fun tag(t: String) = lines.filter { it.startsWith("$t: ") }.map { it.substring(3) }
        val words = tag("W").map { it.split('|') }
        val sentences = tag("S").map { it.split('|').let { p -> p[0] to p[1] } }
        Lesson(title, grammar, tag("G").joinToString("\n"),
            words.map { Word(it[0], it[1], "") }, sentences, tag("R").joinToString(" "),
            tag("Q").map { it.split('|').let { p -> Question(p[0], p[1], p.drop(2)) } }, tag("T").joinToString("\n"))
    }

    const val PASS = 80
    fun passed(right: Int, total: Int) = total > 0 && right * 100 >= total * PASS

    /** المنجزة مفتوحة دائمًا، والجديد يفتح فور إنجاز سابقه. */
    fun open(index: Int, done: Int) = index <= done

    /** صناديق المراجعة: بعد كم يوم تعود الكلمة. الخطأ يعيدها إلى الغد. */
    private val DAYS = intArrayOf(1, 2, 4, 7, 15, 30)
    data class Card(val box: Int, val due: Long)
    fun review(card: Card?, right: Boolean, today: Long): Card {
        val box = if (!right) 0 else ((card?.box ?: -1) + 1).coerceAtMost(DAYS.size - 1)
        return Card(box, today + DAYS[box])
    }

    private val ONES = listOf("zero","one","two","three","four","five","six","seven","eight","nine","ten","eleven","twelve","thirteen","fourteen","fifteen","sixteen","seventeen","eighteen","nineteen")
    private val TENS = listOf("","","twenty","thirty","forty","fifty","sixty","seventy","eighty","ninety")
    private fun words(n: Long): String = when {
        n < 20 -> ONES[n.toInt()]
        n < 100 -> TENS[(n / 10).toInt()] + if (n % 10 > 0) " " + ONES[(n % 10).toInt()] else ""
        n < 1000 -> ONES[(n / 100).toInt()] + " hundred" + if (n % 100 > 0) " " + words(n % 100) else ""
        n < 1_000_000 -> words(n / 1000) + " thousand" + if (n % 1000 > 0) " " + words(n % 1000) else ""
        else -> words(n / 1_000_000) + " million" + if (n % 1_000_000 > 0) " " + words(n % 1_000_000) else ""
    }
    /** الأرقام تُكتب كلمات كي يتطابق «25» المسموع مع «twenty five». */
    private fun spell(s: String) = Regex("\\d[\\d,]*").replace(s) { m -> m.value.replace(",", "").toLongOrNull()?.let { " " + words(it) + " " } ?: m.value }
    fun tokens(s: String) = spell(s.lowercase().replace("’", "'").replace("cannot", "can not").replace("can't", "can not")).replace("-", " ").replace(Regex("\\band\\b"), " ")
        .split(Regex("[^a-z0-9']+")).filter { it.isNotEmpty() }

    /** نسبة كلمات الجملة التي سُمعت بترتيبها (من ٠ إلى ١٠٠). */
    fun match(target: String, heard: String): Int {
        val a = tokens(target); val b = tokens(heard)
        if (a.isEmpty()) return 0
        val t = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices) for (j in b.indices) t[i + 1][j + 1] = if (a[i] == b[j]) t[i][j] + 1 else maxOf(t[i][j + 1], t[i + 1][j])
        return t[a.size][b.size] * 100 / a.size
    }
}
