import io,re
p='F:/school/english_app/app/src/main/java/com/iqadam/english/MainActivity.kt'
s=io.open(p,encoding='utf8',newline='').read()
nl='\r\n' if '\r\n' in s else '\n'
s=s.replace('\r\n','\n')
def rep(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a)
    s=s.replace(a,b)
def between(a,b,new):
    global s
    i=s.index(a); j=s.index(b,i)+len(b); s=s[:i]+new+s[j:]

# ---- ترجمة موحدة ----
rep('    private var dockLeftCap: TextView? = null\n','''    private var dockTrPaint: (() -> Unit)? = null
    /** مفتاح ترجمة واحد لكل الشاشات: القصة والمحادثة والمعهد والواجب. */
    private fun trOn() = prefs.getBoolean("autoar", false)
    private val translations: Map<String, String> by lazy {
        assets.open("translations.tsv").bufferedReader().readLines().filter { '\\t' in it }.associate { it.substringBefore('\\t') to it.substringAfter('\\t') }
    }
    private fun arabicLine(ar: String) = text(ar, 15f, DIM).apply {
        textDirection = View.TEXT_DIRECTION_RTL; setPadding(0, dp(4), 0, 0); visibility = if (trOn()) View.VISIBLE else View.GONE
    }
''')
rep('private fun dock(playLabel: () -> String, leftIcon: Int, leftLabel: String, onLeft: () -> Unit, onPlay','private fun dock(playLabel: () -> String, arabics: List<View>, onPlay')
rep('val left = circle(leftIcon, "#FFFFFF", "#3D5AF1", bs).apply { elevation = dp(3).toFloat() }.apply { setOnClickListener { onLeft() } }',
'''val left = circle(R.drawable.ic_text, "#FFFFFF", "#3D5AF1", bs).apply { elevation = dp(3).toFloat() }
        fun paintTr() {
            val on = trOn()
            left.background = oval(if (on) "#3D5AF1" else "#FFFFFF")
            (left.tag as ImageView).imageTintList = ColorStateList.valueOf(Color.parseColor(if (on) "#FFFFFF" else "#3D5AF1"))
        }
        paintTr(); dockTrPaint = { paintTr() }
        left.setOnClickListener {
            val on = !trOn(); prefs.edit().putBoolean("autoar", on).apply()
            arabics.forEach { it.visibility = if (on) View.VISIBLE else View.GONE }; paintTr()
        }''')
s=re.sub(r'        dockLeftCap = null\n','',s)
rep('val leftCap = text(leftLabel,','val leftCap = text("الترجمة",')
rep('        dockLeftCap = leftCap\n','')
rep('                arabics.forEach { it.visibility = if (on) View.VISIBLE else View.GONE }\n            }\n            panel.addView(autoBtn',
    '                arabics.forEach { it.visibility = if (on) View.VISIBLE else View.GONE }; dockTrPaint?.invoke()\n            }\n            panel.addView(autoBtn')
# word meaning always shows
rep('if (prefs.getBoolean("mean", true)) meaningBar?.apply','meaningBar?.apply')

# story
between('        bar.addView(dock({ listen.text.toString() }','compact = true))\n',
'''        bar.addView(dock({ listen.text.toString() }, arabics,
            { listen.performClick() }, { views.forEach { it.alpha = 1f }; resumeAt = playPos; resumeFrac = playFrac; setRunning(false) }, compact = true))
''')
# talk
rep('        var arabic = true\n','')
rep('val a = text(l.ar, 15f, DIM); arabics.add(a)','val a = arabicLine(l.ar); arabics.add(a)')
between("        fun meanCap() = ",'        var at = 0; var frac = 0f\n','        var at = 0; var frac = 0f\n')
rep('''R.drawable.ic_text, meanCap(),
            { arabic = !arabic; arabics.forEach { it.visibility = if (arabic) View.VISIBLE else View.GONE }; dockLeftCap?.text = meanCap() },''','''arabics,''') if False else None
