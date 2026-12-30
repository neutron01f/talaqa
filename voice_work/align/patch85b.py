exec(open('F:/school/english_app/voice_work/align/patch85.py',encoding='utf8').read().split("patch('Library.kt'")[0])
patch('MainActivity.kt',[
 # القراءة المتتابعة: إيقاف يحفظ الموضع، والشاشة تبقى مضاءة
 ("    private fun setSeq(on: Boolean) { playingSeq = on; dockToggle?.invoke(on) }\n",
"""    private fun setSeq(on: Boolean) { playingSeq = on; dockToggle?.invoke(on); keepAwake(on) }
    /** الشاشة لا تنطفئ أثناء القراءة، فانطفاؤها يوقف الصوت. */
    private fun keepAwake(on: Boolean) {
        val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (on) window.addFlags(flag) else window.clearFlags(flag)
    }
    /** ما يحفظه شريط القراءة عند الإيقاف: موضع التوقف. */
    private var dockStop: (() -> Unit)? = null
    /** يوقف أي صوت؛ وإن كانت قراءة متتابعة يحفظ موضعها ليكملها زر «متابعة». */
    private fun pauseReading() {
        val reading = playingSeq
        stopPlaying()
        if (reading) { dockStop?.invoke(); dockToggle?.invoke(false) }
    }
""",1),
 (" else speakOrb?.setActive(on) } } }"," else speakOrb?.setActive(on) }; p.onLost = { pauseReading() } } }",1),
 ("""    override fun onDestroy() { player.onState = null; leave?.invoke(); player.release(); super.onDestroy() }
    override fun onStop() { leave?.invoke(); super.onStop() }
""","""    override fun onDestroy() { player.onState = null; player.onLost = null; leave?.invoke(); player.release(); prefs.unregisterOnSharedPreferenceChangeListener(prefsListener); thumbs.shutdown(); super.onDestroy() }
    override fun onStop() { pauseReading(); leave?.invoke(); super.onStop() }

    private var shownDay = 0L
    /** فُتح التطبيق في يوم جديد وهو باقٍ في الذاكرة: تُبنى الأقسام من جديد بخطوات اليوم. */
    override fun onStart() {
        super.onStart()
        if (shell == null || shownDay == today()) return
        shownDay = today(); dirty.fill(true)
        if (shellShown) tabFn(section)
    }
""",1),
 ("player.stop(); playingSeq = false; dockToggle = null; dockOrb = null\n        cancelSound(); seek = null",
  "player.stop(); playingSeq = false; dockToggle = null; dockStop = null; dockOrb = null\n        cancelSound(); seek = null; keepAwake(false)",1),
 ("player.stop(); playingSeq = false; dockToggle = null; dockOrb = null; section = tab;",
  "player.stop(); playingSeq = false; dockToggle = null; dockStop = null; dockOrb = null; cancelSound(); seek = null; keepAwake(false); shownDay = today(); section = tab;",1),
 ("    private fun sayTest(word: String) {\n        stopPlaying()\n","    private fun sayTest(word: String) {\n        pauseReading()\n",1),
 ("        stopPlaying(); start()\n        if (!player.isSpeaking) return\n","        pauseReading(); start()\n        if (!player.isSpeaking) return\n",1),
 ("                        val word = t.substring(r); say(word, true)\n","                        if (playingSeq) pauseReading() // نقر كلمة أثناء القراءة يوقفها عند موضعها\n                        val word = t.substring(r); say(word, true)\n",1),
 ("        right.setOnClickListener { if (playingSeq) { stopPlaying(); onStop() } else onPlay() }\n        dockToggle = { on -> refresh(on) }\n",
  "        right.setOnClickListener { if (playingSeq) pauseReading() else onPlay() }\n        dockToggle = { on -> refresh(on) }; dockStop = onStop\n",1),
 ("if (i >= texts.size) { mark(-1); onUtterance = null; playPos = 0; playFrac = 0f; setSeq(false); return }",
  "if (i >= texts.size) { mark(-1); onUtterance = null; playPos = 0; playFrac = 0f; dockStop?.invoke(); setSeq(false); return } // انتهت: المرة القادمة من البداية",1),
 ("            scroll?.smoothScrollTo(0, (views[i].top - dp(90)).coerceAtLeast(0))\n",
"""            // موضع السطر داخل الصفحة كلها، لا داخل بطاقته
            scroll?.let { sc -> runCatching {
                val at = android.graphics.Rect(0, 0, 1, 1)
                (sc.getChildAt(0) as android.view.ViewGroup).offsetDescendantRectToMyCoords(views[i], at)
                sc.smoothScrollTo(0, (at.top - dp(90)).coerceAtLeast(0))
            } }
""",1),
 ("""                chip("السطر") { stopPlaying(); views.forEach { it.alpha = 1f }; say(en) } to 1f,""",
  """                chip("السطر") { pauseReading(); views.forEach { it.alpha = 1f }; say(en) } to 1f,""",1),
 ("""if (!sc.canScrollVertically(1)) { running = false; play.text = "▶ تمرير"; return }""",
  """if (!sc.canScrollVertically(1)) { running = false; play.text = "▶ تمرير"; keepAwake(false); return }""",1),
 ("""            if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
""","            keepAwake(on)\n",1),
 ("""        play = chip("▶ تمرير") { stopPlaying(); views""","""        play = chip("▶ تمرير") { pauseReading(); views""",1),
 ("        bar.addView(dock({ listen.text.toString() }, arabics,",
  """        bar.addView(dock({ if (resumeAt in from..to && (resumeAt > from || resumeFrac > .02f)) "متابعة القصة" else listen.text.toString() }, arabics,""",1),
 # المحادثة: لا تعيدك إليها بعد أن خرجت
 ("""onUtterance = { id -> if (id == "rp") col.postDelayed({ rolePlay(t, me, i + 1) }, 600) }""",
  """onUtterance = { id -> if (id == "rp") { val here = col; here.postDelayed({ if (here === col) rolePlay(t, me, i + 1) }, 600) } }""",1),
 # المايك لا يسمع صوت التطبيق، وسبب الفشل يظهر
 ("    private fun listenEnglish(): Boolean {\n","    private fun listenEnglish(): Boolean {\n        pauseReading() // حتى لا يسمع المايك صوت التطبيق نفسه\n",1),
 ("        if (requestCode != SPEAK_REQ || resultCode != RESULT_OK) return\n",
"""        if (requestCode != SPEAK_REQ) return
        if (resultCode != RESULT_OK) {
            when (resultCode) {
                RecognizerIntent.RESULT_NO_MATCH -> "ما سمعت كلامًا واضحًا، حاول مرة ثانية"
                RecognizerIntent.RESULT_NETWORK_ERROR, RecognizerIntent.RESULT_SERVER_ERROR -> "التعرّف على الصوت يحتاج إنترنت"
                RecognizerIntent.RESULT_AUDIO_ERROR -> "تعذّر التسجيل من المايك"
                else -> null
            }?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
            return
        }
""",1),
 # أيام التمرين والسلسلة من مكان واحد
 ("""        val today = LocalDate.now().toEpochDay(); val last = prefs.getLong("day", 0)
        val streak = if (last == today) prefs.getInt("streak", 1) else if (last == today - 1) prefs.getInt("streak", 0) + 1 else 1
        prefs.edit().putStringSet("known", k).putStringSet("weak", x).putLong("day", today).putInt("streak", streak).apply()
""","""        prefs.edit().putStringSet("known", k).putStringSet("weak", x).apply()
        markStreak()
""",1),
 ("known().size, allWords.size) { library() }","known().let { k -> allWords.count { it.en in k } }, allWords.size) { library() }",1),
 ("val daily = !did(\"inst\"); finished(\"homework\", h.title);",
  "val daily = !did(\"inst\"); if (daily) prefs.edit().putInt(\"instUnit\", nextUnit().number).apply(); finished(\"homework\", h.title);",1),
 ("            val ok = Words.norm(field.text.toString()) == Words.norm(word)\n","            val ok = Words.written(word, field.text.toString())\n",1),
 ("            val right = Words.said(w.en, heard)\n","            val right = Words.pronounced(w.en, heard)\n",1),
 # امتحان الاستماع: يختار المعنى كما هو مكتوب
 ("{ quiz(ten(), pool(), true, back) }","{ quiz(ten(), pool(), true, back, arabic = true) }",1),
 ("listen: Boolean, done: () -> Unit, i: Int = 0, score: Int = 0) {","listen: Boolean, done: () -> Unit, i: Int = 0, score: Int = 0, arabic: Boolean = !listen) {",1),
 ("button(if (listen) o.en else o.ar, ","button(if (arabic) o.ar else o.en, ",1),
 ("                    col.addView(button(\"التالي\") { quiz(words, pool, listen, done, i + 1, score + if (right) 1 else 0) }, lp(18))\n",
  "                    if (listen && arabic) col.addView(english(w.en, 26f), lp(14))\n                    col.addView(button(\"التالي\") { quiz(words, pool, listen, done, i + 1, score + if (right) 1 else 0, arabic) }, lp(18))\n",1),
 # صندوق الصور
 ("""it.name != "notes.txt" && it.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp")""","""it.name != "notes.txt" && it.extension.lowercase() in imageTypes""",1),
 ("""f.name != "notes.txt" && f.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp")""","""f.name != "notes.txt" && f.extension.lowercase() in imageTypes""",1),
 ("    private fun inbox(shown: Int = 10) {\n","    private val imageTypes = listOf(\"jpg\", \"jpeg\", \"png\", \"webp\", \"heic\", \"heif\")\n\n    private fun inbox(shown: Int = 10) {\n",1),
 ("setOnClickListener { f.delete(); inbox() } })\n",
  """setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity).setTitle(if (f.name == "notes.txt") "حذف كل الملاحظات؟" else "حذف هذا الملف؟")
                    .setPositiveButton("احذف") { _, _ -> f.delete(); inbox() }.setNegativeButton("إلغاء", null).show()
            } })
""",1),
])
import re
p='F:/school/english_app/app/src/main/AndroidManifest.xml'; s=io.open(p,encoding='utf8',newline='').read()
a='android:configChanges="orientation|screenSize|keyboardHidden"'; assert s.count(a)==1
io.open(p,'w',encoding='utf8',newline='').write(s.replace(a,'android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboard|keyboardHidden|navigation|uiMode"'))
p='F:/school/english_app/app/build.gradle'; s=io.open(p,encoding='utf8',newline='').read()
assert 'versionCode 91' in s and '"84.0"' in s
io.open(p,'w',encoding='utf8',newline='').write(s.replace('versionCode 91','versionCode 92').replace('"84.0"','"85.0"'))
print('manifest+version ok')
