# يضيف ميزات 86 إلى MainActivity: كل استبدال يجب أن يطابق مرة واحدة بالضبط
import sys
p=sys.argv[1]; s=open(p,encoding='utf8',newline='').read(); crlf='\r\n' in s; s=s.replace('\r\n','\n')
def r(a,b,n=1):
    global s
    c=s.count(a); assert c==n,(c,a[:90]); s=s.replace(a,b)
# --- الخلفية ودقائق التمرين
r("    override fun onStop() { pauseReading(); leave?.invoke(); super.onStop() }\n", '''    /** قراءة القصة أو المحادثة مستمرة والتطبيق ليس في المقدمة (الشاشة مطفية). */
    private var inBack = false
    override fun onPause() {
        super.onPause()
        // نبدأ الخدمة هنا والتطبيق ما زال في المقدمة: النظام يمنع بدءها بعد ذلك
        if (playingSeq && dockPlay != null && prefs.getBoolean("bg", true) && !isFinishing) { ListenService.host = listenHost; inBack = ListenService.start(this) }
        saveMinutes()
    }
    override fun onStop() {
        if (!(inBack && playingSeq)) { inBack = false; pauseReading(); leave?.invoke(); window.decorView.removeCallbacks(clock) }
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        inBack = false; ListenService.host = null; if (ListenService.on) ListenService.stop(this)
        window.decorView.removeCallbacks(clock); window.decorView.postDelayed(clock, 15_000)
    }

    /** ما يعرضه إشعار التشغيل وما تفعله أزراره وأزرار السماعة. */
    private val listenHost = object : ListenService.Host {
        private fun ms(texts: List<String>) = texts.sumOf { t -> Library.geminiParts(t, voice).sumOf { p -> if (p.startsWith("§")) voice[p.substring(1)]?.let { timings[it] }?.duration ?: 0L else 400L } }
        private var of: List<String>? = null; private var before = LongArray(1)
        private fun sums(): LongArray { if (of !== readTexts) { of = readTexts; before = readTexts.runningFold(0L) { a, t -> a + ms(listOf(t)) }.toLongArray() }; return before }
        private fun speed() = (0.9f * voiceRate()).coerceAtLeast(.3f)
        override val title get() = readTitle
        override val line get() = "الجملة ${playPos + 1} من ${readTexts.size}"
        override val playing get() = playingSeq
        override val at: Long get() { val b = sums(); val i = playPos.coerceIn(0, b.size - 1); return ((b[i] + playFrac * (b.getOrElse(i + 1) { b[i] } - b[i])) / speed()).toLong() }
        override val total: Long get() = (sums().last() / speed()).toLong()
        override fun toggle() { if (playingSeq) pauseReading() else dockPlay?.invoke(); ListenService.update() }
        override fun move(step: Int) { if (playPos + step > readTexts.lastIndex) autoNext?.invoke() else seek?.invoke(playPos + step); ListenService.update() }
        override fun quit() { pauseReading(); leave?.invoke(); inBack = false }
    }
    /** يشغّل القصة أو المحادثة المعروضة (زر الشريط السفلي)، وما يليها حين تنتهي في الخلفية. */
    private var dockPlay: (() -> Unit)? = null
    private var autoNext: (() -> Unit)? = null
    private var readTitle = ""
    private var readTexts = emptyList<String>()

    // ---------- سجل اليوم لتقرير الأسبوع ----------
    private var touched = 0L; private var secs = 0
    /** وقت التمرين الفعلي: لمسٌ خلال آخر دقيقتين، أو صوت يعمل، أو محادثة جارية. */
    private val clock: Runnable = object : Runnable { override fun run() {
        if (android.os.SystemClock.elapsedRealtime() - touched < 120_000 || player.isSpeaking || talkLive != null) secs += 15
        if (secs >= 120 && inBack) saveMinutes()
        window.decorView.postDelayed(this, 15_000)
    } }
    private fun saveMinutes() { if (secs > 0) { log("sec" to secs); secs = 0 } }
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean { touched = android.os.SystemClock.elapsedRealtime(); return super.dispatchTouchEvent(ev) }
    private fun log(vararg more: Pair<String, Int>) { val k = "w_${today()}"; prefs.edit().putString(k, Weekly.add(prefs.getString(k, null), more.toMap())).apply() }
    private fun logs(days: LongRange) = Weekly.sum(days.map { Weekly.parse(prefs.getString("w_$it", null)) })
    private fun soundResult(k: Int?, ok: Boolean) { if (k != null && k >= 0) log((if (ok) "r" else "w") + k to 1) }
    /** نتيجة لفظ كلمة: تُحسب للأصوات التي فيها إن صحّت، وللصوت الذي أخطأ به وحده إن لم تصح. */
    private fun wordSaid(word: String, heard: List<String>, ok: Boolean) {
        if (heard.isEmpty()) return
        log((if (ok) "sr" else "sw") to 1)
        if (ok) HardSounds.inWord(word, sounds).forEach { soundResult(it, true) } else soundResult(HardSounds.lessonOf(word, heard.first(), sounds), false)
    }
''')
r("leave?.invoke(); player.release(); prefs.unregister","leave?.invoke(); window.decorView.removeCallbacks(clock); ListenService.host = null; if (ListenService.on) ListenService.stop(this); player.release(); prefs.unregister")
r("dockToggle = null; dockStop = null; dockOrb = null","dockToggle = null; dockStop = null; dockPlay = null; autoNext = null; dockOrb = null",2)
r("        if (tab >= 0) section = tab\n        back = backTo","        readTitle = title.substringBefore('|')\n        if (tab >= 0) section = tab\n        back = backTo")
r("private fun setSeq(on: Boolean) { playingSeq = on; dockToggle?.invoke(on); keepAwake(on) }","private fun setSeq(on: Boolean) { playingSeq = on; dockToggle?.invoke(on); keepAwake(on); if (inBack) ListenService.update() }")
r("dockToggle = { on -> refresh(on) }; dockStop = onStop","dockToggle = { on -> refresh(on) }; dockStop = onStop; dockPlay = onPlay")
r("dockStop?.invoke(); setSeq(false); return }","dockStop?.invoke(); setSeq(false); if (inBack) autoNext?.invoke(); return }")
r("            mark(i)\n            // موضع","            mark(i); if (inBack) ListenService.update()\n            // موضع")
r("        cancelSound()\n        seek = { i ->","        cancelSound(); readTexts = texts\n        seek = { i ->")
r("        showRange()\n        leave = { setRunning(false); stopPlaying() }\n    }","""        showRange()
        leave = { setRunning(false); stopPlaying() }
        autoNext = { if (to == lines.lastIndex) { story(stories[(stories.indexOf(st) + 1) % stories.size]); dockPlay?.invoke() } }
    }""")