between('root.addView(dock({ if (at > 0 || frac > .02f) "متابعة" else "استماع" }','            { playAll(t.lines','root.addView(dock({ if (at > 0 || frac > .02f) "متابعة" else "استماع" }, arabics,\n            { playAll(t.lines')
# role play
a=s.index('        val arTv = text(l.ar, 16f, DIM)'); b=s.index('        val next = button("التالي") { rolePlay(t, me, i + 1) }',a)
s=s[:a]+'''        val arTv = arabicLine(l.ar)
        col.addView(card(tappable(l.en, 22f), arTv), lp(14))
        col.addView(button("الترجمة", "#E4E9F2", TEXT) {
            val on = !trOn(); prefs.edit().putBoolean("autoar", on).apply(); arTv.visibility = if (on) View.VISIBLE else View.GONE
        }.apply { textSize = 14f }, lp(8))
'''+s[b:]
# homework
rep('h.passage.forEach { p -> val c = card(tappable(p, 19f)); views.add(c); col.addView(c, lp(8)) }',
'''val arabics = ArrayList<View>()
        h.passage.forEach { p ->
            val c = card(tappable(p, 19f))
            translations[p.trim()]?.let { val a = arabicLine(it); arabics.add(a); c.addView(a) }
            views.add(c); col.addView(c, lp(8))
        }''')
between('        fun hwMean() = ','{ playAll(h.passage','''        (scroll!!.parent as LinearLayout).addView(dock({ if (hwResume > 0 || hwFrac > .02f) "متابعة القطعة" else "استماع القطعة" }, arabics,
            { playAll(h.passage''')
# book page
rep('var resumeAt = 0; var resumeFrac = 0f\n        p.rows.forEachIndexed','var resumeAt = 0; var resumeFrac = 0f\n        val arabics = ArrayList<View>()\n        p.rows.forEachIndexed')
rep('read.add(r.text.split(\'|\').joinToString(", ") { Book.colored(it).first }); views.add(view)\n',
'''read.add(r.text.split('|').joinToString(", ") { Book.colored(it).first }); views.add(view)
            translations[Book.colored(r.text).first.trim()]?.let { val a = arabicLine(it); arabics.add(a); sheet.addView(a, lp(2)) }
''')
between('        fun meanLabel() = ','{ playAll(read, views, from = resumeAt','''        (scroll!!.parent as LinearLayout).addView(dock({ if (resumeAt > 0 || resumeFrac > .02f) "متابعة الصفحة" else "استماع الصفحة" }, arabics,
            { playAll(read, views, from = resumeAt''')

# ---- تسلسل خطوات اليوم ----
rep('    private fun nextUnit() = units.firstOrNull { it.number.toString() !in passed() } ?: units.last()\n',
'''    private fun nextUnit() = units.firstOrNull { it.number.toString() !in passed() } ?: units.last()
    /** درس المعهد لهذا اليوم: الذي أُنجز اليوم، وإلا القادم. */
    private fun todayUnit() = (if (did("inst")) units.firstOrNull { it.number == prefs.getInt("instUnit", -1) } else null) ?: nextUnit()
''')
rep('if (ok) { finished("units", u.number.toString()); stampToday("inst"); markStreak() }',
    'if (ok) { if (!did("inst")) prefs.edit().putInt("instUnit", u.number).apply(); finished("units", u.number.toString()); stampToday("inst"); markStreak() }')
rep('nextUnit().let { "الدرس ${it.number}: ${it.ar}" }, did("inst")) { bookPage(nextUnit(), 0) }','todayUnit().let { "الدرس ${it.number}: ${it.ar}" }, did("inst")) { bookPage(todayUnit(), 0) }')
rep('val words = nextUnit().sections','val words = todayUnit().sections')
rep('review.isEmpty()) { reviewDue(review.ifEmpty { practiceWords() }.shuffled().take(15), 0, ::home) }',
    'review.isEmpty() || did("review")) { reviewDue(review.ifEmpty { practiceWords() }.shuffled().take(15), 0) { stampToday("review"); markStreak(); home() } }')
# من قسم «اليوم»: بعد الإنهاء نمشي على خطة اليوم، لا على تمرين آخر من نفس النوع
rep('if (daily) nextStep() else story(nextStory())','if (daily || section == 0) nextStep() else story(nextStory())')
rep('if (daily && section == 0) nextStep() else talk(nextTalk())','if (section == 0) nextStep() else talk(nextTalk())')
rep('if (done() < lessons.size) col.addView(button("المرحلة التالية:','if (section != 0 && done() < lessons.size) col.addView(button("المرحلة التالية:')
rep('else units.getOrNull(units.indexOf(u) + 1)?.let','else if (section != 0) units.getOrNull(units.indexOf(u) + 1)?.let')
rep('if (ok && index >= 0 && sound() < sounds.size) col.addView','if (section != 0 && ok && index >= 0 && sound() < sounds.size) col.addView')
io.open(p,'w',encoding='utf8',newline='').write(s.replace('\n',nl))
print('ok')
