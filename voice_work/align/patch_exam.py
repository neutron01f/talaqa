import io
base='F:/school/english_app/app/src/main/java/com/iqadam/english/'
def load(n):
    s=io.open(base+n,encoding='utf8',newline='').read()
    return s.replace('\r\n','\n'), ('\r\n' if '\r\n' in s else '\n')
def save(n,s,nl): io.open(base+n,'w',encoding='utf8',newline='').write(s.replace('\n',nl))
s,nl=load('MainActivity.kt')
def rep(a,b,c=1):
    global s
    assert s.count(a)==c,(s.count(a),a[:90]); s=s.replace(a,b)

comp='''    // ---------- امتحان تلفظ كلمة ----------
    /** ضغطة مطوّلة جارية: لا تُحسب نقرةً على الكلمة عند رفع الإصبع. */
    private var held = false

    /** النقر المطوّل على كلمة داخل نص: امتحان تلفظها أولًا، ثم خيارات الشاشة نفسها. */
    private fun onWordLongPress(tv: TextView, extras: (IntRange?) -> List<Pair<String, () -> Unit>> = { emptyList() }) {
        var x = 0f; var y = 0f
        tv.setOnTouchListener { _, ev -> if (ev.action == MotionEvent.ACTION_DOWN) held = false; x = ev.x; y = ev.y; false }
        tv.setOnLongClickListener {
            val lay = tv.layout ?: return@setOnLongClickListener false
            val line = lay.getLineForVertical((y - tv.totalPaddingTop).toInt().coerceAtLeast(0))
            val off = lay.getOffsetForHorizontal(line, x - tv.totalPaddingLeft)
            val t = tv.text.toString()
            val sounds = Library.soundRanges(t)
            val range = Library.wordRanges(t).firstOrNull { off >= it.first && off <= it.last + 1 && sounds.none { s -> it.first in s } }
            val items = ArrayList<Pair<String, () -> Unit>>()
            range?.let { r -> items.add("امتحان تلفظ هذه الكلمة" to { sayTest(t.substring(r)) }) }
            items.addAll(extras(range))
            if (items.isEmpty()) return@setOnLongClickListener false
            held = true
            menu(range?.let { t.substring(it) }, items); true
        }
    }

    private fun menu(title: String?, items: List<Pair<String, () -> Unit>>) {
        android.app.AlertDialog.Builder(this).setTitle(title)
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }

    /** للكلمات المعروضة وحدها (بطاقة أو زر كلمة). */
    private fun wordMenu(view: View, word: String) {
        view.setOnLongClickListener { menu(word, listOf("امتحان تلفظ هذه الكلمة" to { sayTest(word) })); true }
    }

    /** يبقى الطالب فيه حتى يلفظ الكلمة صحيحة: استمع ثم اقرأ. */
    private fun sayTest(word: String) {
        stopPlaying()
        val before = onSpoken
        var tries = 0
        val status = text("اضغط «اقرأ» وقل الكلمة", 17f, DIM, true).apply { gravity = Gravity.CENTER }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(dp(20), dp(18), dp(20), dp(14)) }
        box.addView(english(word, 40f))
        Library.meaning(word, dict)?.let { box.addView(text(it, 18f, DIM).apply { gravity = Gravity.CENTER }, lp(2)) }
        box.addView(listenRow(word, base = true, slowPill = false), lp(14))
        val dialog = android.app.AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(box) }).create()
        lateinit var read: TextView
        var passed = false
        read = button("اقرأ") {
            if (passed) { dialog.dismiss(); return@button }
            player.stop(); cancelSound()
            onSpoken = { heard ->
                if (Words.pronounced(word, heard)) {
                    passed = true
                    status.text = if (tries == 0) "ممتاز ✓ لفظتها صح من أول مرة" else "أحسنت ✓ لفظتها صح بعد ${tries + 1} محاولات"
                    status.setTextColor(Color.parseColor(GOOD)); read.text = "تم"; read.background = shape(GOOD, 16)
                } else {
                    tries++
                    status.text = (if (heard.isEmpty()) "ما سمعت شي" else "سمعت: ${heard.first()}") + " — استمع وحاول مرة ثانية"
                    status.setTextColor(Color.parseColor(BAD))
                    status.postDelayed({ if (dialog.isShowing && !passed) say(word, true) }, 600)
                }
            }
            if (!listenEnglish()) status.text = "لا توجد خدمة تعرّف على الصوت في الهاتف"
        }
        box.addView(read, lp(14))
        box.addView(status, lp(12))
        box.addView(button("خروج", "#E4E9F2", TEXT) { dialog.dismiss() }, lp(12))
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener { onSpoken = before; player.stop(); cancelSound() }
        dialog.show()
    }

'''
rep('    // ---------- أزرار الصوت الموحدة ----------\n', comp+'    // ---------- أزرار الصوت الموحدة ----------\n')

