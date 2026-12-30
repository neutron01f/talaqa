package com.iqadam.english

data class Word(val en: String, val ar: String, val example: String)
data class Topic(val title: String, val emoji: String, val words: List<Word>)

/** قراءة words.tsv وقواعد الأسئلة (بلا اعتماد على أندرويد كي تُختبر). */
object Words {
    fun parse(text: String): List<Topic> {
        val out = ArrayList<Pair<Pair<String, String>, ArrayList<Word>>>()
        for (line in text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }) {
            val p = line.removePrefix("#").split('|')
            if (line.startsWith("#")) out.add((p[0] to p[1]) to ArrayList())
            else out.last().second.add(Word(p[0], p[1], p[2]))
        }
        return out.map { Topic(it.first.first, it.first.second, it.second) }
    }

    /** أربعة خيارات مختلفة، بينها الجواب. */
    fun choices(answer: Word, pool: List<Word>): List<Word> =
        (pool.filter { it.en != answer.en && it.ar != answer.ar }.shuffled().take(3) + answer).shuffled()

    fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** هل ما سمعه الهاتف هو الكلمة؟ (قد يكتب الأرقام أرقامًا، أي رقم كان). */
    fun said(word: String, heard: List<String>) =
        heard.any { norm(it) == norm(word) || (it.any { c -> c.isDigit() } && Course.tokens(it) == Course.tokens(word)) }

    /** إملاء كلمة مسموعة وحدها: يُقبل ما يُلفظ مثلها تمامًا. */
    fun written(word: String, typed: String): Boolean {
        val w = norm(word); val t = norm(typed)
        return t.isNotEmpty() && (t == w || SAME_SOUND.any { w in it && t in it })
    }

    /** كلمات تُلفظ سواء، فيكتب المتعرّف أيًّا منها. */
    private val SAME_SOUND = listOf("to too two", "there their theyre", "sun son", "see sea", "here hear", "know no", "knew new", "right write", "by buy bye",
        "our hour", "for four", "eight ate", "one won", "flower flour", "be bee", "meet meat", "week weak", "tail tale", "pair pear", "wear where", "road rode rowed",
        "i eye", "red read", "sail sale", "mail male", "dear deer", "night knight", "hole whole", "cell sell", "made maid", "through threw", "rose rows", "blue blew")
        .map { it.split(' ') }

    /** امتحان تلفظ كلمة واحدة: تُقبل وحدها أو مع أداة قبلها، ويُقبل ما يُلفظ مثلها. */
    fun pronounced(word: String, heard: List<String>): Boolean {
        val w = norm(word)
        val accepted = (SAME_SOUND.firstOrNull { w in it } ?: emptyList()) + w
        return accepted.any { said(it, heard) } || heard.any { h ->
            val parts = h.split(' ').map { norm(it) }.filter { it.isNotEmpty() }
            parts.size == 2 && parts[0] in listOf("a", "an", "the") && parts[1] in accepted
        }
    }
}
