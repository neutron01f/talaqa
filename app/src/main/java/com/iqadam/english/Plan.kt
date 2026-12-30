package com.iqadam.english

/** ترتيب خطوات اليوم: تنفتح بالتسلسل. */
object Plan {
    /** أول خطوة لم تُنجز، أو عدد الخطوات إن أُنجزت كلها. */
    fun current(done: List<Boolean>) = done.indexOf(false).let { if (it < 0) done.size else it }
    fun open(index: Int, done: List<Boolean>) = index <= current(done)

    /** آخر سبعة أيام (الأقدم أولًا): هل تمرّنت في كل منها. */
    fun week(days: Set<Long>, today: Long) = (6 downTo 0).map { (today - it) in days }

    /** موضوع اليوم للكلام: يتبدل يوميًا. */
    fun <T> ofDay(list: List<T>, today: Long) = list[(today % list.size).toInt()]

    fun spoken(text: String) = text.split(Regex("\\s+")).count { w -> w.any { it.isLetterOrDigit() } }
}