r("{ views.forEach { it.alpha = 1f }; at = playPos; frac = playFrac }, compact = true), root.indexOfChild(scroll) + 1, LinearLayout.LayoutParams(-1, -2))\n    }\n\n    @Suppress(\"UNUSED_PARAMETER\") private fun pitchOf",
  "{ views.forEach { it.alpha = 1f }; at = playPos; frac = playFrac }, compact = true), root.indexOfChild(scroll) + 1, LinearLayout.LayoutParams(-1, -2))\n        autoNext = { talk(talks[(talks.indexOf(t) + 1) % talks.size]); dockPlay?.invoke() }\n    }\n\n    @Suppress(\"UNUSED_PARAMETER\") private fun pitchOf")
# --- تسجيل النتائج
r("                if (Words.pronounced(word, heard)) {\n                    passed = true","                wordSaid(word, heard, Words.pronounced(word, heard))\n                if (Words.pronounced(word, heard)) {\n                    passed = true")
r("            if (right) { ok = true; record(w, true) }","            wordSaid(w.en, heard, right)\n            if (right) { ok = true; record(w, true) }")
r("                    val ok = w == word\n                    tapped.background","                    val ok = w == word\n                    soundResult(sounds.indexOfFirst { row in it.rows }, ok)\n                    tapped.background")
r("            val ok = Words.written(word, field.text.toString())\n            check","            val ok = Words.written(word, field.text.toString())\n            if (ok) HardSounds.inWord(word, sounds).forEach { soundResult(it, true) } else soundResult(HardSounds.lessonOf(word, field.text.toString(), sounds), false)\n            check")
r("            val ok = score >= 70\n            status.text = if (ok)","            val ok = score >= 70\n            if (heard.isNotEmpty()) log((if (ok) \"sr\" else \"sw\") to 1)\n            status.text = if (ok)")
r("                val score = heard.maxOfOrNull { Course.match(l.en, it) } ?: 0\n","                val score = heard.maxOfOrNull { Course.match(l.en, it) } ?: 0\n                if (heard.isNotEmpty()) log((if (score >= 70) \"sr\" else \"sw\") to 1)\n")
r("        if (right) { k.add(w.en); x.remove(w.en) }","        if (right && w.en !in k) log(\"new\" to 1)\n        if (right) { k.add(w.en); x.remove(w.en) }")
r("val c = cards(); l.words.forEach { if (c[it.en] == null) c[it.en] = Course.review(null, true, today()) }; saveCards(c)","val c = cards(); val fresh = l.words.filter { c[it.en] == null }; fresh.forEach { c[it.en] = Course.review(null, true, today()) }; saveCards(c); if (fresh.isNotEmpty()) log(\"new\" to fresh.size)")
r("    private fun finished(key: String, title: String) = prefs.edit().putStringSet(key, read(key) + title).apply()","    private fun finished(key: String, title: String) { if (key == \"stories\" || key == \"talks\") log(\"read\" to 1); prefs.edit().putStringSet(key, read(key) + title).apply() }")
# --- خطوة اليوم
r("Triple(R.drawable.ic_talk, \"#15803D\", \"#DCFCE7\"))\n","Triple(R.drawable.ic_talk, \"#15803D\", \"#DCFCE7\"), Triple(R.drawable.ic_ear, \"#B45309\", \"#FEF3C7\"))\n")
r("        )\n        return steps\n","        )\n        val hard = hardToday()\n        return if (hard < 0) steps else steps + Step(\"Hard sound|صوتك الصعب\", \"${HardSounds.label(sounds[hard], hard)} • 8 أسئلة • 3 دقائق\", did(\"hard\")) { drill(hard, 0, 0) }\n")
# --- القوائم
r("        heading(\"Sections|الأقسام\")\n","""        heading("Speaking practice|تدريب التكلم")
        col.addView(row("Copy the sentence|قلّد الجملة", "اسمع، سجّل صوتك، وقارن", look = Triple(R.drawable.ic_echo, "#0369A1", "#E0F2FE")) { shadow(shadowList(), 0) }, lp(8))
        val weakSounds = HardSounds.weak(recentLog(), sounds.size).take(2)
        col.addView(row("Hard sounds|أصواتك الصعبة", if (weakSounds.isEmpty()) "تمرين الأصوات المتقاربة • 3 دقائق" else weakSounds.joinToString(" و ") { "\\u2066${HardSounds.label(sounds[it], it)}\\u2069" } + " تحتاج تمرين", look = Triple(R.drawable.ic_ear, "#B45309", "#FEF3C7")) { hardSounds() }, lp(8))
        col.addView(row("Free talk|محادثة حرة", "احچي ويه جمناي بأي موضوع • مجاني", look = Triple(R.drawable.ic_mic, "#4C2A9A", "#EDE4FF")) { freeTalk() }, lp(8))

        heading("Sections|الأقسام")
""")
r("        fun stepper(title: String, key: String","        col.addView(row(\"Weekly report|تقرير الأسبوع\", \"أيامك وكلماتك ونطقك، ووين تحسنت\", look = Triple(R.drawable.ic_report, \"#14305C\", \"#E4E9F2\")) { weekly() }, lp(10))\n        fun stepper(title: String, key: String")
r("        col.addView(button(\"أعد مرحلة الأصوات من البداية\"","""        lateinit var bgBtn: TextView
        fun bgText() = if (prefs.getBoolean("bg", true)) "القراءة تستمر والشاشة مطفية: نعم" else "القراءة تستمر والشاشة مطفية: لا"
        bgBtn = button(bgText(), "#E4E9F2", TEXT) { prefs.edit().putBoolean("bg", !prefs.getBoolean("bg", true)).apply(); bgBtn.text = bgText() }
        col.addView(bgBtn, lp(10))
        col.addView(button("أعد مرحلة الأصوات من البداية\"""")
r("        if (savedInstanceState == null) receive(intent)","        if (savedInstanceState == null) { receive(intent); openReport(intent) }")
r("super.onNewIntent(intent); receive(intent) }","super.onNewIntent(intent); receive(intent); openReport(intent) }\n    /** نقرة إشعار تقرير الأسبوع. */\n    private fun openReport(i: Intent?) { if (i?.getBooleanExtra(\"report\", false) == true) { i.removeExtra(\"report\"); section = 3; weekly(if (LocalDate.now().dayOfWeek.value == 1) 1 else 0) } }")
new=open(sys.argv[2],encoding='utf8').read()
i=s.rstrip().rindex('}'); s=s[:i]+new+'}\n'
open(p,'w',encoding='utf8',newline='').write(s.replace('\n','\r\n') if crlf else s); print('ok',s.count('\n'))
