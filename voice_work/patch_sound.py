import io
p='F:/school/english_app/app/src/main/java/com/iqadam/english/MainActivity.kt'
s=io.open(p,encoding='utf8',newline='').read()
nl='\r\n' if '\r\n' in s else '\n'
s=s.replace('\r\n','\n')
def rep(a,b,count=1):
    global s
    n=s.count(a)
    assert n==count,(n,a)
    s=s.replace(a,b)

comp='''    // ---------- أزرار الصوت الموحدة ----------
    private var soundGen = 0
    private var soundUi: ((Boolean, Float) -> Unit)? = null
    /** ينتقل بالقراءة المتتابعة إلى جملة (زر السابقة). */
    private var seek: ((Int) -> Unit)? = null

    private fun cancelSound() { soundGen++; soundUi?.invoke(false, 0f); soundUi = null }

    /** يشغّل صوتًا واحدًا ويبلّغ زرّه بالتقدّم حتى ينتهي. */
    private fun playSound(ui: (Boolean, Float) -> Unit, start: () -> Unit) {
        stopPlaying(); start()
        if (!player.isSpeaking) return
        val mine = ++soundGen; soundUi = ui; ui(true, 0f)
        val tick = object : Runnable { override fun run() {
            if (mine != soundGen) return
            if (player.isSpeaking) { ui(true, player.fraction()); window.decorView.postDelayed(this, 50) }
            else { ui(false, 1f); soundUi = null }
        } }
        window.decorView.postDelayed(tick, 50)
    }

    private fun oval(color: String) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(color)) }
    private fun playIcon(s: String) = ImageView(this).apply {
        setImageResource(R.drawable.ic_play); imageTintList = ColorStateList.valueOf(Color.WHITE); setPadding(dp(8), dp(8), dp(8), dp(8))
        background = oval(if (Library.geminiParts(s, voice).isEmpty()) "#C3CAD8" else "#3D5AF1")
    }

    /** زر الجملة: استمع (وببطء) مع نوطة تتلون أثناء القراءة. */
    private fun listenRow(s: String, label: String = "استمع", base: Boolean = false, slowPill: Boolean = true, auto: Boolean = false, custom: (() -> Unit)? = null): LinearLayout {
        val line = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
        val note = NoteView(this)
        fun pill(name: String, slow: Boolean, icon: Boolean): Pair<View, () -> Unit> {
            val image = if (icon) playIcon(s) else null
            val cap = text(name, 14f, TEXT, true)
            var on = false
            val box = LinearLayout(this).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER; minimumHeight = dp(46)
                background = shape("#E4E9F2", 23); isClickable = true; isFocusable = true
                setPadding(dp(if (icon) 14 else 18), dp(5), dp(if (icon) 6 else 18), dp(5))
                image?.let { addView(it, LinearLayout.LayoutParams(dp(36), dp(36)).apply { leftMargin = dp(8) }) }
                addView(cap)
            }
            val ui: (Boolean, Float) -> Unit = { playing, f ->
                on = playing; note.fill = f
                cap.text = if (playing) "إيقاف" else name
                image?.setImageResource(if (playing) R.drawable.ic_stop else R.drawable.ic_play)
            }
            val play = { playSound(ui) { if (custom != null) custom() else say(s, slow) } }
            box.setOnClickListener { if (on) { player.stop(); cancelSound() } else play() }
            return box to play
        }
        val (main, play) = pill(label, base, true)
        line.addView(main, LinearLayout.LayoutParams(-2, -2))
        if (slowPill) line.addView(pill("ببطء", true, false).first, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
        line.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        line.addView(note, LinearLayout.LayoutParams(dp(36), dp(36)))
        if (auto) line.postDelayed({ if (line.isAttachedToWindow) play() }, 400)
        return line
    }

    /** يجعل أي بطاقة تُسمَع بالضغط وتضيف لها النوطة. */
    private fun <T : LinearLayout> sounding(box: T, s: String, slow: Boolean = false, noteSize: Int = 28, also: () -> Unit = {}): T {
        val note = NoteView(this)
        var on = false
        box.addView(note, LinearLayout.LayoutParams(dp(noteSize), dp(noteSize)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(4) })
        box.isClickable = true; box.isFocusable = true
        box.setOnClickListener {
            if (on) { player.stop(); cancelSound() } else { playSound({ playing, f -> on = playing; note.fill = f }) { say(s, slow) }; also() }
        }
        return box
    }

    /** زر الكلمة: الكلمة وتحتها النوطة. */
    private fun wordChip(word: String, label: CharSequence, size: Float) = sounding(LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(8), dp(10), dp(8), dp(8))
        background = shape("#FFFFFF", 16); elevation = dp(1).toFloat()
        addView(text("", size, TEXT, true).apply { text = label; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_LTR })
    }, word, true, 22)

'''
rep('    private fun say(s: String, slow: Boolean = false) {\n        player.rate', comp+'    private fun say(s: String, slow: Boolean = false) {\n        cancelSound()\n        player.rate')