# داخل النصوص: لا تُنطق الكلمة إذا كانت الضغطة مطوّلة
rep('override fun onClick(v: View) {\n                        val word = t.substring(r); say(word, true)',
    'override fun onClick(v: View) {\n                        if (held) { held = false; return }\n                        val word = t.substring(r); say(word, true)')
rep('        }, TextView.BufferType.SPANNABLE)\n    }\n','        }, TextView.BufferType.SPANNABLE)\n        onWordLongPress(this)\n    }\n')

# القصة
a=s.index('                var tx = 0f; var ty = 0f\n                e.setOnTouchListener')
b=s.index('            }; val a = text(ar, 16f, DIM)',a)
s=s[:a]+'''                onWordLongPress(e) { range ->
                    val m = range?.let { r -> Regex("\\\\S+").findAll(en).firstOrNull { r.first in it.range } } ?: return@onWordLongPress emptyList()
                    val colored = prefs.getBoolean(key(m.range.first), false)
                    listOf(
                        (if (colored) "إزالة تلوين الكلمة" else "تلوين هذه الكلمة") to {
                            prefs.edit().putBoolean(key(m.range.first), !colored).apply()
                            if (colored) body.getSpans(m.range.first, m.range.last + 1, android.text.style.BackgroundColorSpan::class.java).forEach { body.removeSpan(it) }
                            else body.setSpan(android.text.style.BackgroundColorSpan(Color.parseColor("#FCD34D")), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        },
                        "ابدأ القراءة من هنا" to { startHere(i, Karaoke.fractionAt(en, m.range.first, Library.geminiParts(en, voice), voice, timings)) })
                }
'''+s[b:]

# صفحة المعهد: خيارات السطر مع امتحان الكلمة
a=s.index('            view.setOnLongClickListener {\n                val hl = prefs.getBoolean(hlKey, false)')
b=s.index('        if (list.size > 1) col.addView(button("كل الصفحات',a)
s=s[:a]+'''            val lineItems = {
                val hl = prefs.getBoolean(hlKey, false)
                listOf<Pair<String, () -> Unit>>(
                    "ابدأ القراءة من هنا" to { stopPlaying(); views.forEach { it.alpha = 1f }; resumeAt = idx; resumeFrac = 0f; playAll(read, views, from = idx) },
                    (if (hl) "إزالة التلوين" else "تلوين النص") to { prefs.edit().putBoolean(hlKey, !hl).apply(); paintHl() },
                    "إضافة ملاحظة" to {
                        val box = android.widget.EditText(this).apply { setText(prefs.getString(ntKey, "")); hint = "ملاحظتك على هذا السطر" }
                        android.app.AlertDialog.Builder(this).setTitle("ملاحظة").setView(box).setNegativeButton("إلغاء", null)
                            .setPositiveButton("حفظ") { _, _ ->
                                val t = box.text.toString().trim(); prefs.edit().putString(ntKey, t).apply()
                                note.text = t; note.visibility = if (t.isEmpty()) View.GONE else View.VISIBLE
                            }.show()
                        Unit
                    })
            }
            // سطر نصي، أو صف خلايا: كل خلية لها كلماتها
            if (view is TextView) onWordLongPress(view) { lineItems() }
            else (view as? android.view.ViewGroup)?.let { g -> for (k in 0 until g.childCount) (g.getChildAt(k) as? TextView)?.let { c -> onWordLongPress(c) { lineItems() } } }
        }
'''+s[b:]

