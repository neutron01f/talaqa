package com.iqadam.english

data class ClassLesson(val title: String, val ar: String, val heads: List<String>, val rows: List<List<String>>,
                       val statements: List<Pair<String, Boolean>>, val sentences: List<String>)

/** سطر داخل قسم: E شرح، W صف كلمات، S جملة للقراءة. */
data class Item(val kind: Char, val text: String)
data class Section(val title: String, val items: List<Item>)
data class Quiz(val q: String, val answer: String, val wrong: List<String>)
data class Unit_(val number: Int, val title: String, val ar: String, val sections: List<Section>, val quiz: List<Quiz>)

/** سطر في صفحة الكتاب، وألوانه بصيغة {r:..}. */
data class Row(val tag: Char, val text: String)
data class Page(val id: Int, val lesson: Int, val rows: List<Row>)
data class Span(val from: Int, val to: Int, val color: Char)

/** صفحات كتاب المعهد بنصها كما هو. */
object Book {
    private val MARK = Regex("\\{([rgbop]):([^{}]*)\\}")

    /** يزيل العلامات ويعيد مواضع الألوان في النص الناتج. */
    fun colored(raw: String): Pair<String, List<Span>> {
        val out = StringBuilder(); val spans = ArrayList<Span>(); var at = 0
        MARK.findAll(raw).forEach { m ->
            out.append(raw, at, m.range.first)
            val start = out.length; out.append(m.groupValues[2]); spans.add(Span(start, out.length, m.groupValues[1][0]))
            at = m.range.last + 1
        }
        out.append(raw.substring(at))
        return out.toString() to spans
    }

    /** lessons: رقم الدرس لكل صفحة (id). */
    fun parse(text: String, lessons: Map<Int, Int>) = text.replace("\r", "").split(Regex("(?m)^@")).filter { it.isNotBlank() }.map { b ->
        val lines = b.trim().lines()
        val id = lines.first().trim().toInt()
        Page(id, lessons[id] ?: 0, lines.drop(1).filter { it.length > 3 && it[1] == ':' }.map { Row(it[0], it.substring(2).trim()) })
    }.sortedBy { it.id }
}

/** دروس المعهد المرتبة: أقسام تعليمية ثم اختبار. */
object Course2 {
    fun parse(text: String) = text.replace("\r", "").split(Regex("(?m)^@")).filter { it.isNotBlank() }.map { b ->
        val lines = b.trim().lines().filter { it.isNotBlank() }
        val (n, title, ar) = lines.first().split('|')
        val sections = ArrayList<Pair<String, ArrayList<Item>>>()
        val quiz = ArrayList<Quiz>()
        lines.drop(1).filter { it.length > 3 && it[1] == ':' }.forEach { l ->
            val body = l.substring(2).trim()
            when (l[0]) {
                'H' -> sections.add(body to ArrayList())
                'Q' -> body.split('|').let { p -> quiz.add(Quiz(p[0], p[1], p.drop(2))) }
                else -> { if (sections.isEmpty()) sections.add(ar to ArrayList()); sections.last().second.add(Item(l[0], body)) }
            }
        }
        Unit_(n.trim().toInt(), title, ar, sections.filter { it.second.isNotEmpty() }.map { Section(it.first, it.second) }, quiz)
    }.sortedBy { it.number }
}

/** منهج المعهد: منفصل عن مسار الثلاثين يومًا، ويُضاف إليه درسًا درسًا في institute.txt. */
object Institute {
    fun parse(text: String) = text.replace("\r", "").split(Regex("(?m)^@")).filter { it.isNotBlank() }.map { b ->
        val lines = b.trim().lines()
        val (title, ar) = lines.first().split('|')
        fun tag(t: String) = lines.filter { it.startsWith("$t: ") }.map { it.substring(3) }
        ClassLesson(title, ar, tag("V").firstOrNull()?.split('|').orEmpty(), tag("C").map { it.split('|') },
            tag("Q").map { it.substringBefore('|') to (it.substringAfter('|') == "True") }, tag("S"))
    }
}

/** سؤال واجب: [keys] كلمات يجب أن تظهر في الإجابة. */
data class Ask(val q: String, val model: String, val keys: List<String>) {
    fun right(answer: String): Boolean {
        val said = answer.lowercase().split(Regex("[^a-z']+")).toSet()
        return keys.all { it in said }
    }
}
data class Homework(val title: String, val ar: String, val lesson: Int, val sound: String, val passage: List<String>, val words: List<Pair<String, String>>, val asks: List<Ask>)

/** أوراق واجبات المعهد. */
object Sheets {
    fun parse(text: String) = text.replace("\r", "").split(Regex("(?m)^@")).filter { it.isNotBlank() }.map { b ->
        val lines = b.trim().lines()
        val head = lines.first().split('|')
        fun tagged(t: Char) = lines.drop(1).filter { it.startsWith("$t: ") }.map { it.substring(3).trim() }
        Homework(head[0], head[1], head[2].toInt(), head[3], tagged('P'),
            tagged('K').map { it.substringBefore('|') to it.substringAfter('|') },
            tagged('Q').map { q -> q.split('|').let { Ask(it[0], it[1], it[2].split(' ')) } })
    }
}