# stop / screen / sequence
rep('private fun stopPlaying() { onUtterance = null;','private fun stopPlaying() { cancelSound(); onUtterance = null;')
rep('player.stop(); playingSeq = false; dockToggle = null; dockOrb = null\n','player.stop(); playingSeq = false; dockToggle = null; dockOrb = null\n        cancelSound(); seek = null\n')
rep('        setSeq(true)\n        go(from)\n','        cancelSound()\n        seek = { i -> gen++; player.stop(); setSeq(true); go(i.coerceIn(0, texts.lastIndex)) }\n        setSeq(true)\n        go(from)\n')

# player bar
rep('val bs = if (compact) 40 else 50; val ps = if (compact) 46 else 56; val os = if (compact) 52 else 72',
    'val bs = if (compact) 40 else 46; val ps = if (compact) 46 else 54; val os = if (compact) 52 else 66')
rep('        val leftCap = text(leftLabel,','''        fun speedLabel() = "${voiceRate()}×"
        val speedText = text(speedLabel(), 13f, "#3D5AF1", true).apply { gravity = Gravity.CENTER }
        val speed = android.widget.FrameLayout(this).apply {
            background = oval("#FFFFFF"); elevation = dp(3).toFloat()
            addView(speedText, android.widget.FrameLayout.LayoutParams(-1, -1))
            setOnClickListener {
                val steps = listOf(8, 9, 10, 11, 12); val now = prefs.getInt("rate", 10)
                prefs.edit().putInt("rate", steps.firstOrNull { it > now } ?: steps.first()).apply()
                speedText.text = speedLabel()
            }
        }
        val prev = circle(R.drawable.ic_prev, "#FFFFFF", "#3D5AF1", bs).apply { elevation = dp(3).toFloat(); contentDescription = "الجملة السابقة" }
        prev.setOnClickListener { val s = seek; if (s != null) s(playPos - 1) else onPlay() }
        val leftCap = text(leftLabel,''')
rep('''            addView(cell(left, leftCap, bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(orb,''','''            addView(cell(left, leftCap, bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(cell(speed, text("السرعة", if (compact) 10f else 11f, DIM), bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(orb,''')
rep('''            addView(cell(right, rightCap, ps, ps), LinearLayout.LayoutParams(0, -2, 1f))''','''            addView(cell(prev, text("السابقة", if (compact) 10f else 11f, DIM), bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(cell(right, rightCap, ps, ps), LinearLayout.LayoutParams(0, -2, 1f))''')
rep('setPadding(dp(16), dp(if (compact) 6 else 12), dp(16), dp(if (compact) 4 else 8))','setPadding(dp(8), dp(if (compact) 6 else 12), dp(8), dp(if (compact) 4 else 8))')

# call sites
rep('col.addView(button("استمع") { say(word, true) }, lp(20))\n        col.postDelayed({ say(word, true) }, 400)\n        val field',
    'col.addView(listenRow(word, base = true, slowPill = false, auto = true), lp(20))\n        val field')
rep('b.visibility = View.GONE\n            col.addView(english(w.en, 34f), lp(12)); say(w.en)\n',
    'b.visibility = View.GONE\n            col.addView(english(w.en, 34f), lp(12)); col.addView(listenRow(w.en, auto = true), lp(8))\n')
rep('''        col.addView(button("استمع") { say(w.en) }, lp(14))
        col.addView(button("ببطء") { say(w.en, true) }, lp())
        col.addView(text("كررها''','''        col.addView(listenRow(w.en, auto = true), lp(14))
        col.addView(text("كررها''')
rep('        col.postDelayed({ say(w.en) }, 400)\n    }\n\n','    }\n\n')
rep('l.sentences.forEach { (en, ar) -> col.addView(card(english(en, 19f), text(ar, 16f, DIM).apply { gravity = Gravity.CENTER }).apply { setOnClickListener { say(en) } }, lp(8)) }',
    'l.sentences.forEach { (en, ar) -> col.addView(sounding(card(english(en, 19f), text(ar, 16f, DIM).apply { gravity = Gravity.CENTER }), en), lp(8)) }')
rep('''        col.addView(button("استمع") { say(en) }, lp(14))
        col.addView(button("ببطء", "#E5E7EB", TEXT) { say(en, true) }, lp())
        col.postDelayed({ say(en) }, 400)''','        col.addView(listenRow(en, auto = true), lp(14))')