# أزرار الكلمات وبطاقاتها
rep('    }, word, true, 22)\n','    }, word, true, 22).also { wordMenu(it, word) }\n')
rep('        ).let { sounding(it, en, true, 22) { remember(en) } }','        ).let { sounding(it, en, true, 22) { remember(en) } }.also { wordMenu(it, en) }')
rep('col.addView(card(english(w.en, 36f), text(w.ar, 26f, TEXT, true).apply { gravity = Gravity.CENTER }), lp(16))',
    'col.addView(card(english(w.en, 36f), text(w.ar, 26f, TEXT, true).apply { gravity = Gravity.CENTER }).also { wordMenu(it, w.en) }, lp(16))')
rep('col.addView(card(english(w.en, 38f), meaning, english(w.example, 18f, false)), lp(16))',
    'col.addView(card(english(w.en, 38f), meaning, english(w.example, 18f, false)).also { wordMenu(it, w.en) }, lp(16))')
if 'import android.view.MotionEvent\n' not in s: rep('import android.view.Gravity\n','import android.view.Gravity\nimport android.view.MotionEvent\n')
save('MainActivity.kt',s,nl)

s,nl=load('Words.kt')
rep('        heard.any { norm(it) == norm(word) || norm(it) == DIGITS[norm(word)] }\n}',
'''        heard.any { norm(it) == norm(word) || norm(it) == DIGITS[norm(word)] }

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
}''')
save('Words.kt',s,nl)

s,nl=load('Karaoke.kt')
rep('    /** موضع الكلمة المعروضة التي تقابل','''    /** بداية الكلمة المعروضة عند [offset] كنسبة من مدة الجملة كلها، لبدء القراءة من عندها. */
    fun fractionAt(text: String, offset: Int, parts: List<String>, voice: Map<String, String>, timings: Map<String, Clip>): Float {
        val unit = Regex("\\\\S+").findAll(text).takeWhile { it.range.last < offset }.sumOf { units(it.value) }
        var seen = 0; var total = 0L; var at = -1L
        for (p in parts) {
            val key = if (p.startsWith("§")) p.substring(1) else null
            val clip = key?.let { voice[it] }?.let { timings[it] }
            val n = key?.let { words(it) } ?: 1
            if (at < 0 && unit < seen + n) at = total + (clip?.starts?.getOrNull(unit - seen) ?: 0)
            seen += n; total += clip?.duration ?: 400L
        }
        return if (total == 0L || at < 0) 0f else (at - 80).coerceAtLeast(0) / total.toFloat()
    }

    /** موضع الكلمة المعروضة التي تقابل''')
save('Karaoke.kt',s,nl)
s,nl=load('../../../../../test/java/com/iqadam/english/KaraokeTest.kt')
rep('''        assertEquals("bye", word("He is here. 2. Good bye", parts, 1, 700))
    }
''','''        assertEquals("bye", word("He is here. 2. Good bye", parts, 1, 700))
    }

    @Test fun startsReadingAtTheChosenWord() {
        assertEquals((600 - 80) / 1500f, Karaoke.fractionAt("He is here.", 3, listOf("§he is here"), voice, timings), 0.001f)
    }

    @Test fun acceptsTheWordAndItsHomophones() {
        assertEquals(true, Words.pronounced("sun", listOf("Son")))
        assertEquals(true, Words.pronounced("cat", listOf("a cat")))
        assertEquals(false, Words.pronounced("cat", listOf("cut")))
    }
''')
save('../../../../../test/java/com/iqadam/english/KaraokeTest.kt',s,nl)
print('ok')