rep('col.addView(button("استمع", "#E5E7EB", TEXT) { say(en) }, lp(12))','col.addView(listenRow(en), lp(12))')
rep('col.addView(button("استمع للنص", "#E5E7EB", TEXT) { say(l.reading) }, lp(12))','col.addView(listenRow(l.reading, "استمع للنص"), lp(12))')
rep('''                button("استمع", "#E4E9F2", TEXT) { say(sentence) }), lp(10))''','''                listenRow(sentence)), lp(10))''')
rep('''col.addView(columns(item.text.split('|').map { w -> button(w.trim(), "#FFFFFF", TEXT) { say(w.trim(), true) }.apply { textSize = 20f } }), lp(8))''',
    '''col.addView(columns(item.text.split('|').map { w -> wordChip(w.trim(), w.trim(), 20f) }), lp(8))''')
rep('''                    col.addView(card(tappable(item.text, 20f), columns(listOf(
                        button("استمع", "#E4E9F2", TEXT) { say(item.text, true) },
                        button("اقرأ", "#E4E9F2", TEXT) {''','''                    col.addView(card(tappable(item.text, 20f), listenRow(item.text, base = true, slowPill = false), columns(listOf(
                        button("اقرأ", "#E4E9F2", TEXT) {''')
rep('''                    button(w, "#FFFFFF", TEXT) { say(w, true) }.apply { text = vowel(w, l.heads[i]); textSize = 22f }''',
    '''                    wordChip(w, vowel(w, l.heads[i]), 22f)''')
rep('''            c.addView(columns(listOf(
                button("استمع", "#E4E9F2", TEXT) { say(en, true) },
                button("اقرأ") {''','''            c.addView(listenRow(en, base = true, slowPill = false), lp(8))
            c.addView(columns(listOf(
                button("اقرأ") {''')
rep('''        col.addView(button("أعد الصوت") { say(word, true) }, lp(20))
        col.postDelayed({ say(word, true) }, 400)''','        col.addView(listenRow(word, base = true, slowPill = false, auto = true), lp(20))')
rep('''        ).apply { setOnClickListener { say(en, true); remember(en) } }''','''        ).let { sounding(it, en, true, 22) { remember(en) } }''')
rep('''        col.addView(button("استمع") { say(w.en) }, lp(14))
        col.addView(button("ببطء") { say(w.en, true) }, lp())
        col.addView(button("استمع للجملة") { say(w.example) }, lp())''','''        col.addView(listenRow(w.en), lp(14))
        col.addView(listenRow(w.example, "استمع للجملة", slowPill = false), lp(8))''')
rep('''            col.addView(button("استمع مرة أخرى") { say(w.en) }, lp(20))
            col.postDelayed({ say(w.en) }, 400)
        } else col.addView(card(english(w.en, 34f)).apply { setOnClickListener { say(w.en) } }, lp(20))''','''            col.addView(listenRow(w.en, auto = true), lp(20))
        } else col.addView(sounding(card(english(w.en, 34f)), w.en), lp(20))''')
rep('col.addView(button("تلميح صوتي", "#E5E7EB", TEXT) { say(w.en, true) }, lp(12))','col.addView(listenRow(w.en, "تلميح صوتي", base = true, slowPill = false), lp(12))')
rep('col.addView(button("استمع", "#E5E7EB", TEXT) { say(w.en) }, lp(12))','col.addView(listenRow(w.en), lp(12))')

# role play: same button, keeps auto-advance
rep('col.addView(button("أعد", "#E5E7EB", TEXT) { speakIt() }, lp(10))\n            col.postDelayed({ speakIt() }, 350)',
    'col.addView(listenRow(l.en, slowPill = false, auto = true, custom = speakIt), lp(10))')

# talk screen: the three buttons become the player bar
a=s.index('        col.addView(titled("Listen|استمع للمحادثة"')
b=s.index('        t.lines.forEach { l ->\n            val first',a)
s=s[:a]+s[b:]
a=s.index('    @Suppress("UNUSED_PARAMETER") private fun pitchOf')
end=s.rindex('        }, lp(18))\n',0,a)+len('        }, lp(18))\n')
dockcode='''        fun meanCap() = if (arabic) "إخفاء الترجمة" else "إظهار الترجمة"
        var at = 0; var frac = 0f
        val root = scroll!!.parent as LinearLayout
        root.addView(dock({ if (at > 0 || frac > .02f) "متابعة" else "استماع" }, R.drawable.ic_text, meanCap(),
            { arabic = !arabic; arabics.forEach { it.visibility = if (arabic) View.VISIBLE else View.GONE }; dockLeftCap?.text = meanCap() },
            { playAll(t.lines.map { it.en }, views, { i -> pitchOf(people, t.lines[i].who) }, at.coerceIn(0, t.lines.lastIndex), frac) },
            { views.forEach { it.alpha = 1f }; at = playPos; frac = playFrac }, compact = true), root.indexOfChild(scroll) + 1, LinearLayout.LayoutParams(-1, -2))
'''
s=s[:end]+dockcode+s[end:]
io.open(p,'w',encoding='utf8',newline='').write(s.replace('\n',nl))
print('ok')
