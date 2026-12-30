package com.iqadam.english

import android.app.Activity
import java.io.File
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.text.style.ClickableSpan
import android.text.method.LinkMovementMethod
import android.text.TextPaint
import android.text.Spanned
import android.text.SpannableString
import android.provider.OpenableColumns
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import java.time.LocalDate
import java.util.Locale

private const val PRIMARY = "#14305C"
private const val TEXT = "#171C26"
private const val DIM = "#596172"
private const val GOOD = "#10B981"
private const val BAD = "#EF4444"
private const val SPEAK_REQ = 7
private const val PICK_REQ = 8
/** الاختبارات تطفئه حتى لا تسأل الإنترنت. */
internal var autoUpdate = System.getProperty("shots.dir") == null

class MainActivity : Activity() {
    private lateinit var topics: List<Topic>
    private lateinit var col: LinearLayout
    private lateinit var lessons: List<Lesson>
    private lateinit var stories: List<Story>
    private lateinit var talks: List<Talk>
    private lateinit var units: List<Unit_>
    private val pages: List<Page> by lazy {
        val lessonOf = assets.open("page_lessons.tsv").bufferedReader().readLines().filter { it.isNotBlank() }.associate { l -> l.split('\t').let { it[0].toInt() to it[1].toInt() } }
        Book.parse(assets.open("book.txt").bufferedReader().readText(), lessonOf)
    }
    private lateinit var prompts: List<Pair<String, String>>
    private lateinit var sounds: List<ClassLesson>
    /** الملفات الكبيرة تُقرأ في الخلفية حتى تظهر الشاشة الأولى فورًا. */
    private val dict: Map<String, String> by lazy {
        lessons.flatMap { it.words }.associate { it.en.lowercase() to it.ar } + topics.flatMap { it.words }.associate { it.en.lowercase() to it.ar } +
            Library.glossary(assets.open("glossary.tsv").bufferedReader().readText())
    }
    private var meaningBar: TextView? = null
    private var unmark: (() -> Unit)? = null
    private var scroll: ScrollView? = null
    /** يوقف ما يجري في الشاشة الحالية (تمرير، قراءة متتابعة) عند مغادرتها. */
    private var leave: (() -> Unit)? = null
    private var onUtterance: ((String) -> Unit)? = null
    private var speakOrb: SpeakOrb? = null
    private var dockToggle: ((Boolean) -> Unit)? = null
    private var dockOrb: SpeakOrb? = null
    private var playingSeq = false
    private var playPos = 0
    private var playFrac = 0f
    private var lastTab = 0
    private var dockTrPaint: (() -> Unit)? = null
    /** مفتاح ترجمة واحد لكل الشاشات: القصة والمحادثة والمعهد والواجب. */
    private fun trOn() = prefs.getBoolean("autoar", false)
    private val translations: Map<String, String> by lazy {
        assets.open("translations.tsv").bufferedReader().readLines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
    }
    private fun arabicLine(ar: String) = text(ar, 15f, DIM).apply {
        textDirection = View.TEXT_DIRECTION_RTL; setPadding(0, dp(4), 0, 0); visibility = if (trOn()) View.VISIBLE else View.GONE
    }
    private fun setSeq(on: Boolean) { playingSeq = on; dockToggle?.invoke(on); keepAwake(on); if (inBack) ListenService.update() }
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
    private val player by lazy { ClipPlayer(this, { voice }, { timings }, { id -> runOnUiThread { onUtterance?.invoke(id) } }).also { p -> p.onState = { on -> if (dockOrb != null) dockOrb?.setActive(on) else speakOrb?.setActive(on) }; p.onLost = { pauseReading() } } }
    /** null في الرئيسية؛ وإلا ما يفعله زر الرجوع. */
    private var back: (() -> Unit)? = null
    private var onSpoken: ((List<String>) -> Unit)? = null
    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        WaveDrawable.reduceMotion = android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        super.onCreate(savedInstanceState)
        Thread { runCatching { dict; pages; voice; sheets; storyNotes } }.start()
        topics = Words.parse(assets.open("words.tsv").bufferedReader().readText())
        lessons = Course.parse(assets.open("a1.txt").bufferedReader().readText())
        stories = Library.stories(assets.open("stories.txt").bufferedReader().readText()).sortedBy { it.level } // الأسهل أولًا، والرقم = الترتيب
        talks = Library.talks(assets.open("talks.txt").bufferedReader().readText())
        units = Course2.parse(assets.open("lessons.txt").bufferedReader().readText())
        sounds = Institute.parse(assets.open("sounds.txt").bufferedReader().readText())
        prompts = assets.open("prompts.txt").bufferedReader().readLines().filter { '|' in it }.map { it.substringBefore('|') to it.substringAfter('|') }
        Reminder.schedule(this)
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        home()
        Thread { dict.size; pages.size }.start()
        if (savedInstanceState == null) { receive(intent); openReport(intent) }
        if (autoUpdate) lookForUpdate()
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); receive(intent); openReport(intent) }
    /** نقرة إشعار تقرير الأسبوع. */
    private fun openReport(i: Intent?) { if (i?.getBooleanExtra("report", false) == true) { i.removeExtra("report"); section = 3; weekly(if (LocalDate.now().dayOfWeek.value == 1) 1 else 0) } }

    /** صور أو ملفات وصلت بزر «مشاركة» من المعرض أو واتساب، بأي عدد. */
    private fun receive(i: Intent?) {
        @Suppress("DEPRECATION") val uris: List<Uri> = when (i?.action) {
            Intent.ACTION_SEND -> listOfNotNull(i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            else -> return
        }
        i.action = null
        keepAll(uris)
    }

    /** ينسخ في الخلفية حتى لا تتجمد الشاشة مع العدد الكبير. */
    private fun keepAll(uris: List<Uri>) {
        if (uris.isEmpty()) return
        section = 3
        Toast.makeText(this, "جارٍ حفظ ${uris.size}...", Toast.LENGTH_SHORT).show()
        Thread {
            val saved = uris.count { u -> runCatching { keep(u) }.isSuccess }
            runOnUiThread { if (!isDestroyed) { Toast.makeText(this, "حُفظ $saved من ${uris.size}", Toast.LENGTH_LONG).show(); inbox() } }
        }.start()
    }

    override fun onDestroy() { Updates.onChange = null; player.onState = null; player.onLost = null; leave?.invoke(); window.decorView.removeCallbacks(clock); ListenService.host = null; if (ListenService.on) ListenService.stop(this); player.release(); prefs.unregisterOnSharedPreferenceChangeListener(prefsListener); thumbs.shutdown(); super.onDestroy() }
    /** قراءة القصة أو المحادثة مستمرة والتطبيق ليس في المقدمة (الشاشة مطفية). */
    private var inBack = false
    override fun onPause() {
        super.onPause()
        // نبدأ الخدمة هنا والتطبيق ما زال في المقدمة: النظام يمنع بدءها بعد ذلك
        if (playingSeq && dockPlay != null && prefs.getBoolean("bg", true) && !isFinishing) { ListenService.host = listenHost; inBack = ListenService.start(this); backSince = android.os.SystemClock.elapsedRealtime() }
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
        Updates.onChange?.invoke() // قد يكون راجعًا من صفحة السماح بالتثبيت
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
    private var backSince = 0L
    /** ما بعد هذه القصة أو المحادثة من الدرجات المفتوحة، ثم يعود إلى أولها. */
    private fun <T> following(all: List<T>, now: T, key: String, level: (T) -> Int, title: (T) -> String): T {
        val seen = read(key); val top = Library.unlocked(all.map(level), all.map { title(it) in seen })
        return all.drop(all.indexOf(now) + 1).firstOrNull { level(it) <= top } ?: all.first()
    }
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

    private var shownDay = 0L
    /** فُتح التطبيق في يوم جديد وهو باقٍ في الذاكرة: تُبنى الأقسام من جديد بخطوات اليوم. */
    override fun onStart() {
        super.onStart()
        if (shell == null || shownDay == today()) return
        shownDay = today(); dirty.fill(true)
        if (shellShown) tabFn(section)
    }

    @Deprecated("") override fun onBackPressed() { back?.invoke() ?: @Suppress("DEPRECATION") super.onBackPressed() }

    // ---------- أدوات الواجهة ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun shape(color: String, radius: Int = 18) = GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = dp(radius).toFloat() }

    /** القسم الحالي (اليوم، المكتبة، المعهد): يبقى مظللًا، والرجوع يعيدك إليه. */
    private var section = 0

    /**
     * إطار موحّد لكل الشاشات: رئيسية (عنوان كبير)، فرعية (شريط رجوع ثابت)،
     * تمرين [focus] (زر خروج وشريط تقدّم بلا شريط سفلي).
     */
    private fun screen(title: String, backTo: (() -> Unit)?, tab: Int = -1, sub: String? = null, focus: Boolean = false) {
        if (backTo == null && tab >= 0) { tabScreen(title, tab, sub); return }
        shellShown = false
        leave?.invoke(); leave = null; onUtterance = null; player.stop(); playingSeq = false; dockToggle = null; dockStop = null; dockPlay = null; autoNext = null; dockOrb = null
        cancelSound(); seek = null; keepAwake(false)
        readTitle = title.substringBefore('|')
        if (tab >= 0) section = tab
        back = backTo ?: if (tab > 0) ({ home() }) else null; onSpoken = null
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; clipToPadding = false; clipChildren = false; setPadding(dp(16), dp(8), dp(16), dp(28)) }
        val sc = ScrollView(this).apply { isFillViewport = true; addView(col) }
        scroll = sc
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; fitsSystemWindows = true }
        if (backTo != null) root.addView(topBar(title, backTo, focus))
        root.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))
        unmark = null
        meaningBar = text("", 20f, "#FFFFFF", true).apply { gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#C2410C")); setPadding(dp(14), dp(12), dp(14), dp(12)); visibility = View.GONE }
        meaningBar?.setOnClickListener { unmark?.invoke(); unmark = null; meaningBar?.visibility = View.GONE }
        root.addView(meaningBar, LinearLayout.LayoutParams(-1, -2))
        if (!focus) root.addView(navBar(section), LinearLayout.LayoutParams(-1, -2))
        val frame = android.widget.FrameLayout(this)
        frame.addView(root, android.widget.FrameLayout.LayoutParams(-1, -1))
        val orb = SpeakOrb(this)
        frame.addView(orb, android.widget.FrameLayout.LayoutParams(dp(76), dp(76), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        orb.setOnClickListener { player.stop() }
        orb.setActive(player.isSpeaking)
        speakOrb = orb
        sc.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ -> orb.translationY = -(frame.height - bottom - 0f + dp(10)) }
        setContentView(frame)
        if (backTo == null) {
            val order = listOf(0, 1, 4, 2, 3); val dir = order.indexOf(section) - order.indexOf(lastTab); lastTab = section
            sc.alpha = 0f; sc.translationX = -dir.coerceIn(-1, 1) * resources.displayMetrics.widthPixels * .28f
            sc.animate().alpha(1f).translationX(0f).setDuration(260).setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
        }
        if (backTo == null) {
            val head = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18)); background = WaveDrawable(tint = Color.parseColor(Tokens.accentOf(section))); setPadding(dp(22), dp(22), dp(22), dp(48))
                addView(titled(title, 24f, "#FFFFFF"))
                if (sub != null) addView(text(sub, 14f, "#E4E9F2"))
            }
            col.addView(head, LinearLayout.LayoutParams(-1, -2).apply { setMargins(-dp(16), -dp(8), -dp(16), 0) })
        } else if (sub != null) col.addView(text(sub, 14f, DIM), lp(4))
    }

    private fun gradient(from: String, to: String, radius: Int) =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(from), Color.parseColor(to))).apply { cornerRadius = dp(radius).toFloat() }

    private fun topBar(title: String, backTo: () -> Unit, focus: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE); elevation = dp(4).toFloat()
        val line = LinearLayout(this@MainActivity).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(6), dp(16), dp(6)) }
        line.addView(text(if (focus) "✕" else "→", 22f, PRIMARY, true).apply {
            gravity = Gravity.CENTER; background = shape("#E4E9F2", 14); setOnClickListener { backTo() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        line.addView(titled(title, 18f, TEXT).apply { setPadding(0, 0, dp(12), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(line)
        // عنوان مثل «كلمة 3 / 8» يظهر معه شريط تقدّم
        Regex("(\\d+) / (\\d+)").find(title)?.let { m ->
            addView(android.widget.ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = m.groupValues[2].toInt(); progress = m.groupValues[1].toInt()
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                progressTintList = ColorStateList.valueOf(Color.parseColor(PRIMARY))
            }, LinearLayout.LayoutParams(-1, dp(6)))
        }
    }

    /** صف موحّد لكل القوائم: أيقونة القسم ثم العنوان وسطر توضيحي. */
    private fun row(title: String, note: String, enabled: Boolean = true, look: Triple<Int, String, String>? = null, onTap: () -> Unit) = LinearLayout(this).apply {
        layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
        background = shape("#FFFFFF", 22); elevation = dp(1).toFloat(); alpha = if (enabled) 1f else 0.55f
        val (res, color, back) = look ?: when (section) {
            2 -> Triple(R.drawable.ic_school, "#0F766E", "#CCFBF1")
            3 -> Triple(R.drawable.ic_settings, "#14305C", "#E4E9F2")
            else -> Triple(R.drawable.ic_library, "#14305C", "#E4E9F2")
        }
        addView(tile(res, color, back, look != null))
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(14), 0)
            addView(titled(title, 17f, TEXT))
            addView(text(note, 13f, DIM).apply { textDirection = View.TEXT_DIRECTION_RTL })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        if (enabled) {
            foreground = RippleDrawable(ColorStateList.valueOf(0x22000000), null, shape("#FFFFFF", 22))
            setOnClickListener { onTap() }
        }
    }

    private fun icon(res: Int, color: String, size: Int) = ImageView(this).apply {
        setImageResource(res); imageTintList = ColorStateList.valueOf(Color.parseColor(color))
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    /** مربع ملوّن صغير بداخله أيقونة. */
    private fun tile(res: Int, color: String, back: String, exact: Boolean = false) = android.widget.FrameLayout(this).apply {
        background = shape(if (exact) back else "#E4E9F2", 16)
        addView(icon(res, if (exact) color else PRIMARY, 26), android.widget.FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
    }

    private val navOrder = listOf(0, 1, 4, 2, 3)
    private fun navTones() = navOrder.map { Color.parseColor(Tokens.edgeHex(it)) to Color.parseColor(Tokens.accentOf(it)) }

    // ---------- الأقسام الخمسة كورقة واحدة تُسحب ----------
    private var shell: android.widget.FrameLayout? = null
    private var pager: TabPager? = null
    private var shellNav: LiquidNav? = null
    private var shellMeaning: TextView? = null
    private var shellOrb: SpeakOrb? = null
    private var shellShown = false
    private var prebuilding = -1
    private val pageState = arrayOfNulls<Pair<LinearLayout, ScrollView>>(5)
    private val dirty = BooleanArray(5) { true }
    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (prebuilding < 0) { val cur = navOrder.indexOf(section); for (k in 0..4) if (k != cur) dirty[k] = true }
    }
    private fun tabFn(tab: Int) { when (tab) { 0 -> home(); 1 -> more(); 2 -> classList(); 4 -> dictionary(); else -> settings() } }

    private fun ensureShell() {
        if (shell != null) return
        val labels = listOf("اليوم", "المكتبة", "القاموس", "المعهد", "الإعدادات")
        val icons = listOf(R.drawable.ic_today, R.drawable.ic_library, R.drawable.ic_dict, R.drawable.ic_school, R.drawable.ic_settings)
        lateinit var pg: TabPager
        val nav = LiquidNav(this, labels, icons, 0, Color.parseColor(Tokens.accentOf(0)), null, 0L) { i -> pg.goTo(i, true) }
        pg = TabPager(this, 5, { i -> arrived(i) }, { r -> nav.select(r, Color.parseColor(Tokens.accentOf(navOrder[r]))) }, { p -> nav.follow(p) })
        val meaning = text("", 20f, "#FFFFFF", true).apply { gravity = Gravity.CENTER; setBackgroundColor(Color.parseColor("#C2410C")); setPadding(dp(14), dp(12), dp(14), dp(12)); visibility = View.GONE
            setOnClickListener { unmark?.invoke(); unmark = null; visibility = View.GONE } }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; fitsSystemWindows = true }
        root.addView(pg, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(meaning, LinearLayout.LayoutParams(-1, -2))
        root.addView(nav, LinearLayout.LayoutParams(-1, -2))
        val frame = android.widget.FrameLayout(this)
        frame.addView(root, android.widget.FrameLayout.LayoutParams(-1, -1))
        val orb = SpeakOrb(this)
        frame.addView(orb, android.widget.FrameLayout.LayoutParams(dp(76), dp(76), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        pg.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ -> orb.translationY = -(frame.height - bottom - 0f + dp(10)) }
        pager = pg; shellNav = nav; shellMeaning = meaning; shellOrb = orb; shell = frame
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    /** وصلت الورقة إلى قسم: نضبط الحالة العامة له، ونعيد بناءه إن تغيّرت بياناته. */
    private fun arrived(i: Int) {
        val tab = navOrder[i]
        section = tab; back = if (tab > 0) ({ home() }) else null
        pageState[i]?.let { col = it.first; scroll = it.second }
        unmark?.invoke(); unmark = null; shellMeaning?.visibility = View.GONE
        if (dirty[i]) tabFn(tab) else schedulePrebuild()
    }

    private val prebuild: Runnable = object : Runnable {
        override fun run() {
            if (!shellShown || prebuilding >= 0) return
            val cur = navOrder.indexOf(section)
            val next = (0..4).firstOrNull { dirty[it] && it != cur } ?: return
            val sCol = col; val sScroll = scroll; val sSection = section; val sBack = back; val sMeaning = meaningBar; val sOrb = speakOrb; val sUnmark = unmark
            prebuilding = next
            try { tabFn(navOrder[next]) } catch (_: Exception) { dirty[next] = false } finally {
                prebuilding = -1; col = sCol; scroll = sScroll; section = sSection; back = sBack; meaningBar = sMeaning; speakOrb = sOrb; unmark = sUnmark
            }
            window.decorView.postDelayed(this, 250)
        }
    }
    private fun schedulePrebuild() { val d = window.decorView; d.removeCallbacks(prebuild); d.postDelayed(prebuild, 700) }

    private fun tabScreen(title: String, tab: Int, sub: String?) {
        val idx = navOrder.indexOf(tab)
        val pre = prebuilding >= 0
        if (!pre) { leave?.invoke(); leave = null; onUtterance = null; player.stop(); playingSeq = false; dockToggle = null; dockStop = null; dockPlay = null; autoNext = null; dockOrb = null; cancelSound(); seek = null; keepAwake(false); shownDay = today(); section = tab; back = if (tab > 0) ({ home() }) else null; onSpoken = null; unmark = null }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; clipToPadding = false; clipChildren = false; setPadding(dp(16), dp(8), dp(16), dp(28)) }
        val sc = ScrollView(this).apply { isFillViewport = true; addView(c) }
        col = c; scroll = sc
        ensureShell()
        val holder = pager!!.holders[idx]
        holder.removeAllViews(); holder.addView(sc, android.widget.FrameLayout.LayoutParams(-1, -1))
        pageState[idx] = c to sc; dirty[idx] = false
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = WaveDrawable(tint = Color.parseColor(Tokens.accentOf(tab))); setPadding(dp(22), dp(22), dp(22), dp(48))
            addView(titled(title, 24f, "#FFFFFF"))
            if (sub != null) addView(text(sub, 14f, "#E4E9F2"))
        }
        c.addView(head, LinearLayout.LayoutParams(-1, -2).apply { setMargins(-dp(16), -dp(8), -dp(16), 0) })
        if (!pre) {
            meaningBar = shellMeaning; meaningBar?.visibility = View.GONE
            speakOrb = shellOrb; shellOrb?.setOnClickListener { player.stop() }; shellOrb?.setActive(player.isSpeaking)
            if (!shellShown) { setContentView(shell); shellShown = true }
            pager!!.jump(idx); shellNav?.select(idx, Color.parseColor(Tokens.accentOf(tab)))
            schedulePrebuild()
        }
    }

    private fun navBar(sel: Int): View {
        val ids = listOf(0, 1, 4, 2, 3)
        val labels = listOf("اليوم", "المكتبة", "القاموس", "المعهد", "الإعدادات")
        val icons = listOf(R.drawable.ic_today, R.drawable.ic_library, R.drawable.ic_dict, R.drawable.ic_school, R.drawable.ic_settings)
        return LiquidNav(this, labels, icons, ids.indexOf(sel).coerceAtLeast(0), Color.parseColor(Tokens.accentOf(sel)), null, accents = ids.map { Color.parseColor(Tokens.accentOf(it)) }) { i -> when (ids[i]) { 0 -> home(); 1 -> more(); 2 -> classList(); 4 -> dictionary(); else -> settings() } }
    }


    private fun lp(top: Int = 10) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private val fontRegular by lazy { resources.getFont(R.font.plex_regular) }
    private val fontBold by lazy { resources.getFont(R.font.plex_semibold) }

    private fun text(t: String, size: Float, color: String = TEXT, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(Color.parseColor(color))
        typeface = if (bold) fontBold else fontRegular
    }

    /** عنوان إنكليزي، وبجانبه «؟» تُظهر ترجمته. الصيغة: "English|العربية". */
    private fun titled(t: String, size: Float, color: String): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val en = t.substringBefore('|'); val ar = t.substringAfter('|', "")
        val line = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL }
        line.addView(text(en, size, color, true).apply { textDirection = View.TEXT_DIRECTION_LTR }, LinearLayout.LayoutParams(-2, -2).apply { weight = 0f })
        box.addView(line, LinearLayout.LayoutParams(-1, -2))
        if (ar.isEmpty()) return box
        val meaning = text(ar, size * 0.8f, color).apply { textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.LEFT; visibility = View.GONE }
        line.getChildAt(0).let { (it as TextView).maxWidth = resources.displayMetrics.widthPixels - dp(170) }
        line.addView(text("?", 14f, PRIMARY, true).apply {
            gravity = Gravity.CENTER; background = shape("#E4E9F2", 14)
            setOnClickListener { meaning.visibility = if (meaning.visibility == View.GONE) View.VISIBLE else View.GONE }
        }, LinearLayout.LayoutParams(dp(28), dp(28)).apply { leftMargin = dp(8) })
        box.addView(meaning, LinearLayout.LayoutParams(-1, -2))
        return box
    }

    private fun topicEn(ar: String) = mapOf("التحيات" to "Greetings", "العائلة" to "Family", "الأرقام" to "Numbers", "الألوان" to "Colors", "الطعام" to "Food", "المدرسة" to "School", "البيت" to "Home", "الأيام والأوقات" to "Days and time", "الجسم" to "Body", "الأفعال" to "Verbs", "السفر والمدينة" to "Travel and city")[ar] ?: ar

    private fun english(t: String, size: Float, bold: Boolean = true) = text(t, size, TEXT, bold).apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER }

    private fun button(label: String, color: String = PRIMARY, textColor: String = "#FFFFFF", onTap: (TextView) -> Unit) =
        text(label, 17f, textColor, true).apply {
            gravity = Gravity.CENTER; background = shape(color, 16); setPadding(dp(14), dp(14), dp(14), dp(14))
            foreground = RippleDrawable(ColorStateList.valueOf(0x33000000), null, shape("#FFFFFF", 16))
            isClickable = true; isFocusable = true; setOnClickListener { onTap(this) }
        }

    private fun card(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = shape("#FFFFFF", 22); elevation = dp(1).toFloat()
        setPadding(dp(16), dp(16), dp(16), dp(16)); views.forEach { addView(it, LinearLayout.LayoutParams(-1, -2)) }
    }

    // ---------- امتحان تلفظ كلمة ----------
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
            // الأرقام والرموز («/a/») ليست كلمات للتلفظ، لكنها تُلوَّن مثل غيرها
            items.addAll(extras(range ?: Regex("\\S+").findAll(t).firstOrNull { off >= it.range.first && off <= it.range.last + 1 }?.range))
            if (items.isEmpty()) return@setOnLongClickListener false
            held = true
            menu(range?.let { t.substring(it) }, items); true
        }
    }

    /** الكلمة كاملة بعلاماتها («dog.») التي يقع فيها هذا الموضع. */
    private fun wordAround(t: String, r: IntRange) = Regex("\\S+").findAll(t).firstOrNull { r.first in it.range }?.range ?: r

    /** تلوين محفوظ لكلمات نص: يعيد ما لُوّن سابقًا، ويعطي خيار «تلوين هذه الكلمة» للكلمة المضغوطة. [key] من موضع بدايتها. */
    private fun wordColor(tv: TextView, key: (Int) -> String): (IntRange) -> Pair<String, () -> Unit> {
        val body = tv.text as android.text.Spannable; val on = HashMap<Int, Any>()
        fun paint(w: IntRange) { val sp = android.text.style.BackgroundColorSpan(Color.parseColor("#FCD34D")); on[w.first] = sp; body.setSpan(sp, w.first, w.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        Regex("\\S+").findAll(body).forEach { if (prefs.getBoolean(key(it.range.first), false)) paint(it.range) }
        return { r ->
            val w = wordAround(body.toString(), r); val colored = prefs.getBoolean(key(w.first), false)
            (if (colored) "إزالة تلوين الكلمة" else "تلوين هذه الكلمة") to {
                prefs.edit().putBoolean(key(w.first), !colored).apply()
                on.remove(w.first)?.let { body.removeSpan(it) }; if (!colored) paint(w)
            }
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
        pauseReading()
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
        var turn = 0 // لا تُعاد الكلمة إذا بدأ الطالب محاولة جديدة والمايك مفتوح
        read = button("اقرأ") {
            if (passed) { dialog.dismiss(); return@button }
            player.stop(); cancelSound(); val mine = ++turn
            onSpoken = { heard ->
                wordSaid(word, heard, Words.pronounced(word, heard))
                if (Words.pronounced(word, heard)) {
                    passed = true
                    status.text = if (tries == 0) "ممتاز ✓ لفظتها صح من أول مرة" else "أحسنت ✓ لفظتها صح بعد ${tries + 1} محاولات"
                    status.setTextColor(Color.parseColor(GOOD)); read.text = "تم"; read.background = shape(GOOD, 16)
                } else {
                    tries++
                    status.text = (if (heard.isEmpty()) "ما سمعت شي" else "سمعت: ${heard.first()}") + " — استمع وحاول مرة ثانية"
                    status.setTextColor(Color.parseColor(BAD))
                    status.postDelayed({ if (dialog.isShowing && !passed && mine == turn) say(word, true) }, 600)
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

    // ---------- أزرار الصوت الموحدة ----------
    private var soundGen = 0
    private var soundUi: ((Boolean, Float) -> Unit)? = null
    /** ينتقل بالقراءة المتتابعة إلى جملة (زر السابقة). */
    private var seek: ((Int) -> Unit)? = null

    private fun cancelSound() { soundGen++; soundUi?.invoke(false, 0f); soundUi = null }

    /** يشغّل صوتًا واحدًا ويبلّغ زرّه بالتقدّم حتى ينتهي. */
    private fun playSound(ui: (Boolean, Float) -> Unit, start: () -> Unit) {
        pauseReading(); start()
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
    }, word, true, 22).also { wordMenu(it, word) }

    private fun say(s: String, slow: Boolean = false) {
        cancelSound()
        player.rate = (if (slow) 0.6f else 0.95f) * wordRate(); speak(s, 0, "w")
    }

    /** مدة كل تسجيل وبداية كل كلمة فيه (محسوبة من الصوت نفسه). */
    private val timings: Map<String, Karaoke.Clip> by lazy { Karaoke.parse(assets.open("timings.tsv").bufferedReader().readText()) }

    /** تسجيلات جمناي المتحقق منها: مفتاح الجملة ثم اسم ملفها. */
    private val voice: Map<String, String> by lazy {
        assets.open("voice.tsv").bufferedReader().readLines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
    }

    /** صوت جمناي وحده: ما لا تسجيل له يبقى صامتًا مع تنبيه، ولا يوقف التشغيل المتتابع. */
    private fun speak(s: String, queue: Int, id: String) {
        val parts = Library.geminiParts(s, voice)
        if (parts.isEmpty()) {
            player.stop()
            noVoice?.cancel()
            noVoice = Toast.makeText(this, "ما إلها صوت جمناي بعد", Toast.LENGTH_SHORT).also { it.show() }
            window.decorView.postDelayed({ onUtterance?.invoke(id) }, 700)
            return
        }
        player.play(parts, id)
    }
    private var noVoice: Toast? = null

    // ---------- التقدّم ----------
    private fun known() = prefs.getStringSet("known", emptySet())!!.toSet()
    private fun weak() = prefs.getStringSet("weak", emptySet())!!.toSet()

    private fun record(w: Word, right: Boolean) {
        val k = known().toMutableSet(); val x = weak().toMutableSet()
        if (right && w.en !in k) log("new" to 1)
        if (right) { k.add(w.en); x.remove(w.en) } else { x.add(w.en); k.remove(w.en) }
        prefs.edit().putStringSet("known", k).putStringSet("weak", x).apply()
        markStreak()
    }

    private fun streak() = if (prefs.getLong("day", 0) >= LocalDate.now().toEpochDay() - 1) prefs.getInt("streak", 0) else 0

    // ---------- الشاشات ----------
    private fun today() = LocalDate.now().toEpochDay()
    private fun done() = prefs.getInt("done", 0)
    private fun cards(): HashMap<String, Course.Card> = HashMap(prefs.getStringSet("cards", emptySet())!!.associate {
        val p = it.split('\t'); p[0] to Course.Card(p[1].toInt(), p[2].toLong())
    })
    private fun saveCards(m: Map<String, Course.Card>) = prefs.edit().putStringSet("cards", m.map { "${it.key}\t${it.value.box}\t${it.value.due}" }.toSet()).apply()
    private fun courseWords() = lessons.flatMap { it.words }.distinctBy { it.en }
    private fun due(): List<Word> { val c = cards(); val t = today(); return courseWords().filter { (c[it.en]?.due ?: Long.MAX_VALUE) <= t } }

    private fun stampToday(key: String) = prefs.edit().putLong(key, today()).apply()
    private fun did(key: String) = prefs.getLong(key, 0) >= today()
    private fun sound() = prefs.getInt("sound", 0)
    private fun read(key: String) = prefs.getStringSet(key, emptySet())!!.toSet()
    private fun finished(key: String, title: String) { if (key == "stories" || key == "talks") log("read" to 1); prefs.edit().putStringSet(key, read(key) + title).apply() }
    private fun storyDone() = read("stories").let { r -> stories.map { it.title in r } }
    private fun talkDone() = read("talks").let { r -> talks.map { it.title in r } }
    private fun nextStory() = stories[Library.next(stories.map { it.level }, storyDone())]
    private fun nextTalk() = talks[Library.next(talks.map { it.level }, talkDone())]
    private fun markStreak() {
        val last = prefs.getLong("day", 0); val t = today()
        val streak = if (last == t) prefs.getInt("streak", 1) else if (last == t - 1) prefs.getInt("streak", 0) + 1 else 1
        prefs.edit().putLong("day", t).putInt("streak", streak).apply()
        finished("days", t.toString())
    }

    private class Step(val title: String, val note: String, val done: Boolean, val go: () -> Unit)

    private val stepLook = listOf(
        Triple(R.drawable.ic_review, "#B45309", "#FEF3C7"), Triple(R.drawable.ic_school, "#0F766E", "#CCFBF1"), Triple(R.drawable.ic_review, "#7C2D92", "#FAE8FF"),
        Triple(R.drawable.ic_road, "#14305C", "#E4E9F2"), Triple(R.drawable.ic_story, "#BE185D", "#FCE7F3"), Triple(R.drawable.ic_talk, "#0369A1", "#E0F2FE"), Triple(R.drawable.ic_talk, "#15803D", "#DCFCE7"), Triple(R.drawable.ic_ear, "#B45309", "#FEF3C7"))

    /** كلمات أيام الطريق المنجزة، وإلا فكلمات اليوم القادم. */
    private fun practiceWords() = lessons.take(done()).ifEmpty { lessons.take(1) }.flatMap { it.words }.distinctBy { it.en }

    private fun daySteps(): List<Step> {
        val n = done(); val sd = sound()
        val st = nextStory(); val tk = nextTalk()
        val pathDone = did("lastDone") || (sd >= sounds.size && n >= lessons.size)
        val more = if (did("lastDone")) "أنجزت درس اليوم • للمزيد: " else ""
        val path = if (sd < sounds.size) Step("Path lesson|درس الطريق", "${more}صوت ${sd + 1} من ${sounds.size}: ${sounds[sd].ar}", pathDone) { soundLesson(sd) }
            else if (n < lessons.size) Step("Path lesson|درس الطريق", "${more}اليوم ${n + 1}: ${lessons[n].title}", pathDone) { startDay(n) }
            else Step("Path lesson|درس الطريق", "أكملت المستوى A1 ", true) {}
        val review = due()
        val steps = listOf(
            Step("Word review|مراجعة الكلمات", if (review.isEmpty()) "لا كلمات مستحقة • راجع كلمات للتقوية" else "${review.size} كلمة", review.isEmpty() || did("review")) { reviewDue(review.ifEmpty { practiceWords() }.shuffled().take(15), 0) { stampToday("review"); markStreak(); home() } },
            Step("Institute lesson|درس المعهد", todayUnit().let { "الدرس ${it.number}: ${it.ar}" }, did("inst")) { bookPage(todayUnit(), 0) },
            Step("Dictation|إملاء: اسمع واكتب", "8 كلمات من درس المعهد • 3 دقائق", did("dict")) { dictation(dictationWords(), 0, 0) },
            path,
            Step("Read a story aloud|اقرأ قصة بصوت عالٍ", "${Library.NAMES[st.level - 1]} • ${st.ar}", did("story")) { story(st) },
            Step("Join a conversation|خذ دورًا في محادثة", "${Library.NAMES[tk.level - 1]} • ${tk.ar}", did("talk")) { talk(tk) },
            Step("Talk about yourself|تحدّث عن نفسك", "${Plan.ofDay(prompts, today()).second} • دقيقتان", did("speak")) { speakDay(0, "") },
        )
        val hard = hardToday()
        return if (hard < 0) steps else steps + Step("Hard sound|صوتك الصعب", "${HardSounds.label(sounds[hard], hard)} • 8 أسئلة • 3 دقائق", did("hard")) { drill(hard, 0, 0) }
    }

    /** أول خطوة لم تُنجز من خطوات اليوم، إن بقيت. */
    private fun pendingStep() = daySteps().firstOrNull { !it.done }
    private fun nextStep() { pendingStep()?.go?.invoke() ?: home() }
    private fun addNext() { pendingStep()?.let { s -> col.addView(button("التالي في يومك: ${s.title.substringAfter('|')}") { s.go() }, lp(14)) } }

    private fun home() {
        screen("Today|اليوم", null, 0)
        col.removeAllViews()
        val n = done(); val sd = sound()
        val steps = daySteps()
        val state = steps.map { it.done }
        val current = Plan.current(state)
        val finishedSteps = state.count { it }
        val todayKey = today()
        if (finishedSteps > prefs.getInt("dc_$todayKey", 0) || !prefs.contains("dt_$todayKey")) prefs.edit().putInt("dc_$todayKey", maxOf(finishedSteps, prefs.getInt("dc_$todayKey", 0))).putInt("dt_$todayKey", steps.size).apply()
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = WaveDrawable(live = true); setPadding(dp(22), dp(22), dp(22), dp(46))
        }
        val top = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
        val words = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(titled(if (current >= steps.size) "Day complete |أكملت يومك" else "Next step|خطوتك التالية", 14f, "#C9D3E6"))
            addView(titled(if (current >= steps.size) "See you tomorrow|نراك غدًا" else steps[current].title, 23f, "#FFFFFF"))
            addView(text("${streak()} يوم متتالي", 14f, "#E4E9F2").apply { setPadding(0, dp(6), 0, 0) })
        }
        top.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(Ring(this, finishedSteps, steps.size), LinearLayout.LayoutParams(dp(84), dp(84)))
        hero.addView(top)
        val week = Plan.week(read("days").map { it.toLong() }.toSet(), today())
        val dow = LocalDate.now().dayOfWeek.value - 1   // الاثنين = 0
        // أسبوع التقويم من الاثنين إلى الأحد؛ الأيام القادمة بلا بيانات
        val pct = IntArray(7) { i ->
            val off = i - dow
            if (off > 0) -1 else {
                val day = today() + off; val fin = prefs.getInt("dc_$day", -1)
                if (fin >= 0) (fin * 100 / prefs.getInt("dt_$day", steps.size).coerceAtLeast(1)) else if (week[6 + off]) 100 else -1
            }
        }
        val rated = pct.filter { it >= 0 }
        hero.addView(LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL
            addView(text("تقييمك هذا الأسبوع", 13f, "#C9D3E6"), LinearLayout.LayoutParams(0, -2, 1f))
            addView(text(if (rated.isEmpty()) "—" else "${rated.average().toInt()}%", 20f, if (rated.isEmpty()) "#FFFFFF" else rateColor(rated.average().toInt()), true))
        }, lp(10))
        hero.addView(LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            for (i in 0..6) {
                val p = pct[i]; val isToday = i == dow; val future = i > dow
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; alpha = if (future) .45f else 1f
                    addView(text(if (p < 0) "—" else "$p%", 10f, if (p < 0) "#C9D3E6" else rateColor(p), true))
                    val track = android.widget.FrameLayout(this@MainActivity).apply { background = shape("#2C4A7C", 10) }
                    if (p > 0) track.addView(View(this@MainActivity).apply { background = shape(rateColor(p), 10) }, android.widget.FrameLayout.LayoutParams(-1, dp(36 * p / 100).coerceAtLeast(dp(7)), Gravity.BOTTOM))
                    addView(track, LinearLayout.LayoutParams(dp(18), dp(36)).apply { topMargin = dp(3); bottomMargin = dp(4) })
                    addView(text(names[i], 11f, if (isToday) PRIMARY else "#C9D3E6", isToday).apply {
                        gravity = Gravity.CENTER; if (isToday) { background = shape("#FFFFFF", 10); setPadding(dp(8), dp(2), dp(8), dp(2)) }
                    })
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
        }, lp(4))
        hero.addView(text("اليوم: $finishedSteps من ${steps.size} خطوات • أخضر جيد، أصفر متوسط، أحمر ضعيف", 11f, "#C9D3E6").apply { gravity = Gravity.CENTER }, lp(8))
        if (current < steps.size) hero.addView(button("ابدأ الآن", "#FFFFFF", PRIMARY) { steps[current].go() }, lp(18))
        col.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { setMargins(-dp(16), -dp(8), -dp(16), 0) })
        Updates.fresh(this)?.let { r -> col.addView(row("New version ${r.number}|نسخة جديدة ${r.number}", "أكو تحديث للتطبيق، اضغط حتى تحدّث", look = Triple(R.drawable.ic_update, "#FFFFFF", "#0F766E")) { updateApp(::home) }, lp(16)) }
        heading("Today's steps|خطوات اليوم")
        steps.forEachIndexed { i, step ->
            val open = Plan.open(i, state)
            val (res, color, back) = stepLook[i]
            val item = LinearLayout(this).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
                background = shape("#FFFFFF", 22).apply { if (i == current) setStroke(dp(2), Color.parseColor(PRIMARY)) }
                elevation = dp(1).toFloat(); alpha = if (open) 1f else 0.55f
            }
            item.addView(tile(res, color, back))
            val body = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(14), 0)
                addView(titled(step.title, 17f, TEXT))
                addView(text(step.note, 13f, DIM).apply { textDirection = View.TEXT_DIRECTION_RTL })
            }
            item.addView(body, LinearLayout.LayoutParams(0, -2, 1f))
            if (step.done) item.addView(icon(R.drawable.ic_check, GOOD, 24)) else if (!open) item.addView(icon(R.drawable.ic_lock, "#9CA3AF", 20))
            if (open) {
                item.foreground = RippleDrawable(ColorStateList.valueOf(0x22000000), null, shape("#FFFFFF", 22))
                item.setOnClickListener { step.go() }
            }
            item.translationY = dp(24).toFloat(); item.animate().translationY(0f).setStartDelay(i * 40L).setDuration(220).start()
            col.addView(item, lp(10))
        }
        col.addView(row("↩ My lessons|دروسي السابقة", "تنقّل بين ما أخذته وراجع كلماته") { pastLessons() }, lp(16))
        if (sd == 0) col.addView(button("أقرأ الإنكليزية أصلًا: اختبرني لأعبر مرحلة الصوت", "#E5E7EB", TEXT) { placement(0, 0) }, lp(16))
    }

    /** عشر كلمات من كل المراحل؛ ٨٠٪ تعبر مرحلة الصوت كلها. */
    private fun placement(i: Int, right: Int) {
        val total = 10
        if (i >= total) {
            val ok = Course.passed(right, total)
            if (ok) prefs.edit().putInt("sound", sounds.size).apply()
            screen("$right / $total", ::home)
            col.addView(card(text(if (ok) "ممتاز، انتقلت إلى دروس الطريق." else "الأفضل أن تبدأ من مرحلة الصوت، فهي أساس النطق.", 18f)), lp(16))
            col.addView(button("إلى اليوم") { home() }, lp(14))
            return
        }
        val row = sounds[i % sounds.size].rows.random()
        pick("اختبار ${i + 1} / $total", row, row.random(), ::home) { ok -> placement(i + 1, right + if (ok) 1 else 0) }
    }

    private fun dictationWords(): List<String> {
        val words = todayUnit().sections.flatMap { s -> s.items.filter { it.kind == 'W' }.flatMap { it.text.split('|') } }
            .map { it.trim() }.filter { w -> w.length > 1 && w.all { it.isLetter() } }.distinct()
        val all = words + sounds.flatMap { it.rows.flatten() }
        return all.filter { Library.voiceKey(it) in voice }.distinct().let { heard -> heard.filter { it in words }.shuffled() + heard.filter { it !in words }.shuffled() }.take(8)
    }

    private fun dictation(list: List<String>, i: Int, right: Int) {
        if (i >= list.size) {
            stampToday("dict"); markStreak()
            screen("$right / ${list.size}", ::home)
            col.addView(card(text(if (Course.passed(right, list.size)) "إملاء ممتاز " else "أعدها غدًا، ستتحسن.", 19f, TEXT, true)), lp(16))
            addNext()
            col.addView(button("إلى اليوم", "#E5E7EB", TEXT) { home() }, lp())
            return
        }
        val word = list[i]
        screen("Dictation ${i + 1} / ${list.size}|إملاء", ::home, focus = true)
        col.addView(listenRow(word, base = true, slowPill = false, auto = true), lp(20))
        val field = EditText(this).apply {
            textSize = 26f; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_LTR; hint = "اكتب ما سمعت"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            background = shape("#FFFFFF"); setPadding(dp(14), dp(16), dp(14), dp(16))
        }
        col.addView(field, lp(16))
        col.addView(button("تحقق") { check ->
            val ok = Words.written(word, field.text.toString())
            if (ok) HardSounds.inWord(word, sounds).forEach { soundResult(it, true) } else soundResult(HardSounds.lessonOf(word, field.text.toString(), sounds), false)
            check.visibility = View.GONE; field.isEnabled = false
            col.addView(english(word, 30f).apply { setTextColor(Color.parseColor(if (ok) GOOD else BAD)) }, lp(14))
            col.addView(text(Library.meaning(word, dict).orEmpty(), 18f, DIM).apply { gravity = Gravity.CENTER }, lp(4))
            col.addView(button("التالي") { dictation(list, i + 1, right + if (ok) 1 else 0) }, lp(14))
        }, lp(14))
    }

    /** تحدٍّ يومي: تكلّم حتى تبلغ ثلاثين كلمة. */
    private fun speakDay(count: Int, said: String) {
        val goal = 30
        val (en, ar) = Plan.ofDay(prompts, today())
        screen("Speak $count / $goal|تحدّث", ::home, focus = true)
        col.addView(card(tappable(en, 22f), text(ar, 16f, DIM)), lp(16))
        col.addView(text("ابدأ مثلًا: I think ... / I usually ... / Yesterday I ...", 14f, DIM).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG }, lp(10))
        val status = text("", 15f, DIM).apply { gravity = Gravity.CENTER }
        col.addView(button("تكلّم") {
            onSpoken = { heard -> val line = heard.firstOrNull().orEmpty(); speakDay(count + Plan.spoken(line), "$said\n$line".trim()) }
            if (!listenEnglish()) status.text = "لا توجد خدمة تعرّف؛ تكلّم دقيقتين بصوت عالٍ ثم اضغط «أنهيت»"
        }, lp(16))
        col.addView(status, lp(8))
        if (said.isNotEmpty()) col.addView(card(text("ما سمعه الهاتف:", 13f, DIM), english(said, 17f, false).apply { gravity = Gravity.LEFT }), lp(8))
        col.addView(button(if (count >= goal) "✓ أحسنت، أنهيت" else "أنهيت", if (count >= goal) PRIMARY else "#E4E9F2", if (count >= goal) "#FFFFFF" else TEXT) { val daily = !did("speak"); stampToday("speak"); markStreak(); if (daily) nextStep() else home() }, lp(16))
    }

    private fun soundLesson(i: Int) = classLesson(sounds[i])

    private fun library() {
        screen("Vocabulary|مكتبة المفردات", ::more)
        val all = topics.flatMap { it.words }
        val wrong = all.filter { it.en in weak() }
        if (wrong.isNotEmpty()) col.addView(button("راجع أخطاءك (${wrong.size})") { quiz(wrong.shuffled().take(10), all, false, ::library) }, lp(12))
        topics.forEach { t ->
            val n = t.words.count { it.en in known() }
            col.addView(row("${topicEn(t.title)}|${t.title}", "تعرف $n من ${t.words.size}") { topic(t) }, lp(8))
        }
    }

    // ---------- درس اليوم: خطوات إلزامية بالترتيب ----------
    private fun step(n: Int, title: String) { screen(title, ::home, focus = true); col.addView(text("اليوم ${day + 1} • الخطوة $n من 6", 14f, DIM), lp(2)) }
    private var day = 0

    private fun startDay(i: Int) {
        day = i
        val d = due()
        if (d.isEmpty()) words(0) else reviewDue(d.shuffled().take(12), 0) { words(0) }
    }

    private fun reviewDue(list: List<Word>, i: Int, then: () -> Unit) {
        if (i >= list.size) return then()
        val w = list[i]
        screen("Review ${i + 1} / ${list.size}|مراجعة", ::home, focus = true)
        col.addView(card(text(w.ar, 30f, TEXT, true).apply { gravity = Gravity.CENTER }, text("قل الكلمة بالإنكليزية بصوت عالٍ ثم اكشفها", 15f, DIM).apply { gravity = Gravity.CENTER }), lp(20))
        col.addView(button("اكشف") { b ->
            b.visibility = View.GONE
            col.addView(english(w.en, 34f), lp(12)); col.addView(listenRow(w.en, auto = true), lp(8))
            fun mark(right: Boolean) { val c = cards(); c[w.en] = Course.review(c[w.en], right, today()); saveCards(c); reviewDue(list, i + 1, then) }
            col.addView(button("عرفتها ✓", GOOD) { mark(true) }, lp(16))
            col.addView(button("لم أعرفها", BAD) { mark(false) }, lp())
        }, lp(16))
    }

    private fun words(i: Int) {
        val l = lessons[day]
        if (i >= l.words.size) return grammar()
        val w = l.words[i]
        step(1, "Word ${i + 1} / ${l.words.size}|كلمة")
        col.addView(card(english(w.en, 36f), text(w.ar, 26f, TEXT, true).apply { gravity = Gravity.CENTER }).also { wordMenu(it, w.en) }, lp(16))
        col.addView(listenRow(w.en, auto = true), lp(14))
        col.addView(text("كررها ثلاث مرات بصوت عالٍ", 15f, DIM).apply { gravity = Gravity.CENTER }, lp(12))
        col.addView(button("التالي") { words(i + 1) }, lp(14))
    }

    private fun grammar() {
        val l = lessons[day]
        step(2, "Grammar|القاعدة")
        col.addView(card(english(l.grammar, 20f), text(l.explain, 18f)), lp(14))
        l.sentences.forEach { (en, ar) -> col.addView(sounding(card(english(en, 19f), text(ar, 16f, DIM).apply { gravity = Gravity.CENTER }), en), lp(8)) }
        col.addView(text("اضغط أي جملة لتسمعها", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(6))
        col.addView(button("التالي: الاستماع") { listen(0) }, lp(16))
    }

    /** يسمع جملة ويرتّب كلماتها. */
    private fun listen(i: Int) {
        val list = lessons[day].sentences.take(4)
        if (i >= list.size) return speaking(0, 0)
        val (en, ar) = list[i]
        step(3, "Listen and order ${i + 1} / ${list.size}|اسمع ثم رتّب")
        col.addView(listenRow(en, auto = true), lp(14))
        val target = en.split(' ')
        val picked = ArrayList<String>()
        val line = english("…", 22f)
        col.addView(line, lp(16))
        val tiles = ArrayList<TextView>()
        fun reset() { picked.clear(); line.text = "…"; tiles.forEach { it.visibility = View.VISIBLE } }
        target.shuffled().forEach { word ->
            val t = button(word, "#FFFFFF", TEXT) { b ->
                b.visibility = View.GONE; picked.add(word); line.text = picked.joinToString(" ")
                if (picked.size == target.size) {
                    if (picked == target) {
                        col.addView(text("صحيح  $ar", 18f, GOOD, true).apply { gravity = Gravity.CENTER }, lp(12))
                        col.addView(button("التالي") { listen(i + 1) }, lp(10))
                    } else { Toast.makeText(this, "ليس صحيحًا، استمع وحاول ثانية", Toast.LENGTH_SHORT).show(); reset() }
                }
            }
            t.textDirection = View.TEXT_DIRECTION_LTR; tiles.add(t); col.addView(t, lp(8))
        }
    }

    /** المحاكاة: يسمع الجملة ويقولها حتى يتعرّف عليها الهاتف. */
    private fun speaking(i: Int, tries: Int) {
        val list = lessons[day].sentences
        if (i >= list.size) return reading()
        val (en, ar) = list[i]
        step(4, "Speak ${i + 1} / ${list.size}|تكلّم")
        col.addView(card(english(en, 26f), text(ar, 17f, DIM).apply { gravity = Gravity.CENTER }), lp(16))
        col.addView(listenRow(en), lp(12))
        val status = text("", 18f, DIM, true).apply { gravity = Gravity.CENTER }
        var count = tries
        val next = button("التالي") { speaking(i + 1, 0) }.apply { visibility = View.GONE }
        col.addView(button("اضغط وقل الجملة") { if (!listenEnglish()) { status.text = "لا توجد خدمة تعرّف على الصوت؛ قلها بصوت عالٍ ثلاث مرات ثم تابع"; next.visibility = View.VISIBLE } }, lp(10))
        col.addView(status, lp(12))
        onSpoken = { heard ->
            val score = heard.maxOfOrNull { Course.match(en, it) } ?: 0
            count++
            val ok = score >= 70
            if (heard.isNotEmpty()) log((if (ok) "sr" else "sw") to 1)
            status.text = if (ok) "ممتاز $score%" else "سمعت: ${heard.firstOrNull().orEmpty()} ($score%) — أعد المحاولة"
            status.setTextColor(Color.parseColor(if (ok) GOOD else BAD))
            if (ok || count >= 3) next.visibility = View.VISIBLE
        }
        col.addView(next, lp(16))
    }

    private fun reading() {
        val l = lessons[day]
        step(5, "Reading|القراءة")
        col.addView(text("اقرأ بصوت عالٍ مرتين: مرة وحدك، ثم مع الصوت.", 15f, DIM), lp(8))
        col.addView(card(english(l.reading, 20f, false).apply { gravity = Gravity.START; setLineSpacing(0f, 1.35f) }), lp(10))
        col.addView(listenRow(l.reading, "استمع للنص"), lp(12))
        col.addView(button("إلى الاختبار") { exam() }, lp())
    }

    /** اختبار اليوم: أسئلة القراءة وكلمات الدرس. النجاح ٨٠٪ يفتح اليوم التالي. */
    private fun exam() {
        val l = lessons[day]
        val items = l.questions.map { Triple(it.q, it.answer, (it.wrong + it.answer).shuffled()) } +
            l.words.shuffled().take(7).map { w -> Triple(w.ar, w.en, Words.choices(w, l.words).map { it.en }) }
        ask(items, 0, 0)
    }

    private fun ask(items: List<Triple<String, String, List<String>>>, i: Int, right: Int) {
        if (i >= items.size) return finishDay(right, items.size)
        val (q, answer, options) = items[i]
        step(6, "Test ${i + 1} / ${items.size}|الاختبار")
        col.addView(card(text(q, 22f, TEXT, true).apply { gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_FIRST_STRONG }), lp(14))
        var answered = false
        val buttons = ArrayList<TextView>()
        options.forEach { o ->
            val b = button(o, "#FFFFFF", TEXT) { tapped ->
                if (!answered) {
                    answered = true
                    val ok = o == answer
                    tapped.background = shape(if (ok) GOOD else BAD, 16); tapped.setTextColor(Color.WHITE)
                    if (!ok) buttons[options.indexOf(answer)].apply { background = shape(GOOD, 16); setTextColor(Color.WHITE) }
                    col.addView(button("التالي") { ask(items, i + 1, right + if (ok) 1 else 0) }, lp(16))
                }
            }
            buttons.add(b); col.addView(b, lp(10))
        }
    }

    private fun finishDay(right: Int, total: Int) {
        val ok = Course.passed(right, total)
        val l = lessons[day]
        if (ok) {
            val c = cards(); val fresh = l.words.filter { c[it.en] == null }; fresh.forEach { c[it.en] = Course.review(null, true, today()) }; saveCards(c); if (fresh.isNotEmpty()) log("new" to fresh.size)
            if (day == done()) prefs.edit().putInt("done", day + 1).putLong("lastDone", today()).apply()
            markStreak()
        }
        screen(if (ok) "Day ${day + 1} done |أنجزت اليوم" else "Not passed yet|لم تنجح بعد", ::home)
        col.addView(card(text("$right / $total", 44f, if (ok) GOOD else BAD, true).apply { gravity = Gravity.CENTER },
            text(if (ok) "مهمتك خارج التطبيق:\n${l.task}" else "تحتاج ${Course.PASS}% لفتح اليوم التالي.", 17f, DIM).apply { gravity = Gravity.CENTER }), lp(20))
        if (!ok) { col.addView(button("راجع الدرس") { words(0) }, lp(14)); col.addView(button("أعد الاختبار") { exam() }, lp()) }
        else {
            addNext()
            if (section != 0 && done() < lessons.size) col.addView(button("المرحلة التالية: اليوم ${done() + 1}") { startDay(done()) }, lp(14))
            col.addView(button("إلى اليوم", "#E5E7EB", TEXT) { home() }, lp())
        }
    }

    // ---------- كلمات تُنطق بالضغط ----------
    private fun tappable(t: String, size: Float) = TextView(this).apply {
        textSize = size; setTextColor(Color.parseColor(TEXT)); textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.LEFT
        setLineSpacing(0f, 1.4f); highlightColor = Color.parseColor("#FDE68A"); movementMethod = LinkMovementMethod.getInstance()
        setTextIsSelectable(false)
        setText(SpannableString(t).also { sp ->
            val symbols = Library.soundRanges(t)
            (symbols + Library.wordRanges(t).filter { w -> symbols.none { w.first in it } }).forEach { r ->
                sp.setSpan(object : ClickableSpan() {
                    override fun onClick(v: View) {
                        if (held) { held = false; return }
                        if (playingSeq) pauseReading() // نقر كلمة أثناء القراءة يوقفها عند موضعها
                        val word = t.substring(r); say(word, true)
                        // تلوين الكلمة المختارة وإظهار معناها بلون مميز
                        unmark?.invoke()
                        val body = (v as TextView).text as android.text.Spannable
                        val fg = android.text.style.ForegroundColorSpan(Color.parseColor("#C2410C"))
                        val bg = android.text.style.BackgroundColorSpan(Color.parseColor("#FFEDD5"))
                        body.setSpan(fg, r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        body.setSpan(bg, r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        unmark = { body.removeSpan(fg); body.removeSpan(bg) }
                        meaningBar?.apply { text = if (word.startsWith("/")) "✕   $word  :  صوت" else "✕   $word  :  ${Library.meaning(word, dict) ?: "اسم أو كلمة غير مترجمة"}"; visibility = View.VISIBLE }
                    }
                    override fun updateDrawState(ds: TextPaint) {}
                }, r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }, TextView.BufferType.SPANNABLE)
        onWordLongPress(this)
    }

    /** شريط القراءة: بطاقة عائمة فيها زر مساعد، وزر استماع/إيقاف؛ والدائرة المتحركة تظهر بينهما أثناء الصوت فقط. */
    private fun dock(playLabel: () -> String, arabics: List<View>, onPlay: () -> Unit, onStop: () -> Unit, compact: Boolean = false): LinearLayout {
        val bs = if (compact) 40 else 46; val ps = if (compact) 46 else 54; val os = if (compact) 52 else 66
        val bar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(Color.parseColor("#F4F5F8")); setPadding(dp(14), dp(6), dp(14), dp(8)) }
        fun circle(res: Int, fill: String, tint: String, size: Int) = android.widget.FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(fill)) }
            val icon = ImageView(this@MainActivity).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(Color.parseColor(tint)) }
            addView(icon, android.widget.FrameLayout.LayoutParams(dp(size / 2), dp(size / 2), Gravity.CENTER)); tag = icon
        }
        val left = circle(R.drawable.ic_text, "#FFFFFF", "#3D5AF1", bs).apply { elevation = dp(3).toFloat() }
        fun paintTr() {
            val on = trOn()
            left.background = oval(if (on) "#3D5AF1" else "#FFFFFF")
            (left.tag as ImageView).imageTintList = ColorStateList.valueOf(Color.parseColor(if (on) "#FFFFFF" else "#3D5AF1"))
        }
        paintTr(); dockTrPaint = { paintTr() }
        left.setOnClickListener {
            val on = !trOn(); prefs.edit().putBoolean("autoar", on).apply()
            arabics.forEach { it.visibility = if (on) View.VISIBLE else View.GONE }; paintTr()
        }
        val right = circle(R.drawable.ic_play, "#3D5AF1", "#FFFFFF", ps).apply { elevation = dp(8).toFloat(); if (android.os.Build.VERSION.SDK_INT >= 28) { outlineSpotShadowColor = Color.parseColor("#3D5AF1"); outlineAmbientShadowColor = Color.parseColor("#3D5AF1") } }
        val orb = SpeakOrb(this).apply { elevation = dp(6).toFloat() }
        dockOrb = orb
        fun speedLabel() = "${voiceRate()}×"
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
        val leftCap = text("الترجمة", if (compact) 10f else 11f, DIM).apply { gravity = Gravity.CENTER }
        val rightCap = text(playLabel(), if (compact) 10f else 11f, "#3D5AF1", true).apply { gravity = Gravity.CENTER }
        fun cell(v: View, cap: View, w: Int, h: Int) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(v, LinearLayout.LayoutParams(dp(w), dp(h))); addView(cap, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) })
        }
        val card = LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL
            background = GlowBarDrawable(); elevation = dp(4).toFloat(); clipToOutline = true; setPadding(dp(8), dp(if (compact) 6 else 12), dp(8), dp(if (compact) 4 else 8))
            addView(cell(left, leftCap, bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(cell(speed, text("السرعة", if (compact) 10f else 11f, DIM), bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(orb, LinearLayout.LayoutParams(dp(os), dp(os)))
            addView(cell(prev, text("السابقة", if (compact) 10f else 11f, DIM), bs, bs), LinearLayout.LayoutParams(0, -2, 1f))
            addView(cell(right, rightCap, ps, ps), LinearLayout.LayoutParams(0, -2, 1f))
        }
        bar.addView(card, LinearLayout.LayoutParams(-1, -2))
        fun refresh(on: Boolean) {
            (right.tag as ImageView).setImageResource(if (on) R.drawable.ic_stop else R.drawable.ic_play)
            rightCap.text = if (on) "الإيقاف" else playLabel()
        }
        right.setOnClickListener { if (playingSeq) pauseReading() else onPlay() }
        dockToggle = { on -> refresh(on) }; dockStop = onStop; dockPlay = onPlay
        orb.setActive(player.isSpeaking)
        refresh(playingSeq)
        return bar
    }

    /** يقرأ القائمة بالترتيب ويميّز الجملة الحالية؛ صوتان مختلفان للمتحدثين. */
    private fun playAll(texts: List<String>, views: List<View>, pitch: (Int) -> Float = { 1f }, from: Int = 0, fromFrac: Float = 0f) {
        fun mark(i: Int) = views.forEachIndexed { k, v -> v.alpha = if (i < 0 || k == i) 1f else 0.55f; v.foreground = null }
        var gen = 0
        var wordSpan: Any? = null; var wordView: TextView? = null
        fun clearWord() { wordSpan?.let { sp -> (wordView?.text as? android.text.Spannable)?.removeSpan(sp) }; wordSpan = null }
        fun go(i: Int) {
            clearWord()
            if (i >= texts.size) { mark(-1); onUtterance = null; playPos = 0; playFrac = 0f; dockStop?.invoke(); setSeq(false); if (inBack && android.os.SystemClock.elapsedRealtime() - backSince < 60 * 60_000L) autoNext?.invoke(); return } // انتهت: المرة القادمة من البداية
            playPos = i; playFrac = if (i == from) fromFrac else 0f
            mark(i); if (inBack) ListenService.update()
            // موضع السطر داخل الصفحة كلها، لا داخل بطاقته
            scroll?.let { sc -> runCatching {
                val at = android.graphics.Rect(0, 0, 1, 1)
                (sc.getChildAt(0) as android.view.ViewGroup).offsetDescendantRectToMyCoords(views[i], at)
                sc.smoothScrollTo(0, (at.top - dp(90)).coerceAtLeast(0))
            } }
            val token = ++gen
            fun next() { if (token == gen) { gen++; go(i + 1) } }
            player.pitch = pitch(i); player.rate = 0.9f * voiceRate(); if (i == from && fromFrac > .02f) player.startAt = fromFrac; speak(texts[i], 0, "p$i")
            fun findText(v: View, want: String): TextView? {
                if (v is TextView && v.text.isNotEmpty() && (v.text.toString().trim() == want.trim() || v.text.toString().trim().replace(Regex("\\s+"), " ") == want.trim().replace(Regex("\\s+"), " "))) return v
                if (v is android.view.ViewGroup) for (k in 0 until v.childCount) findText(v.getChildAt(k), want)?.let { return it }
                return null
            }
            val found = findText(views[i], texts[i]) ?: (views[i] as? TextView)
            if (found == null) views[i].foreground = shape("#559ED8FF", 10)
            found?.let { tv ->
                wordView = tv
                val tick = object : Runnable { override fun run() {
                    if (token != gen || onUtterance == null) { clearWord(); return }
                    val body = tv.text as? android.text.Spannable
                    if (body != null && body.isNotEmpty() && player.isSpeaking) {
                        playFrac = player.fraction()
                        player.position()?.let { (parts, index, ms) ->
                            val spoken = Karaoke.spoken(parts, index, ms, voice, timings)
                            val range = Karaoke.wordAt(body.toString(), spoken)
                            clearWord()
                            if (range != null) {
                                val sp = android.text.style.BackgroundColorSpan(Color.parseColor(prefs.getString("hl", "#9ED8FF") ?: "#9ED8FF"))
                                body.setSpan(sp, range.first, range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); wordSpan = sp
                            }
                        }
                    }
                    tv.postDelayed(this, 30)
                } }
                tv.post(tick)
            }
            onUtterance = { id -> if (id == "p$i") next() }
            // احتياط: إن لم يصل إشعار الانتهاء، نتابع حين يسكت المشغّل
            val poll = object : Runnable { override fun run() {
                if (token != gen || onUtterance == null) return
                if (player.isSpeaking) window.decorView.postDelayed(this, 300) else next()
            } }
            window.decorView.postDelayed(poll, 1500)
        }
        leave = { onUtterance = null; player.stop(); player.pitch = 1f; mark(-1); clearWord(); playingSeq = false }
        cancelSound(); readTexts = texts
        seek = { i -> gen++; player.stop(); setSeq(true); go(i.coerceIn(0, texts.lastIndex)) }
        setSeq(true)
        go(from)
    }

    private fun stopPlaying() { cancelSound(); onUtterance = null; player.stop(); player.pitch = 1f; setSeq(false) }

    /** سلّم الدرجات ثم عناصر الدرجة المختارة. */
    private fun ladder(title: String, levels: List<Int>, done: List<Boolean>, shown: Int, pickLevel: (Int) -> Unit) {
        screen(title, ::more, sub = "أنجزت ${done.count { it }} من ${done.size} • كل درجة تفتح بعد ${Library.TO_PASS} من التي قبلها")
        val open = Library.unlocked(levels, done)
        val pills = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val tones = listOf("#15803D" to "#DCFCE7", "#0369A1" to "#E0F2FE", "#B45309" to "#FEF3C7", "#BE185D" to "#FCE7F3", "#6D28D9" to "#EDE9FE")
        (1..Library.LEVELS).forEach { l ->
            val mine = levels.indices.filter { levels[it] == l }
            val n = mine.count { done[it] }; val sel = l == shown; val ok = l <= open
            val (fg, bg) = tones[l - 1]
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(2), dp(6), dp(2), dp(6))
                background = shape(if (!ok) "#E9ECF2" else if (sel) fg else bg, 14); alpha = if (ok) 1f else .65f
                val ink = if (!ok) DIM else if (sel) "#FFFFFF" else fg
                addView(text("$l", 15f, ink, true).apply { gravity = Gravity.CENTER })
                addView(text(Library.NAMES[l - 1], 10f, if (sel) "#FFFFFF" else if (ok) fg else DIM).apply { gravity = Gravity.CENTER })
                addView(text("$n/${mine.size}", 10f, ink, true).apply { gravity = Gravity.CENTER })
                setOnClickListener { if (ok) pickLevel(l) else Toast.makeText(this@MainActivity, "أنجز ${Library.TO_PASS} من الدرجة السابقة أولًا", Toast.LENGTH_SHORT).show() }
            }
            pills.addView(pill, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        col.addView(pills, lp(8))
    }

    /** بطاقة عنصر مع حالته: المقروء بارز بلون وعلامة، وغير المقروء رمادي وبعنوان «غير مقروء». */
    private fun statusCard(title: String, sub: String, done: Boolean, onTap: () -> Unit) = LinearLayout(this).apply {
        layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
        background = shape(if (done) "#E1EAF8" else "#FFFFFF", 22); elevation = dp(if (done) 0 else 1).toFloat()
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(10), 0)
            addView(titled(title, 17f, TEXT))
            if (sub.isNotEmpty()) addView(text(sub, 12f, DIM).apply { textDirection = View.TEXT_DIRECTION_RTL })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(text(if (done) "مقروء" else "غير مقروء", 12f, if (done) "#FFFFFF" else DIM, true).apply { gravity = Gravity.CENTER; setPadding(dp(12), dp(5), dp(12), dp(5)); background = shape(if (done) "#15803D" else "#EEF0F5", 12) })
        foreground = RippleDrawable(ColorStateList.valueOf(0x22000000), null, shape("#FFFFFF", 22)); setOnClickListener { onTap() }
    }

    private fun storyList(level: Int = nextStory().level) {
        ladder("سلّم القصص", stories.map { it.level }, storyDone(), level) { storyList(it) }
        val done = read("stories")
        stories.filter { it.level == level }.forEach { st ->
            col.addView(statusCard("${stories.indexOf(st) + 1}. ${st.title}|${st.ar}", "", st.title in done) { story(st) }, lp(8))
        }
    }

    /** صفحة القصة: ورقة نظيفة، رقم السطر يفتح خياراته، وشريط تشغيل واحد في الأسفل. */
    private fun story(st: Story) {
        screen("${stories.indexOf(st) + 1}. ${st.title}|${st.ar}", if (section == 0) ({ home() }) else ({ storyList(st.level) }))
        var size = prefs.getFloat("size", 21f)
        var speed = prefs.getInt("speed", 3)
        var running = false
        var carry = 0f
        val lines = st.parts.flatMap { Library.lines(it.first, it.second) }
        var from = 0
        var to = lines.lastIndex
        var open = -1
        val views = ArrayList<View>()
        val english = ArrayList<TextView>()
        val arabics = ArrayList<TextView>()
        val tools = ArrayList<View>()
        val badges = ArrayList<TextView>()

        fun chip(label: String, color: String = "#E4E9F2", textColor: String = TEXT, onTap: (TextView) -> Unit) =
            button(label, color, textColor, onTap).apply { textSize = 14f; setPadding(dp(6), dp(9), dp(6), dp(9)) }
        fun row(vararg items: Pair<View, Float>) = LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL
            items.forEach { (v, weight) -> addView(v, LinearLayout.LayoutParams(0, -2, weight).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }) }
        }

        var startHere: (Int, Float) -> Unit = { _, _ -> }
        lateinit var listen: TextView
        lateinit var whole: TextView
        fun showRange() {
            val part = from > 0 || to < lines.lastIndex
            listen.text = if (part) "استماع: ${from + 1} ← ${to + 1}" else "استماع القصة"
            whole.visibility = if (part) View.VISIBLE else View.GONE
            dockToggle?.invoke(playingSeq)
            badges.forEachIndexed { i, badge ->
                val inside = part && i in from..to
                badge.background = shape(if (i == open) PRIMARY else if (inside) "#BBF7D0" else "#E4E9F2", 16)
                badge.setTextColor(Color.parseColor(if (i == open) "#FFFFFF" else PRIMARY))
            }
        }
        fun select(i: Int) {
            open = if (open == i) -1 else i
            tools.forEachIndexed { k, v -> v.visibility = if (k == open) View.VISIBLE else View.GONE }
            showRange()
        }

        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; background = shape("#FFFFFF", 20); setPadding(dp(14), dp(10), dp(14), dp(12)) }
        col.addView(row(chip("القواعد", "#E4E9F2") { storyRules(st) } to 1f, chip("⚙ إعدادات القراءة", "#C9D8F5") { panel.visibility = if (panel.visibility == View.GONE) View.VISIBLE else View.GONE } to 1f), lp(6))
        col.addView(panel, lp(6))
        col.addView(text("اضغط الكلمة لتسمعها • اضغط رقم السطر لخياراته", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(6))
        val autoAr = prefs.getBoolean("autoar", false)
        val textColor = Color.parseColor(prefs.getString("tcol", TEXT) ?: TEXT)

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = shape("#FFFFFF", 22); elevation = dp(1).toFloat(); setPadding(dp(10), dp(6), dp(10), dp(10))
        }
        lines.forEachIndexed { i, (en, ar) ->
            val e = tappable(en, size).apply { setTextColor(textColor) }
            // تلوين كلمات حفظها المستخدم، ثم ضغط مطوّل على كلمة: تلوينها أو القراءة من عندها
            run {
                val color = wordColor(e) { from -> "wc:${st.title}:$i:$from" }
                onWordLongPress(e) { range ->
                    if (range == null) return@onWordLongPress emptyList()
                    val at = wordAround(en, range).first
                    listOf(color(range), "ابدأ القراءة من هنا" to { startHere(i, Karaoke.fractionAt(en, at, Library.geminiParts(en, voice), voice, timings)) })
                }
            }; val a = text(ar, 16f, DIM).apply { visibility = if (autoAr) View.VISIBLE else View.GONE; textDirection = View.TEXT_DIRECTION_RTL; setPadding(0, dp(4), 0, 0) }
            english.add(e); arabics.add(a)
            val badge = text("${i + 1}", 12f, PRIMARY, true).apply { gravity = Gravity.CENTER; setOnClickListener { select(i) } }
            badges.add(badge)
            val options = row(
                chip("السطر") { pauseReading(); views.forEach { it.alpha = 1f }; say(en) } to 1f,
                chip("ترجمة") { a.visibility = if (a.visibility == View.GONE) View.VISIBLE else View.GONE } to 1f,
                chip("من هنا") { from = i; if (to < i) to = lines.lastIndex; showRange() } to 1f,
                chip("إلى هنا") { to = i; if (from > i) from = 0; showRange() } to 1f).apply { visibility = View.GONE }
            tools.add(options)
            val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(e); addView(a) }
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(8))
                addView(LinearLayout(this@MainActivity).apply {
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    addView(badge, LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(10) })
                    addView(body, LinearLayout.LayoutParams(0, -2, 1f))
                })
                addView(options, LinearLayout.LayoutParams(-1, -2))
            }
            views.add(line); sheet.addView(line, LinearLayout.LayoutParams(-1, -2))
        }
        col.addView(sheet, lp(8))
        run {
            val sizeNow = text("${prefs.getFloat("size", 21f).toInt()}", 18f, PRIMARY, true).apply { gravity = Gravity.CENTER }
            fun bump(d: Float) { size = (prefs.getFloat("size", 21f) + d).coerceIn(15f, 33f); prefs.edit().putFloat("size", size).apply(); sizeNow.text = "${size.toInt()}"; english.forEach { it.textSize = size } }
            panel.addView(text("حجم الخط", 14f, TEXT, true))
            panel.addView(columns(listOf(chip("−") { bump(-2f) }, sizeNow, chip("+") { bump(2f) })), lp(2))
            panel.addView(text("لون الخط", 14f, TEXT, true), lp(8))
            val swatches = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER }
            val palette = listOf(TEXT, "#14305C", "#0F5132", "#7A2E0E", "#4B2AAD")
            fun paint() {
                swatches.removeAllViews()
                palette.forEach { c ->
                    val on = (prefs.getString("tcol", TEXT) ?: TEXT) == c
                    swatches.addView(View(this).apply {
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(c)); if (on) setStroke(dp(4), Color.parseColor("#8FB0E8")) }
                        setOnClickListener { prefs.edit().putString("tcol", c).apply(); english.forEach { it.setTextColor(Color.parseColor(c)) }; paint() }
                    }, LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(dp(7), dp(4), dp(7), dp(4)) })
                }
            }
            paint(); panel.addView(swatches, lp(2))
            lateinit var autoBtn: TextView
            fun autoText() = if (prefs.getBoolean("autoar", false)) "الترجمة التلقائية: مفعّلة" else "الترجمة التلقائية: متوقفة"
            autoBtn = chip(autoText(), "#E4E9F2") {
                val on = !prefs.getBoolean("autoar", false); prefs.edit().putBoolean("autoar", on).apply(); autoBtn.text = autoText()
                arabics.forEach { it.visibility = if (on) View.VISIBLE else View.GONE }; dockTrPaint?.invoke()
            }
            panel.addView(autoBtn, lp(10))
        }
        col.addView(button(if (did("story")) "✓ قرأتها، القصة التالية" else "✓ قرأتها، إلى الخطوة التالية") {
            val daily = !did("story"); finished("stories", st.title); stampToday("story"); markStreak()
            if (daily || section == 0) nextStep() else story(nextStory())
        }, lp(16))
        // مساحة ليصل آخر سطر إلى وسط الشاشة أثناء التمرير
        col.addView(View(this), LinearLayout.LayoutParams(-1, resources.displayMetrics.heightPixels / 2))

        val root = scroll!!.parent as LinearLayout
        val bar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#F4F5F8")); setPadding(dp(8), dp(0), dp(8), dp(4)) }
        val speedLabel = text("التمرير $speed", 13f, DIM).apply { gravity = Gravity.CENTER }
        lateinit var play: TextView
        var resumeAt = -1; var resumeFrac = 0f
        val tick = object : Runnable {
            override fun run() {
                if (!running) return
                val sc = scroll ?: return
                carry += speed * 5f * resources.displayMetrics.density / 30f
                val px = carry.toInt(); carry -= px
                sc.scrollBy(0, px)
                if (!sc.canScrollVertically(1)) { running = false; play.text = "▶ تمرير"; keepAwake(false); return }
                sc.postDelayed(this, 33)
            }
        }
        fun setRunning(on: Boolean) {
            running = on; play.text = if (on) "⏸ إيقاف" else "▶ تمرير"
            scroll?.removeCallbacks(tick); if (on) scroll?.post(tick)
            keepAwake(on)
        }
        fun changeSpeed(d: Int) { speed = (speed + d).coerceIn(1, 10); speedLabel.text = "التمرير $speed"; prefs.edit().putInt("speed", speed).apply() }
        startHere = { idx, frac -> setRunning(false); stopPlaying(); views.forEach { it.alpha = 1f }; resumeAt = idx; resumeFrac = 0f; playAll(lines.take(to + 1).map { it.first }, views.take(to + 1), from = idx.coerceIn(0, to), fromFrac = frac) }
        listen = chip("", PRIMARY, "#FFFFFF") {
            setRunning(false)
            val resume = resumeAt in from..to && (resumeAt > from || resumeFrac > .02f)
            val start = if (resume) resumeAt else from
            playAll(lines.take(to + 1).map { it.first }, views.take(to + 1), from = start, fromFrac = if (resume) resumeFrac else 0f)
            leave = { setRunning(false); stopPlaying() }
        }
        whole = chip("كل القصة") { from = 0; to = lines.lastIndex; resumeAt = -1; resumeFrac = 0f; showRange() }
        play = chip("▶ تمرير") { pauseReading(); views.forEach { it.alpha = 1f }; setRunning(!running) }
        bar.addView(dock({ if (resumeAt in from..to && (resumeAt > from || resumeFrac > .02f)) "متابعة القصة" else listen.text.toString() }, arabics,
            { listen.performClick() }, { views.forEach { it.alpha = 1f }; resumeAt = playPos; resumeFrac = playFrac; setRunning(false) }, compact = true))
        bar.addView(row(whole to 1f))
        bar.addView(row(play to 2f, chip("−") { changeSpeed(-1) } to 1f, speedLabel to 1.4f, chip("+") { changeSpeed(1) } to 1f))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        showRange()
        leave = { setRunning(false); stopPlaying() }
        autoNext = { if (to == lines.lastIndex) { story(following(stories, st, "stories", { it.level }) { it.title }); dockPlay?.invoke() } }
    }

    private val storyNotes by lazy { Library.rules(assets.open("story_rules.txt").bufferedReader().readText()) }

    /** لماذا قيلت الجمل بهذه الصيغة. */
    private fun storyRules(st: Story) {
        screen("Grammar|قواعد القصة", { story(st) }, sub = "${stories.indexOf(st) + 1}. ${st.title}")
        val notes = storyNotes[st.title].orEmpty()
        if (notes.isEmpty()) col.addView(text("لا يوجد شرح لهذه القصة بعد.", 16f, DIM), lp(14))
        notes.forEach { (sentence, why) ->
            col.addView(card(tappable(sentence, 18f), text(why, 16f, TEXT).apply { textDirection = View.TEXT_DIRECTION_RTL; setPadding(0, dp(8), 0, 0) },
                listenRow(sentence)), lp(10))
        }
    }

    private fun talkList(level: Int = nextTalk().level) {
        ladder("سلّم المحادثات", talks.map { it.level }, talkDone(), level) { talkList(it) }
        val done = read("talks")
        talks.filter { it.level == level }.forEach { t ->
            col.addView(statusCard("${t.title}|${t.ar}", t.kind, t.title in done) { talk(t) }, lp(8))
        }
    }

    private fun talk(t: Talk) {
        screen("${t.title}|${t.ar}", if (section == 0) ({ home() }) else ({ talkList(t.level) }))
        val people = t.lines.map { it.who }.distinct()
        val views = ArrayList<View>()
        val arabics = ArrayList<TextView>()
        col.addView(titled("Your role|اختر دورك", 19f, TEXT), lp(12))
        col.addView(text("اختر الطرف الذي تمثّله: تتكلم أنت بالإنكليزي ويجيبك الطرف الآخر بصوته.", 13f, DIM), lp(2))
        people.forEach { p -> col.addView(button("أنا $p") { rolePlay(t, p, 0) }, lp(8)) }
        t.lines.forEach { l ->
            val first = people.indexOf(l.who) % 2 == 0
            val a = arabicLine(l.ar); arabics.add(a)
            val bubble = card(english(l.who, 13f).apply { gravity = Gravity.LEFT; setTextColor(Color.parseColor(PRIMARY)) }, tappable(l.en, 19f), a)
            bubble.background = shape(if (first) "#FFFFFF" else "#E4E9F2", 20)
            views.add(bubble)
            col.addView(bubble, lp(8).apply { if (first) rightMargin = dp(28) else leftMargin = dp(28) })
        }
        col.addView(button(if (did("talk")) "✓ أنهيت، المحادثة التالية" else "✓ أنهيت، إلى الخطوة التالية") {
            val daily = !did("talk"); finished("talks", t.title); stampToday("talk"); markStreak()
            if (section == 0) nextStep() else talk(nextTalk())
        }, lp(18))
        var at = 0; var frac = 0f
        val root = scroll!!.parent as LinearLayout
        root.addView(dock({ if (at > 0 || frac > .02f) "متابعة" else "استماع" }, arabics,
            { playAll(t.lines.map { it.en }, views, { i -> pitchOf(people, t.lines[i].who) }, at.coerceIn(0, t.lines.lastIndex), frac) },
            { views.forEach { it.alpha = 1f }; at = playPos; frac = playFrac }, compact = true), root.indexOfChild(scroll) + 1, LinearLayout.LayoutParams(-1, -2))
        autoNext = { talk(following(talks, t, "talks", { it.level }) { it.title }); dockPlay?.invoke() }
    }

    @Suppress("UNUSED_PARAMETER") private fun pitchOf(people: List<String>, who: String) = 1.0f

    private fun rolePlay(t: Talk, me: String, i: Int) {
        if (i >= t.lines.size) {
            finished("talks", t.title); stampToday("talk"); markStreak()
            screen("Well done |أحسنت", { talk(t) })
            col.addView(card(text("أكملت المحادثة. أعدها بدور آخر، أو قل رأيك في الموضوع دقيقتين.", 18f)), lp(16))
            addNext()
            col.addView(button("إلى اليوم", "#E5E7EB", TEXT) { home() }, lp())
            return
        }
        val l = t.lines[i]; val people = t.lines.map { it.who }.distinct()
        screen("Turn ${i + 1} / ${t.lines.size}|دور", { talk(t) }, sub = if (l.who == me) "دورك: تكلّم أنت بالإنكليزي ($me)" else "يتكلم ${l.who} • أنت $me", focus = true)
        val arTv = arabicLine(l.ar)
        col.addView(card(tappable(l.en, 22f), arTv), lp(14))
        col.addView(button("الترجمة", "#E4E9F2", TEXT) {
            val on = !trOn(); prefs.edit().putBoolean("autoar", on).apply(); arTv.visibility = if (on) View.VISIBLE else View.GONE
        }.apply { textSize = 14f }, lp(8))
        val next = button("التالي") { rolePlay(t, me, i + 1) }
        if (l.who != me) {
            val speakIt = { player.pitch = 1f; player.rate = 0.9f * voiceRate(); onUtterance = { id -> if (id == "rp") { val here = col; here.postDelayed({ if (here === col) rolePlay(t, me, i + 1) }, 600) } }; speak(l.en, 0, "rp") }
            col.addView(listenRow(l.en, slowPill = false, auto = true, custom = speakIt), lp(10))
        } else {
            val status = text("", 17f, DIM, true).apply { gravity = Gravity.CENTER }
            col.addView(button("قل جملتك") { if (!listenEnglish()) status.text = "لا توجد خدمة تعرّف؛ قلها بصوت عالٍ ثم تابع" }, lp(10))
            col.addView(status, lp(10))
            onSpoken = { heard ->
                val score = heard.maxOfOrNull { Course.match(l.en, it) } ?: 0
                if (heard.isNotEmpty()) log((if (score >= 70) "sr" else "sw") to 1)
                status.text = (if (score >= 70) "ممتاز $score%" else "وصلت $score% — أعدها أو تابع") + "\nسمعتُ: " + (heard.firstOrNull() ?: "")
                status.setTextColor(Color.parseColor(if (score >= 70) GOOD else BAD))
            }
        }
        col.addView(next, lp(16))
    }

    // ---------- منهج المعهد ----------
    private fun passed() = read("units")
    private fun nextUnit() = units.firstOrNull { it.number.toString() !in passed() } ?: units.last()
    /** درس المعهد لهذا اليوم: الذي أُنجز اليوم، وإلا القادم. */
    private fun todayUnit() = (if (did("inst")) units.firstOrNull { it.number == prefs.getInt("instUnit", -1) } else null) ?: nextUnit()

    private fun classList() {
        screen("Institute course|منهج المعهد", null, 2, "أنجزت ${units.count { it.number.toString() in passed() }} من ${units.size} درسًا")
        // قسم الإضافات: ليس من المنهج، له عنوان وفاصل
        col.addView(sectionTitle("الإضافات", "ليست من المنهج: واجبات وامتحانات", "#4C2A9A"), lp(14))
        col.addView(row("Homework|واجبات المعهد", "${sheets.count { it.title in read("homework") }} من ${sheets.size} منجز",
            look = Triple(R.drawable.ic_story, "#B45309", "#FEF3C7")) { homeworkList() }, lp(10))
        val log = examLog()
        col.addView(LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(16))
            background = WaveDrawable.card("#4C2A9A", 24); elevation = dp(3).toFloat()
            addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.ic_exam); setColorFilter(Color.parseColor("#4C2A9A")); setPadding(dp(11), dp(11), dp(11), dp(11)); background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) } }, LinearLayout.LayoutParams(dp(54), dp(54)))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(14), 0)
                addView(titled("Exams|امتحانات المعهد", 18f, "#FFFFFF"))
                addView(text(if (log.isEmpty()) "أصوات • كتابة • استماع • تكلم" else "${log.size} امتحان مأخوذ • المعدل ${log.sumOf { it.third.first * 100 / it.third.second.coerceAtLeast(1) } / log.size}%", 13f, "#DDD6FE"))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(text("‹", 28f, "#FFFFFF", true))
            setOnClickListener { examHub() }
        }, lp(10))
        col.addView(View(this).apply { setBackgroundColor(Color.parseColor("#D5DAE5")) }, LinearLayout.LayoutParams(-1, dp(2)).apply { topMargin = dp(22) })
        col.addView(sectionTitle("المنهج الدراسي", "دروس الكتاب بالترتيب", PRIMARY), lp(16))
        units.forEach { u ->
            val mark = if (u.number.toString() in passed()) "✓ " else ""
            col.addView(row("${mark}${u.number}. ${u.title}|${u.ar}", "${pagesOf(u).size} صفحة") { pageList(u) }, lp(8))
        }
    }

    private fun sectionTitle(title: String, note: String, color: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(text(title, 19f, color, true)); addView(text(note, 13f, DIM))
    }

    /** امتحانات المعهد: اختر نوع الامتحان ثم عشرة أسئلة من كلمات الدروس. */
    private fun examHub() {
        examType = null
        val log = examLog()
        screen("Exams|امتحانات المعهد", ::classList, sub = if (log.isEmpty()) "اختر نوع الامتحان" else "أخذت ${log.size} امتحان • أفضل نتيجة ${log.maxOf { it.third.first * 100 / it.third.second.coerceAtLeast(1) }}%")
        val back = { examHub() }
        fun pool() = courseWords()
        fun ten() = pool().shuffled().take(10)
        fun kind(id: String, title: String, note: String, color: String, bg: String, go: () -> Unit) =
            col.addView(row(title, note, look = Triple(R.drawable.ic_exam, color, bg)) { examType = id; go() }, lp(10))
        kind("الأصوات", "Sounds|امتحان الأصوات", "تسمع كلمة وتختار الصحيحة من صف متقارب", "#B45309", "#FEF3C7") { examSounds(0, 0) }
        kind("الكتابة", "Writing|امتحان الكتابة", "تسمع الكلمة وتكتب إملاءها", "#0369A1", "#E0F2FE") { spell(ten(), 0, 0, back) }
        kind("الاستماع", "Listening|امتحان الاستماع", "تسمع الكلمة وتختار معناها", "#15803D", "#DCFCE7") { quiz(ten(), pool(), true, back, arabic = true) }
        kind("التكلم", "Speaking|امتحان التكلم", "تقرأ الكلمة بصوتك ويُقيَّم نطقك", "#BE185D", "#FCE7F3") { speak(ten(), 0, 0, back) }
        heading("أرشيف الدرجات")
        if (log.isEmpty()) col.addView(text("ما أخذت أي امتحان بعد. تظهر هنا كل درجاتك.", 14f, DIM), lp(6))
        val fmt = java.text.SimpleDateFormat("d/M  HH:mm", java.util.Locale.ENGLISH)
        log.take(30).forEach { (t, kindName, sc) ->
            val p = sc.first * 100 / sc.second.coerceAtLeast(1)
            col.addView(LinearLayout(this).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12)); background = shape("#FFFFFF", 16)
                addView(LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL
                    addView(text("امتحان $kindName", 15f, TEXT, true)); addView(text(fmt.format(java.util.Date(t)), 12f, DIM)) }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(text("${sc.first} / ${sc.second}", 15f, DIM, true).apply { setPadding(0, 0, dp(8), 0) })
                addView(text("$p%", 15f, "#FFFFFF", true).apply { gravity = Gravity.CENTER; setPadding(dp(12), dp(5), dp(12), dp(5)); background = shape(if (p >= 80) "#15803D" else if (p >= 50) "#B45309" else "#B91C1C", 12) })
            }, lp(6))
        }
    }

    private fun examSounds(i: Int, right: Int) {
        if (i >= 10) return result(right, 10) { examHub() }
        val l = sounds.random(); val row = l.rows.random()
        pick("استمع ${i + 1} / 10", row, row.random(), { examHub() }) { ok -> examSounds(i + 1, right + if (ok) 1 else 0) }
    }

    private fun pagesOf(u: Unit_) = pages.filter { it.lesson == u.number }

    private val bookColors = mapOf('r' to "#C81E1E", 'g' to "#2E9E3F", 'b' to "#1E96D1", 'o' to "#D9781E", 'p' to "#5B2DB0")

    /** نص إنكليزي بألوان الكتاب، وكل كلمة تُسمع بالضغط. */
    private fun bookText(raw: String, size: Float, color: String = "#1F2433", bold: Boolean = false): TextView {
        val (plain, spans) = Book.colored(raw)
        return tappable(plain, size).apply {
            setTextColor(Color.parseColor(color)); if (bold) typeface = Typeface.DEFAULT_BOLD
            val body = text as android.text.Spannable
            spans.forEach { body.setSpan(android.text.style.ForegroundColorSpan(Color.parseColor(bookColors.getValue(it.color))), it.from, it.to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }
    }

    /** كل صفحات الدرس بعناوينها؛ تفتح أي واحدة مباشرة. */
    private fun pageList(u: Unit_, current: Int = -1) {
        val list = pagesOf(u)
        if (list.size < 2) return bookPage(u, 0)
        val out: () -> Unit = if (section == 0) ({ home() }) else ({ classList() })
        screen("${u.number}. ${u.title}|${u.ar}", out, sub = "${list.size} صفحة • اختر أي صفحة")
        list.forEachIndexed { i, p ->
            val title = (p.rows.firstOrNull { it.tag == 'T' } ?: p.rows.firstOrNull { it.tag == 'H' } ?: p.rows.firstOrNull())
                ?.let { Book.colored(it.text.substringBefore('|')).first }.orEmpty()
            col.addView(button("${i + 1}.  $title", if (i == current) "#E4E9F2" else "#FFFFFF", TEXT) { bookPage(u, i) }.apply {
                textSize = 16f; gravity = Gravity.LEFT; textDirection = View.TEXT_DIRECTION_LTR
            }, lp(8))
        }
        col.addView(button("اختبار الدرس") { unitQuiz(u, u.quiz.shuffled().take(10), 0, 0) }, lp(16))
    }

    private val sheets by lazy { Sheets.parse(assets.open("homework.txt").bufferedReader().readText()) }

    private fun homeworkList() {
        screen("Homework|واجبات المعهد", { classList() })
        sheets.asReversed().forEach { h ->
            val mark = if (h.title in read("homework")) "✓ " else ""
            col.addView(row("$mark${h.title}|${h.ar}", (if (h.sound == "-") "قراءة وأسئلة • B1" else "الدرس ${h.lesson} • الصوت ${h.sound}")) { homework(h) }, lp(10))
        }
    }

    /** ورقة واجب: القطعة، الكلمات، ثم أسئلة تكتب إجابتها وتصحَّح. */
    private fun homework(h: Homework) {
        screen("${h.title}|${h.ar}", { homeworkList() }, sub = if (h.sound == "-") "Reading Practice • Level B1" else "Reading Practice • The Sound ${h.sound}")
        val views = ArrayList<View>()
        val arabics = ArrayList<View>()
        h.passage.forEach { p ->
            val c = card(tappable(p, 19f))
            translations[p.trim()]?.let { val a = arabicLine(it); arabics.add(a); c.addView(a) }
            views.add(c); col.addView(c, lp(8))
        }
        var hwResume = 0; var hwFrac = 0f
        (scroll!!.parent as LinearLayout).addView(dock({ if (hwResume > 0 || hwFrac > .02f) "متابعة القطعة" else "استماع القطعة" }, arabics,
            { playAll(h.passage, views, from = hwResume.coerceIn(0, (h.passage.size - 1).coerceAtLeast(0)), fromFrac = hwFrac) },
            { views.forEach { it.alpha = 1f }; hwResume = playPos; hwFrac = playFrac }, compact = true))
        heading("Key Words|الكلمات المهمة")
        col.addView(card(*h.words.map { (w, d) -> tappable("$w : $d", 17f) }.toTypedArray()).apply { background = shape("#FEF9C3", 22) }, lp(8))
        heading("Questions|الأسئلة")
        val checks = ArrayList<() -> Boolean>()
        h.asks.forEachIndexed { i, a ->
            val key = "hw:${h.title}:$i"
            val field = EditText(this).apply {
                setText(prefs.getString(key, "")); hint = "Write your answer"; textSize = 18f
                textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.LEFT
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            }
            val result = text("", 15f, DIM, true).apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.LEFT }
            checks.add {
                val answer = field.text.toString(); val ok = a.right(answer)
                prefs.edit().putString(key, answer).apply()
                result.text = (if (ok) "✓ Correct" else "✗ Model answer: ${a.model}")
                result.setTextColor(Color.parseColor(if (ok) GOOD else BAD))
                ok
            }
            col.addView(card(tappable("${i + 1}. ${a.q}", 18f), field, result), lp(8))
        }
        col.addView(button("✓ صحّح إجاباتي") {
            val right = checks.count { it() }
            if (right == checks.size) { val daily = !did("inst"); if (daily) prefs.edit().putInt("instUnit", nextUnit().number).apply(); finished("homework", h.title); stampToday("inst"); markStreak(); if (daily) nextStep() }
            Toast.makeText(this, "$right / ${checks.size}", Toast.LENGTH_LONG).show()
        }, lp(14))
        col.addView(text("التصحيح يبحث عن الكلمات المهمة فقط، ولا يدقق القواعد.", 13f, DIM), lp(8))
    }

    /** صفحة من الكتاب كما هي: الترتيب والنص والألوان. */
    private fun bookPage(u: Unit_, i: Int) {
        val list = pagesOf(u)
        if (list.isEmpty()) return unit(u, 0)
        val p = list[i.coerceIn(0, list.size - 1)]
        val out: () -> Unit = if (section == 0) ({ home() }) else ({ classList() })
        screen("Lesson ${u.number} • ${i + 1} / ${list.size}|الدرس", out, focus = true)
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = shape("#F8F1DE", 22); elevation = dp(2).toFloat(); setPadding(dp(16), dp(16), dp(16), dp(20))
        }
        val read = ArrayList<String>(); val views = ArrayList<View>()
        var resumeAt = 0; var resumeFrac = 0f
        val arabics = ArrayList<View>()
        p.rows.forEachIndexed { idx, r ->
            val view: View = when (r.tag) {
                'L' -> bookText(r.text, 16f, "#1E96D1", true)
                'T' -> bookText(r.text, 30f, "#1E96D1", true)
                'H' -> bookText(r.text, 21f, "#4B2AAD", true)
                'R' -> columns(r.text.split('|').map { cell ->
                    bookText(cell.trim(), 19f, bold = true).apply { gravity = Gravity.CENTER; background = shape("#FFFCF2", 10); setPadding(dp(4), dp(10), dp(4), dp(10)) }
                })
                else -> bookText(r.text, 18f)
            }
            sheet.addView(view, lp(if (r.tag == 'T' || r.tag == 'H') 12 else 7))
            read.add(r.text.split('|').joinToString(", ") { Book.colored(it).first }); views.add(view)
            translations[Book.colored(r.text).first.trim()]?.let { val a = arabicLine(it); arabics.add(a); sheet.addView(a, lp(2)) }
            // ملاحظة المستخدم تحت السطر، وتلوين السطر؛ كلاهما محفوظ
            val hlKey = "hl:${u.number}:${p.id}:$idx"; val ntKey = "nt:${u.number}:${p.id}:$idx"
            val note = text(prefs.getString(ntKey, "") ?: "", 14f, "#7C2D12").apply { visibility = if ((prefs.getString(ntKey, "") ?: "").isEmpty()) View.GONE else View.VISIBLE; textDirection = View.TEXT_DIRECTION_RTL; background = shape("#FFEDD5", 12); setPadding(dp(10), dp(6), dp(10), dp(6)) }
            sheet.addView(note, lp(4))
            fun paintHl() { view.background = if (prefs.getBoolean(hlKey, false)) shape("#FDE68A", 10) else null }
            if (view is TextView) paintHl()
            val lineItems = {
                val hl = prefs.getBoolean(hlKey, false)
                listOfNotNull<Pair<String, () -> Unit>>(
                    "ابدأ القراءة من هنا" to { stopPlaying(); views.forEach { it.alpha = 1f }; resumeAt = idx; resumeFrac = 0f; playAll(read, views, from = idx) },
                    if (view is TextView) (if (hl) "إزالة تلوين السطر" else "تلوين السطر") to { prefs.edit().putBoolean(hlKey, !hl).apply(); paintHl() } else null,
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
            val cells = if (view is TextView) listOf(view) else (view as android.view.ViewGroup).let { g -> (0 until g.childCount).mapNotNull { g.getChildAt(it) as? TextView } }
            cells.forEachIndexed { k, c ->
                val color = wordColor(c) { from -> "wb:${u.number}:${p.id}:$idx:$k:$from" }
                onWordLongPress(c) { range -> listOfNotNull(range?.let { color(it) }) + lineItems() }
            }
        }
        if (list.size > 1) col.addView(button("كل الصفحات (${i + 1} من ${list.size})", "#E4E9F2", TEXT) { pageList(u, i) }.apply { textSize = 14f }, lp(8))
        col.addView(sheet, lp(10))
        (scroll!!.parent as LinearLayout).addView(dock({ if (resumeAt > 0 || resumeFrac > .02f) "متابعة الصفحة" else "استماع الصفحة" }, arabics,
            { playAll(read, views, from = resumeAt.coerceIn(0, (read.size - 1).coerceAtLeast(0)), fromFrac = resumeFrac) },
            { views.forEach { it.alpha = 1f }; resumeAt = playPos; resumeFrac = playFrac }, compact = true))
        col.addView(columns(listOfNotNull(
            if (i > 0) button("السابقة", "#E4E9F2", TEXT) { bookPage(u, i - 1) } else null,
            if (i + 1 < list.size) button("التالية") { bookPage(u, i + 1) }
            else button("اختبار الدرس") { unitQuiz(u, u.quiz.shuffled().take(10), 0, 0) })), lp(10))
        col.addView(button("شرح بالعربي (من التطبيق، ليس من الكتاب)", "#FFFFFF", DIM) { unit(u, 0) }.apply { textSize = 14f }, lp(10))
    }

    /** أقسام الشرح العربي الإضافي. */
    private fun unit(u: Unit_, i: Int) {
        if (i >= u.sections.size) return bookPage(u, 0)
        val section = u.sections[i]
        val out: () -> Unit = if (this.section == 0) ({ home() }) else ({ classList() })
        val intro = u.sections.first().title.startsWith("تعرّف")
        val partLabel = if (intro && i == 0) "Intro|مقدمة الدرس" else { val k = if (intro) i else i + 1; val n = if (intro) u.sections.size - 1 else u.sections.size; "Part $k / $n|القسم" }
        screen(partLabel, out, sub = "الدرس ${u.number}: ${u.ar}", focus = true)
        col.addView(text(section.title, 21f, TEXT, true), lp(14))
        section.items.forEach { item ->
            when (item.kind) {
                'E' -> col.addView(card(text(item.text, 17f).apply { textDirection = View.TEXT_DIRECTION_RTL }), lp(8))
                'W' -> col.addView(columns(item.text.split('|').map { w -> wordChip(w.trim(), w.trim(), 20f) }), lp(8))
                else -> {
                    val status = text("", 14f, DIM, true).apply { gravity = Gravity.CENTER }
                    col.addView(card(tappable(item.text, 20f), listenRow(item.text, base = true, slowPill = false), columns(listOf(
                        button("اقرأ", "#E4E9F2", TEXT) {
                            onSpoken = { heard ->
                                val score = heard.maxOfOrNull { Course.match(item.text, it) } ?: 0
                                status.text = "سمعت: ${heard.firstOrNull().orEmpty()} ($score%)"
                                status.setTextColor(Color.parseColor(if (score >= 70) GOOD else BAD))
                            }
                            if (!listenEnglish()) status.text = "لا توجد خدمة تعرّف على الصوت"
                        })), status), lp(8))
                }
            }
        }
        col.addView(columns(listOfNotNull(
            if (i > 0) button("السابق", "#E4E9F2", TEXT) { unit(u, i - 1) } else null,
            button(if (i + 1 < u.sections.size) "التالي" else "رجوع إلى الكتاب") { unit(u, i + 1) })), lp(18))
    }

    private fun unitQuiz(u: Unit_, items: List<Quiz>, i: Int, right: Int) {
        if (i >= items.size) {
            val ok = items.isEmpty() || Course.passed(right, items.size)
            if (ok) { if (!did("inst")) prefs.edit().putInt("instUnit", u.number).apply(); finished("units", u.number.toString()); stampToday("inst"); markStreak() }
            screen(if (ok) "Lesson ${u.number} done |أنجزت الدرس" else "Not passed yet|لم تنجح بعد", { classList() })
            col.addView(card(text("$right / ${items.size}", 44f, if (ok) GOOD else BAD, true).apply { gravity = Gravity.CENTER }), lp(20))
            if (ok) addNext()
            if (!ok) col.addView(button("راجع الدرس") { bookPage(u, 0) }, lp(14))
            else if (section != 0) units.getOrNull(units.indexOf(u) + 1)?.let { n -> col.addView(button("الدرس التالي") { bookPage(n, 0) }, lp(14)) }
            col.addView(button("إلى اليوم", "#E4E9F2", TEXT) { home() }, lp())
            return
        }
        val q = items[i]
        screen("Question ${i + 1} / ${items.size}|سؤال", { bookPage(u, 0) }, focus = true)
        col.addView(card(text(q.q, 21f, TEXT, true).apply { gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_FIRST_STRONG }), lp(14))
        var answered = false
        val options = (q.wrong + q.answer).shuffled()
        val buttons = ArrayList<TextView>()
        options.forEach { o ->
            val b = button(o, "#FFFFFF", TEXT) { tapped ->
                if (!answered) {
                    answered = true
                    val ok = o == q.answer
                    tapped.background = shape(if (ok) GOOD else BAD, 16); tapped.setTextColor(Color.WHITE)
                    if (!ok) buttons[options.indexOf(q.answer)].apply { background = shape(GOOD, 16); setTextColor(Color.WHITE) }
                    col.addView(button("التالي") { unitQuiz(u, items, i + 1, right + if (ok) 1 else 0) }, lp(16))
                }
            }
            buttons.add(b); col.addView(b, lp(10))
        }
    }

    /** صف أعمدة من اليسار إلى اليمين. */
    private fun columns(cells: List<View>) = LinearLayout(this).apply {
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        cells.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) }) }
    }

    private fun vowel(word: String, v: String) = SpannableString(word).also { sp ->
        val at = word.lowercase().indexOf(v)
        if (at >= 0) sp.setSpan(android.text.style.ForegroundColorSpan(Color.parseColor(BAD)), at, at + v.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun classLesson(l: ClassLesson) {
        screen("${l.title}|${l.ar}", if (section == 0) ({ home() }) else ({ roadMap() }))
        if (l.rows.isNotEmpty()) {
            col.addView(titled("Tap a word to hear it|اضغط الكلمة لتسمع الفرق", 16f, TEXT), lp(14))
            col.addView(columns(l.heads.map { english(it.uppercase(), 34f).apply { setTextColor(Color.parseColor(BAD)) } }), lp(4))
            l.rows.forEach { row ->
                col.addView(columns(row.mapIndexed { i, w ->
                    wordChip(w, vowel(w, l.heads[i]), 22f)
                }), lp(8))
            }
            col.addView(button("تمرين: أي كلمة سمعت؟") { earDrill(l, 0, 0) }, lp(14))
        }
        if (l.statements.isNotEmpty()) col.addView(titled("True or false?|صح أم خطأ؟ اقرأ الجملة بصوت عالٍ ثم اختر", 16f, TEXT), lp(20))
        l.statements.forEach { (q, answer) ->
            val c = card(tappable(q, 18f))
            val result = text("", 16f, DIM, true).apply { gravity = Gravity.CENTER }
            c.addView(columns(listOf(true, false).map { choice ->
                button(if (choice) "True" else "False", "#E4E9F2", TEXT) {
                    val ok = choice == answer
                    result.text = if (ok) "صحيح ✓" else "خطأ، استمع للكلمتين وحاول"
                    result.setTextColor(Color.parseColor(if (ok) GOOD else BAD))
                }
            }), lp(8))
            c.addView(result, lp(6))
            col.addView(c, lp(8))
        }
        if (l.sentences.isNotEmpty()) col.addView(titled("Read aloud|اقرأ بصوت عالٍ", 16f, TEXT), lp(20))
        onSpoken = null
        l.sentences.forEach { en ->
            val status = text("", 15f, DIM, true).apply { gravity = Gravity.CENTER }
            val c = card(tappable(en, 20f))
            c.addView(listenRow(en, base = true, slowPill = false), lp(8))
            c.addView(columns(listOf(
                button("اقرأ") {
                    onSpoken = { heard ->
                        val score = heard.maxOfOrNull { Course.match(en, it) } ?: 0
                        status.text = "سمعت: ${heard.firstOrNull().orEmpty()} ($score%)"
                        status.setTextColor(Color.parseColor(if (score >= 70) GOOD else BAD))
                    }
                    if (!listenEnglish()) status.text = "لا توجد خدمة تعرّف على الصوت"
                })), lp(8))
            c.addView(status, lp(6))
            col.addView(c, lp(8))
        }
    }

    /** يسمع كلمة من ثلاث متقاربة ويختارها. */
    private fun earDrill(l: ClassLesson, i: Int, right: Int) {
        val total = 10
        if (i >= total) {
            val ok = Course.passed(right, total)
            val index = sounds.indexOf(l)
            if (ok && index == sound()) { prefs.edit().putInt("sound", index + 1).apply(); stampToday("lastDone"); markStreak() }
            screen("Result|النتيجة", { classLesson(l) })
            col.addView(card(text("$right / $total", 44f, if (ok) GOOD else BAD, true).apply { gravity = Gravity.CENTER },
                text(if (ok) "أحسنت" else "تحتاج ${Course.PASS}%. استمع للكلمات ثم أعد.", 16f, DIM).apply { gravity = Gravity.CENTER }), lp(20))
            if (ok) addNext()
            col.addView(button("أعد التمرين", "#E5E7EB", TEXT) { earDrill(l, 0, 0) }, lp(14))
            col.addView(button("إلى اليوم", "#E5E7EB", TEXT) { home() }, lp())
            if (section != 0 && ok && index >= 0 && sound() < sounds.size) col.addView(button("المرحلة التالية") { soundLesson(sound()) }, lp())
            return
        }
        val row = l.rows.random()
        pick("استمع ${i + 1} / $total", row, row.random(), { classLesson(l) }) { ok -> earDrill(l, i + 1, right + if (ok) 1 else 0) }
    }

    /** يُسمع كلمة واحدة من صف متقارب ويُطلب اختيارها. */
    private fun pick(title: String, row: List<String>, word: String, backTo: () -> Unit, then: (Boolean) -> Unit) {
        screen(title, backTo, focus = true)
        col.addView(listenRow(word, base = true, slowPill = false, auto = true), lp(20))
        var answered = false
        col.addView(columns(row.map { w ->
            button(w, "#FFFFFF", TEXT) { tapped ->
                if (!answered) {
                    answered = true
                    val ok = w == word
                    soundResult(sounds.indexOfFirst { row in it.rows }, ok)
                    tapped.background = shape(if (ok) GOOD else BAD, 16); tapped.setTextColor(Color.WHITE)
                    col.addView(text(if (ok) "صحيح " else "كانت: $word", 20f, if (ok) GOOD else BAD, true).apply { gravity = Gravity.CENTER }, lp(14))
                    col.addView(button("التالي") { then(ok) }, lp(14))
                }
            }.apply { textSize = 24f }
        }), lp(16))
    }

    private fun dictionary(first: String = "") {
        screen("Dictionary|القاموس", null, 4, "اكتب بالإنكليزية أو العربية • يعمل بدون إنترنت")
        val field = EditText(this).apply {
            hint = "word / كلمة أو جملة"; textSize = 20f; gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            background = shape("#FFFFFF"); setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        col.addView(field, lp(14))
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun entry(en: String, ar: String) = card(
            english(en, 22f).apply { gravity = Gravity.LEFT },
            text(ar, 17f, DIM).apply { textDirection = View.TEXT_DIRECTION_RTL }
        ).let { sounding(it, en, true, 22) { remember(en) } }.also { wordMenu(it, en) }
        fun show(q: String) {
            results.removeAllViews()
            val words = Library.wordRanges(q).map { q.substring(it) }
            when {
                q.isBlank() -> {
                    val recent = prefs.getString("searches", "")!!.split('\n').filter { it.isNotEmpty() }
                    if (recent.isNotEmpty()) results.addView(titled("Recent|آخر ما بحثت عنه", 16f, TEXT), lp(14))
                    recent.forEach { w -> results.addView(entry(w, Library.meaning(w, dict) ?: "—"), lp(8)) }
                }
                words.size > 1 -> {
                    results.addView(text("معنى كل كلمة على حدة، وليست ترجمة للجملة:", 14f, DIM), lp(12))
                    words.forEach { w -> results.addView(entry(w, Library.meaning(w, dict) ?: "غير موجودة"), lp(8)) }
                }
                else -> {
                    val found = Library.search(q, dict)
                    if (found.isEmpty()) results.addView(text("غير موجودة في القاموس. جرّب «ترجمة بالإنترنت».", 15f, DIM), lp(14))
                    found.forEach { results.addView(entry(it.first, it.second), lp(8)) }
                }
            }
        }
        var pending: Runnable? = null
        field.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                pending?.let { field.removeCallbacks(it) }
                pending = Runnable { show(s.toString()) }.also { field.postDelayed(it, 250) }
            }
        })
        col.addView(button("اقرأ الكل دفعة واحدة") {
            if (field.text.isBlank()) Toast.makeText(this, "اكتب أو الصق الجملة أولًا", Toast.LENGTH_SHORT).show() else say(field.text.toString())
        }, lp(10))
        col.addView(button("⏹ إيقاف", "#E4E9F2", TEXT) { player.stop() }, lp(8))
        col.addView(columns(listOf(
            button("انطقها", "#E4E9F2", TEXT) {
                onSpoken = { heard -> field.setText(heard.firstOrNull().orEmpty()) }
                if (!listenEnglish()) Toast.makeText(this, "لا توجد خدمة تعرّف على الصوت", Toast.LENGTH_SHORT).show()
            },
            button("ترجمة بالإنترنت", "#E4E9F2", TEXT) { translateOnline(field.text.toString()) })), lp(10))
        col.addView(results, lp(4))
        field.setText(first); if (first.isEmpty()) show("")
    }

    private fun remember(word: String) {
        val list = listOf(word) + prefs.getString("searches", "")!!.split('\n').filter { it.isNotEmpty() && it != word }
        prefs.edit().putString("searches", list.take(15).joinToString("\n")).apply()
    }

    /** للجمل الكاملة: يفتح مترجم غوغل في الهاتف (يحتاج إنترنت غالبًا). */
    private fun translateOnline(t: String) {
        if (t.isBlank()) return
        val i = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, t).setPackage("com.google.android.apps.translate")
        try { startActivity(i) } catch (_: ActivityNotFoundException) {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "ترجم بواسطة"))
        }
    }

    /** كل ما أُخذ حتى الآن، وأي درس يُفتح من جديد. */
    private fun pastLessons() {
        screen("My lessons|دروسي السابقة", ::home, sub = "اضغط أي درس لتعيده")
        val learned = lessons.take(done()).flatMap { it.words }.distinctBy { it.en }
        if (learned.isNotEmpty()) col.addView(row("Review learned words|راجع كلماتك", "${learned.size} كلمة تعلمتها") {
            reviewDue(learned.shuffled().take(15), 0) { pastLessons() }
        }, lp(12))
        val taken = passed()
        val institute = units.filter { it.number.toString() in taken || it.number <= nextUnit().number }
        heading("Institute lessons|دروس المعهد")
        institute.forEach { u -> col.addView(row("${u.number}. ${u.title}|${u.ar}", if (u.number.toString() in taken) "✓ أنجزته" else "درسك الحالي") { pageList(u) }, lp(8)) }
        if (done() > 0) { heading("Path days|أيام الطريق")
            lessons.take(done()).forEachIndexed { i, l -> col.addView(row("Day ${i + 1}: ${l.title}|اليوم ${i + 1}", l.grammar) { startDay(i) }, lp(8)) } }
        if (sound() > 0) { heading("Sounds|الأصوات")
            sounds.take(sound()).forEachIndexed { i, l -> col.addView(row("Sound ${i + 1}|صوت ${i + 1}", l.ar) { soundLesson(i) }, lp(8)) } }
    }

    private fun heading(t: String) { col.addView(titled(t, 17f, TEXT), lp(20)) }

    private fun more() {
        screen("Library|المكتبة", null, 1, "اقرأ، استمع، وتصفّح بحرية")
        val st = nextStory(); val tk = nextTalk()
        // بطاقة المتابعة
        col.addView(LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(16))
            background = WaveDrawable.card(PRIMARY, 26)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(text("تابع من حيث وقفت", 13f, "#C9D3E6"))
                addView(titled("${st.title}|${st.ar}", 21f, "#FFFFFF"))
                addView(text("قصة • ${Library.NAMES[st.level - 1]}", 13f, "#C9D3E6").apply { setPadding(0, dp(4), 0, 0) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(FrameLayoutOf(R.drawable.ic_play, 48), LinearLayout.LayoutParams(dp(48), dp(48)))
            setOnClickListener { story(st) }
        }, lp(12))
        col.addView(row("${tk.title}|${tk.ar}", "محادثة • ${Library.NAMES[tk.level - 1]}", look = Triple(R.drawable.ic_talk, "#0369A1", "#E0F2FE")) { talk(tk) }, lp(8))

        heading("Sections|الأقسام")
        fun cat(res: Int, color: String, back: String, title: String, done: Int, total: Int, onTap: () -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(14), dp(14), dp(14))
            background = shape("#FFFFFF", 22); elevation = dp(1).toFloat()
            addView(tile(res, color, back, true))
            addView(titled(title, 16f, TEXT).apply { setPadding(0, dp(10), 0, 0) })
            addView(text("$done من $total", 12f, DIM).apply { setPadding(0, dp(2), 0, dp(8)) })
            addView(android.widget.ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = total.coerceAtLeast(1); progress = done; progressTintList = ColorStateList.valueOf(Color.parseColor(color)); progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor(back))
            }, LinearLayout.LayoutParams(-1, dp(6)))
            foreground = RippleDrawable(ColorStateList.valueOf(0x22000000), null, shape("#FFFFFF", 22)); setOnClickListener { onTap() }
        }
        val allWords = topics.flatMap { it.words }
        col.addView(columns(listOf(
            cat(R.drawable.ic_story, "#BE185D", "#FCE7F3", "Stories|القصص", storyDone().count { it }, stories.size) { storyList() },
            cat(R.drawable.ic_talk, "#0369A1", "#E0F2FE", "Talks|المحادثات", talkDone().count { it }, talks.size) { talkList() })), lp(8))
        col.addView(columns(listOf(
            cat(R.drawable.ic_review, "#B45309", "#FEF3C7", "Words|المفردات", known().let { k -> allWords.count { it.en in k } }, allWords.size) { library() },
            cat(R.drawable.ic_road, "#0F766E", "#CCFBF1", "Road map|الطريق", sound().coerceAtMost(sounds.size), sounds.size) { roadMap() })), lp(8))
        val wrong = allWords.filter { it.en in weak() }
        if (wrong.isNotEmpty()) col.addView(button("راجع كلمات أخطأت بها (${wrong.size})", "#E4E9F2", TEXT) { quiz(wrong.shuffled().take(10), allWords, false, ::more) }, lp(12))
        heading("Speaking practice|تدريب التكلم")
        col.addView(row("Copy the sentence|قلّد الجملة", "اسمع، سجّل صوتك، وقارن", look = Triple(R.drawable.ic_echo, "#0369A1", "#E0F2FE")) { shadow(shadowList(), 0) }, lp(8))
        val weakSounds = HardSounds.weak(recentLog(), sounds.size).take(2)
        col.addView(row("Hard sounds|أصواتك الصعبة", if (weakSounds.isEmpty()) "تمرين الأصوات المتقاربة • 3 دقائق" else weakSounds.joinToString(" و ") { "\u2066${HardSounds.label(sounds[it], it)}\u2069" } + " تحتاج تمرين", look = Triple(R.drawable.ic_ear, "#B45309", "#FEF3C7")) { hardSounds() }, lp(8))
        col.addView(row("Free talk|محادثة حرة", "احچي ويه جمناي بأي موضوع • مجاني", look = Triple(R.drawable.ic_mic, "#4C2A9A", "#EDE4FF")) { freeTalk() }, lp(8))
    }

    /** أحمر للضعيف، أصفر للمتوسط، أخضر للجيد: ألوان فاتحة تُقرأ على الخلفية الكحلية. */
    private fun rateColor(p: Int) = if (p >= 80) "#6EE7A8" else if (p >= 40) "#FCD34D" else "#FCA5A5"

    private fun FrameLayoutOf(res: Int, size: Int) = android.widget.FrameLayout(this).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        addView(ImageView(this@MainActivity).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(Color.parseColor(PRIMARY)) }, android.widget.FrameLayout.LayoutParams(dp(size / 2), dp(size / 2), Gravity.CENTER))
    }

    private fun roadMap() {
        screen("Road map|خريطة الطريق", if (section == 0) ({ home() }) else ({ more() }), sub = "مرحلة الصوت ثم ثلاثون يومًا")
        sounds.forEachIndexed { i, l ->
            val open = i <= sound()
            col.addView(row("${if (i < sound()) "" else if (open) "▶" else ""}  Sound ${i + 1}|صوت ${i + 1}", l.ar, open) { soundLesson(i) }, lp(8))
        }
        lessons.forEachIndexed { i, l ->
            val open = sound() >= sounds.size && Course.open(i, done())
            col.addView(row("${if (i < done()) "" else if (open) "▶" else ""}  Day ${i + 1}: ${l.title}|اليوم ${i + 1}", l.grammar, open) { startDay(i) }, lp(8))
        }
    }

    // ---------- صندوق الأمثلة: صور وملاحظات يقرؤها المطوّر من الهاتف ----------
    private fun inboxDir() = File(getExternalFilesDir(null), "inbox").apply { mkdirs() }

    private fun voiceRate() = prefs.getInt("rate", 10) / 10f
    private fun wordRate() = prefs.getInt("wrate", 10) / 10f

    /** سجل الأيام: خطوات اليوم المنجزة، وآخر 14 يومًا نشطًا أو فائتًا. */
    private fun dailyLog() {
        screen("Daily log|السجل اليومي", { settings() }, 3)
        val steps = daySteps(); val finished = steps.count { it.done }
        col.addView(card(text("اليوم: أنجزت $finished من ${steps.size} خطوات", 18f, PRIMARY, true),
            *steps.map { text((if (it.done) "✓ " else "○ ") + it.title.substringAfter('|'), 15f, if (it.done) TEXT else DIM) }.toTypedArray()), lp(10))
        val days = read("days").map { it.toLong() }.toSet()
        val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val t = today()
        val rows = (0L..13L).map { i -> val d = t - i; val on = d in days || (i == 0L && finished > 0)
            text((if (on) "✓ " else "✗ ") + "${names[java.time.LocalDate.ofEpochDay(d).dayOfWeek.value - 1]}  ${java.time.LocalDate.ofEpochDay(d)}" + (if (i == 0L) "  (اليوم)" else ""), 15f, if (on) TEXT else DIM) }
        col.addView(card(text("آخر 14 يومًا: درست ${(0L..13L).count { (t - it) in days }} يومًا • السلسلة ${streak()}", 16f, PRIMARY, true), *rows.toTypedArray()), lp(10))
    }

    private fun settings() {
        screen("Settings|الإعدادات", null, 3)
        col.addView(row(" Upload photos and notes|ارفع لي صورًا وملاحظات", "صور دروس المعهد أو التعديلات التي تريدها") { inbox() }, lp(12))
        col.addView(row("Daily log|السجل اليومي", "شنو أنجزت كل يوم وأداؤك") { dailyLog() }, lp(10))
        col.addView(row("Weekly report|تقرير الأسبوع", "أيامك وكلماتك ونطقك، ووين تحسنت", look = Triple(R.drawable.ic_report, "#14305C", "#E4E9F2")) { weekly() }, lp(10))
        val fresh = Updates.fresh(this)
        col.addView(row("Update the app|تحديث التطبيق", if (fresh == null) "نسختك ${Updates.mine(this).removeSuffix(".0")}" else "أكو نسخة جديدة: ${fresh.number}", look = if (fresh == null) Triple(R.drawable.ic_update, "#14305C", "#E4E9F2") else Triple(R.drawable.ic_update, "#FFFFFF", "#0F766E")) { updateApp() }, lp(10))
        col.addView(row("Share the app|مشاركة التطبيق", "باركود أو رابط للتنزيل", look = Triple(R.drawable.ic_share, "#14305C", "#E4E9F2")) { shareApp() }, lp(10))
        fun stepper(title: String, key: String, def: Int, range: IntRange, show: (Int) -> String, changed: () -> Unit = {}) {
            val value = text(show(prefs.getInt(key, def)), 18f, PRIMARY, true).apply { gravity = Gravity.CENTER }
            fun move(d: Int) { val v = (prefs.getInt(key, def) + d).coerceIn(range.first, range.last); prefs.edit().putInt(key, v).apply(); value.text = show(v); changed() }
            val line = columns(listOf(button("−", "#E4E9F2", TEXT) { move(-1) }, value, button("+", "#E4E9F2", TEXT) { move(1) }))
            col.addView(card(text(title, 16f, TEXT, true), line), lp(10))
        }
        stepper("وقت التذكير اليومي", "hour", 20, 5..23, { "$it:00" }) { Reminder.schedule(this) }
        stepper("سرعة قراءة الجمل والقصة", "rate", 10, 5..15, { "${it * 10}%" }) { player.rate = 0.9f * voiceRate(); speak("This is my voice. I am learning English every day.", 0, "w") }
        stepper("سرعة نطق الكلمة عند النقر", "wrate", 10, 5..15, { "${it * 10}%" }) { say("beautiful") }
        stepper("سرعة تمرير القصة", "speed", 3, 1..10, { "$it" })
        col.addView(titled("Reading|القراءة", 17f, TEXT), lp(20))
        val sizeNow = text("${prefs.getFloat("size", 21f).toInt()}", 18f, PRIMARY, true).apply { gravity = Gravity.CENTER }
        fun bump(d: Float) { val v = (prefs.getFloat("size", 21f) + d).coerceIn(15f, 33f); prefs.edit().putFloat("size", v).apply(); sizeNow.text = "${v.toInt()}" }
        col.addView(card(text("حجم خط القصص", 16f, TEXT, true), columns(listOf(button("−", "#E4E9F2", TEXT) { bump(-2f) }, sizeNow, button("+", "#E4E9F2", TEXT) { bump(2f) }))), lp(10))
        val swatches = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER }
        val palette = listOf(TEXT, "#14305C", "#0F5132", "#7A2E0E", "#4B2AAD")
        fun paintSwatches() {
            swatches.removeAllViews()
            palette.forEach { c ->
                val on = (prefs.getString("tcol", TEXT) ?: TEXT) == c
                swatches.addView(View(this).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(c)); if (on) setStroke(dp(4), Color.parseColor("#8FB0E8")) }
                    setOnClickListener { prefs.edit().putString("tcol", c).apply(); paintSwatches() }
                }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
            }
        }
        paintSwatches()
        col.addView(card(text("لون خط القصص", 16f, TEXT, true), swatches), lp(10))
        val hlRow = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER }
        val hlPalette = listOf("#9ED8FF", "#FDE047", "#86EFAC", "#FBCFE8", "#FDBA74")
        fun paintHl() {
            hlRow.removeAllViews()
            hlPalette.forEach { c ->
                val on = (prefs.getString("hl", "#9ED8FF") ?: "#9ED8FF") == c
                hlRow.addView(View(this).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(c)); setStroke(dp(if (on) 4 else 1), Color.parseColor(if (on) PRIMARY else "#C5CCDA")) }
                    setOnClickListener { prefs.edit().putString("hl", c).apply(); paintHl() }
                }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
            }
        }
        paintHl()
        col.addView(card(text("لون تظليل الكلمة أثناء القراءة", 16f, TEXT, true), hlRow), lp(10))
        lateinit var autoBtn: TextView
        fun autoText() = if (prefs.getBoolean("autoar", false)) "الترجمة تظهر تلقائيًا: نعم" else "الترجمة تظهر تلقائيًا: لا"
        autoBtn = button(autoText(), "#E4E9F2", TEXT) { prefs.edit().putBoolean("autoar", !prefs.getBoolean("autoar", false)).apply(); autoBtn.text = autoText() }
        col.addView(autoBtn, lp(10))
        lateinit var bgBtn: TextView
        fun bgText() = if (prefs.getBoolean("bg", true)) "القراءة تستمر والشاشة مطفية: نعم" else "القراءة تستمر والشاشة مطفية: لا"
        bgBtn = button(bgText(), "#E4E9F2", TEXT) { prefs.edit().putBoolean("bg", !prefs.getBoolean("bg", true)).apply(); bgBtn.text = bgText() }
        col.addView(bgBtn, lp(10))
        col.addView(button("أعد مرحلة الأصوات من البداية", "#E4E9F2", TEXT) {
            prefs.edit().putInt("sound", 0).apply(); Toast.makeText(this, "عادت مرحلة الأصوات، ودروسك السابقة محفوظة", Toast.LENGTH_LONG).show(); home()
        }, lp(16))
        col.addView(button("تصفير كل شيء والبدء من الصفر", "#FEE2E2", BAD) { askReset() }, lp(24))
    }

    // ---------- التحديث والمشاركة ----------
    /** يسأل GitHub بهدوء؛ فإن وجد نسخة جديدة ظهرت بطاقتها في الرئيسية والإعدادات. */
    private fun lookForUpdate() {
        val before = Updates.fresh(this)?.tag
        if (before == null) Updates.clean(this)
        Updates.check(this, true) {
            if (isDestroyed || Updates.fresh(this)?.tag == before) return@check
            dirty.fill(true); if (shellShown && section in listOf(0, 3)) tabFn(section)
        }
    }

    private fun updateApp(backTo: () -> Unit = ::settings) {
        screen("App update|تحديث التطبيق", backTo)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(box, lp(0))
        val bar = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000; layoutDirection = View.LAYOUT_DIRECTION_RTL; progressTintList = ColorStateList.valueOf(Color.parseColor(PRIMARY)) }
        val say = text("", 15f, TEXT).apply { gravity = Gravity.CENTER }
        var drawn = ""
        fun paint() {
            if (!box.isAttachedToWindow && drawn.isNotEmpty()) return // خرج إلى شاشة أخرى
            val r = Updates.fresh(this); val file = r?.let { Updates.ready(this, it) }; val now = Updates.now
            if (now == Updates.Now.DOWNLOADING) {
                val all = Updates.total.coerceAtLeast(1); bar.isIndeterminate = false; bar.progress = (Updates.got * 1000 / all).toInt()
                say.text = "نزل ${Updates.got / 1_000_000} من ${all / 1_000_000} ميغا"
            } else if (now != Updates.Now.IDLE) { bar.isIndeterminate = true; say.text = if (now == Updates.Now.CHECKING) "أسأل GitHub..." else "أفحص الملف وأجهّز التثبيت..." }
            keepAwake(now == Updates.Now.DOWNLOADING || now == Updates.Now.PREPARING)
            val state = "$now ${r?.tag} ${file != null} ${Updates.mayInstall(this)} ${Updates.error}"
            if (state == drawn) return
            drawn = state; box.removeAllViews()
            listOf(bar, say).forEach { (it.parent as? android.view.ViewGroup)?.removeView(it) }
            val mine = Updates.mine(this).removeSuffix(".0")
            box.addView(card(text(if (r == null) "نسختك $mine" else "النسخة ${r.number} جاهزة", 21f, TEXT, true).apply { gravity = Gravity.CENTER },
                text(if (r != null) "نسختك الحالية $mine" else if (Updates.known(this) == null) "بعدني ما سألت عن الجديد" else "عندك آخر نسخة", 15f, DIM).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) }), lp(16))
            if (r != null && r.notes.isNotEmpty()) box.addView(card(text("الجديد بيها", 16f, TEXT, true), text(r.notes, 15f, TEXT).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL; setPadding(0, dp(6), 0, 0) }), lp(10))
            Updates.error?.let { box.addView(text(it, 15f, BAD, true).apply { gravity = Gravity.CENTER }, lp(14)) }
            if (now != Updates.Now.IDLE) {
                box.addView(card(say, bar), lp(12))
                if (now == Updates.Now.DOWNLOADING) box.addView(button("إيقاف", "#E4E9F2", TEXT) { Updates.pause() }, lp(12))
            } else if (r == null) box.addView(button("شوف إذا أكو نسخة جديدة") { Updates.check(this, false) { dirty.fill(true) } }, lp(14))
            else {
                val part = Updates.partial(this, r)
                if (file != null && !Updates.mayInstall(this)) {
                    box.addView(text("النسخة نزلت. أندرويد يريد سماحك مرة وحدة: افتح الصفحة، فعّل «السماح من هذا المصدر»، وارجع لهنا.", 15f, TEXT).apply { gravity = Gravity.CENTER }, lp(14))
                    box.addView(button("افتح صفحة السماح") {
                        try { startActivity(Updates.permission(this)) } catch (_: ActivityNotFoundException) { Toast.makeText(this, "افتح إعدادات التلفون ثم التطبيقات ثم طلاقة", Toast.LENGTH_LONG).show() }
                    }, lp(12))
                } else box.addView(button(if (file != null) "ثبّت التحديث" else if (part > 0) "كمّل التنزيل (باقي ${(r.size - part).coerceAtLeast(0) / 1_000_000} ميغا)" else "نزّل التحديث (${r.mb} ميغا)") { Updates.download(this, r) }, lp(14))
            }
            box.addView(text(if (r == null) "التطبيق يسأل وحده من تفتحه، وإذا صدرت نسخة جديدة يخبرك بالصفحة الأولى." else "الأفضل على واي فاي. إذا انقطع الاتصال يكمل من مكانه، وتقدمك ودروسك تبقى مثل ما هي.", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(14))
        }
        Updates.onChange = ::paint
        paint()
    }

    private fun shareApp(ask: Boolean = true) {
        screen("Share the app|مشاركة التطبيق", ::settings)
        val url = Updates.link(this); val here = col
        // الرابط لآخر نسخة منشورة: نتأكد منه، ونرسم الشاشة من جديد إن تغيّر
        if (ask && autoUpdate) Updates.check(this, true, force = true) { if (!isDestroyed && col === here && Updates.link(this) != url) shareApp(false) }
        val code = ImageView(this).apply { adjustViewBounds = true; contentDescription = "باركود تنزيل طلاقة"; setImageBitmap(Qr.bitmap(url, Color.parseColor(PRIMARY)) ?: Qr.bitmap(Updates.PAGE, Color.parseColor(PRIMARY))) }
        val card1 = card(text("الباركود", 17f, TEXT, true), text("خلّي صاحبك يوجّه كاميرا تلفونه عليه، ويفتح له رابط التنزيل.", 14f, DIM)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; addView(code, LinearLayout.LayoutParams(dp(250), dp(250)).apply { topMargin = dp(6) })
        }
        col.addView(card1, lp(16))
        val copy = button("انسخ الرابط", "#E4E9F2", TEXT) { b ->
            getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("طلاقة", url)); b.text = "انتسخ ✓"
        }
        val send = button("أرسل الرابط") {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "تطبيق «طلاقة» لتعلّم الإنكليزية، للأندرويد:\n$url"), null))
        }
        col.addView(card(text("الرابط", 17f, TEXT, true), text(url, 14f, DIM).apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.LEFT; setTextIsSelectable(true); setPadding(0, dp(6), 0, dp(10)) }, columns(listOf(send, copy))), lp(12))
        col.addView(text("للأندرويد فقط. إذا التلفون سأل عن السماح بالتثبيت من هذا المصدر، يوافق.", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(12))
    }

    /** يمسح الإنجازات والقراءات والإعدادات بعد إدخال الرمز؛ صورك المرفوعة تبقى. */
    private fun askReset() {
        val code = android.widget.EditText(this).apply {
            hint = "الرمز"; gravity = Gravity.CENTER
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        android.app.AlertDialog.Builder(this).setTitle("تصفير كل شيء")
            .setMessage("سيُمسح كل ما أنجزته وقرأته وترجع الإعدادات إلى أصلها. مفتاح جمناي وصورك تبقى. لا يمكن التراجع.")
            .setView(code).setNegativeButton("إلغاء", null)
            .setPositiveButton("تصفير") { _, _ ->
                if (code.text.toString() == "1122") {
                    leave = null; onUtterance = null; player.stop(); playingSeq = false
                    prefs.edit().clear().commit(); Reminder.schedule(this)
                    Toast.makeText(this, "رجع التطبيق إلى الصفر", Toast.LENGTH_LONG).show()
                    // إعادة تشغيل العملية كلها حتى لا يكتب أي شيء قديم في الذاكرة فوق الصفحة النظيفة
                    startActivity(packageManager.getLaunchIntentForPackage(packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    Runtime.getRuntime().exit(0)
                } else Toast.makeText(this, "الرمز غير صحيح", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private val thumbs = java.util.concurrent.Executors.newSingleThreadExecutor()

    private val imageTypes = listOf("jpg", "jpeg", "png", "webp", "heic", "heif")

    private fun inbox(shown: Int = 10) {
        screen("My uploads|صندوق الأمثلة", ::settings, sub = "ارفع صور ما تريد مثله، واكتب ملاحظتك")
        col.addView(text("بأي عدد: المس كل صورة تريدها ثم «إضافة»، أو من المعرض حدّدها واضغط «مشاركة» ثم «طلاقة».", 14f, DIM), lp(10))
        // منتقي الصور في أندرويد ١٣ فما فوق: لمسة لكل صورة ثم «إضافة»
        if (android.os.Build.VERSION.SDK_INT >= 33) col.addView(button("اختر صورًا") {
            val i = Intent(android.provider.MediaStore.ACTION_PICK_IMAGES)
                .putExtra(android.provider.MediaStore.EXTRA_PICK_IMAGES_MAX, android.provider.MediaStore.getPickImagesMaxLimit())
            try { @Suppress("DEPRECATION") startActivityForResult(i, PICK_REQ) }
            catch (_: ActivityNotFoundException) { Toast.makeText(this, "استعمل زر الملفات", Toast.LENGTH_SHORT).show() }
        }, lp(14))
        col.addView(button("ملفات أخرى (PDF)", "#E4E9F2", TEXT) {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*", "application/pdf", "text/*"))
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            try { @Suppress("DEPRECATION") startActivityForResult(i, PICK_REQ) }
            catch (_: ActivityNotFoundException) { Toast.makeText(this, "لا يوجد تطبيق ملفات", Toast.LENGTH_SHORT).show() }
        }, lp(14))
        val note = EditText(this).apply { hint = "اكتب ماذا تريد..."; textSize = 17f; minLines = 3; gravity = Gravity.TOP or Gravity.RIGHT; background = shape("#FFFFFF"); setPadding(dp(14), dp(14), dp(14), dp(14)) }
        col.addView(note, lp(12))
        col.addView(button("احفظ الملاحظة") {
            if (note.text.isNotBlank()) { File(inboxDir(), "notes.txt").appendText("${LocalDate.now()}: ${note.text}\n"); note.text.clear(); inbox() }
        }, lp(8))
        col.addView(text("تبقى على هاتفك. أقرؤها حين توصله بالحاسوب وتطلب مني ذلك.", 13f, DIM), lp(10))
        val files = inboxDir().listFiles().orEmpty().sortedByDescending { it.lastModified() }
        if (files.isNotEmpty()) col.addView(text("المحفوظ: ${files.size}", 15f, TEXT, true), lp(12))
        val pics = files.filter { it.name != "notes.txt" && it.extension.lowercase() in imageTypes }
        if (pics.isNotEmpty()) col.addView(button("حذف كل الصور (${pics.size})", "#FDE2E2", BAD) {
            android.app.AlertDialog.Builder(this).setTitle("حذف كل الصور؟").setMessage("ستُحذف ${pics.size} صورة نهائيًا. الملاحظات تبقى.")
                .setPositiveButton("احذف الكل") { _, _ -> pics.forEach { it.delete() }; inbox() }.setNegativeButton("إلغاء", null).show()
        }, lp(10))
        files.take(shown).forEach { f ->
            val parts = ArrayList<View>()
            if (f.name != "notes.txt" && f.extension.lowercase() in imageTypes) {
                val image = ImageView(this).apply { adjustViewBounds = true; maxHeight = dp(220); minimumHeight = dp(140) }
                parts.add(image)
                thumbs.execute {
                    val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 8 })
                    image.post { image.setImageBitmap(bmp) }
                }
            }
            parts.add(text(if (f.name == "notes.txt") f.readText().trim() else f.name, 14f))
            parts.add(text("حذف", 14f, BAD, true).apply { setPadding(0, dp(8), 0, 0); setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity).setTitle(if (f.name == "notes.txt") "حذف كل الملاحظات؟" else "حذف هذا الملف؟")
                    .setPositiveButton("احذف") { _, _ -> f.delete(); inbox() }.setNegativeButton("إلغاء", null).show()
            } })
            col.addView(card(*parts.toTypedArray()), lp(10))
        }
        if (files.size > shown) col.addView(button("اعرض المزيد (${files.size - shown})", "#E4E9F2", TEXT) { inbox(shown + 20) }, lp(12))
    }

    private fun keep(uri: Uri) {
        var name = "file"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
        name = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").takeLast(80)
        contentResolver.openInputStream(uri)?.use { from -> File(inboxDir(), "${System.nanoTime()}_$name").outputStream().use { from.copyTo(it) } }
    }

    private fun listenEnglish(): Boolean {
        pauseReading() // حتى لا يسمع المايك صوت التطبيق نفسه
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        return try { @Suppress("DEPRECATION") startActivityForResult(intent, SPEAK_REQ); true } catch (_: ActivityNotFoundException) { false }
    }

    private fun topic(t: Topic) {
        screen("${topicEn(t.title)}|${t.title}", ::library)
        val again = { topic(t) }
        col.addView(button("تعلّم الكلمات") { learn(t, 0) }, lp(16))
        col.addView(button("✓ اختبار المعنى") { quiz(t.words.shuffled().take(10), t.words, false, again) }, lp())
        col.addView(button("اختبار الاستماع") { quiz(t.words.shuffled().take(10), t.words, true, again) }, lp())
        col.addView(button("اكتب الكلمة") { spell(t.words.shuffled().take(8), 0, 0, again) }, lp())
        col.addView(button("تمرين النطق") { speak(t.words.shuffled().take(8), 0, 0, again) }, lp())
    }

    private fun learn(t: Topic, i: Int) {
        val w = t.words[i]
        screen("${i + 1} / ${t.words.size}", { topic(t) }, focus = true)
        val meaning = text("اضغط لإظهار المعنى", 18f, PRIMARY, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(12)) }
        meaning.setOnClickListener { meaning.text = w.ar; meaning.setTextColor(Color.parseColor(TEXT)); meaning.textSize = 26f }
        col.addView(card(english(w.en, 38f), meaning, english(w.example, 18f, false)).also { wordMenu(it, w.en) }, lp(16))
        col.addView(listenRow(w.en), lp(14))
        col.addView(listenRow(w.example, "استمع للجملة", slowPill = false), lp(8))
        col.addView(button(if (i + 1 < t.words.size) "التالي" else "انتهيت ✓") { if (i + 1 < t.words.size) learn(t, i + 1) else topic(t) }, lp(18))
        if (i > 0) col.addView(button("السابق", "#E5E7EB", TEXT) { learn(t, i - 1) }, lp())
    }

    private fun quiz(words: List<Word>, pool: List<Word>, listen: Boolean, done: () -> Unit, i: Int = 0, score: Int = 0, arabic: Boolean = !listen) {
        if (i >= words.size) return result(score, words.size, done)
        val w = words[i]
        screen("Question ${i + 1} / ${words.size}|سؤال", done, focus = true)
        if (listen) {
            col.addView(listenRow(w.en, auto = true), lp(20))
        } else col.addView(sounding(card(english(w.en, 34f)), w.en), lp(20))
        val options = Words.choices(w, pool)
        val buttons = ArrayList<TextView>()
        var answered = false
        options.forEach { o ->
            val b = button(if (arabic) o.ar else o.en, "#FFFFFF", TEXT) { tapped ->
                if (!answered) {
                    answered = true
                    val right = o.en == w.en
                    record(w, right)
                    tapped.background = shape(if (right) GOOD else BAD, 16); tapped.setTextColor(Color.WHITE)
                    if (!right) buttons[options.indexOf(w)].apply { background = shape(GOOD, 16); setTextColor(Color.WHITE) }
                    if (listen && arabic) col.addView(english(w.en, 26f), lp(14))
                    col.addView(button("التالي") { quiz(words, pool, listen, done, i + 1, score + if (right) 1 else 0, arabic) }, lp(18))
                }
            }
            buttons.add(b); col.addView(b, lp(12))
        }
    }

    private fun spell(words: List<Word>, i: Int, score: Int, done: () -> Unit) {
        if (i >= words.size) return result(score, words.size, done)
        val w = words[i]
        screen("Write ${i + 1} / ${words.size}|اكتب", done, focus = true)
        col.addView(card(text(w.ar, 30f, TEXT, true).apply { gravity = Gravity.CENTER }), lp(20))
        col.addView(listenRow(w.en, "تلميح صوتي", base = true, slowPill = false), lp(12))
        val input = EditText(this).apply {
            textSize = 24f; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_LTR; hint = "English"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        }
        col.addView(input, lp(12))
        var answered = false
        col.addView(button("تحقّق") { b ->
            if (!answered && input.text.isNotBlank()) {
                answered = true; b.visibility = View.GONE
                val right = Words.norm(input.text.toString()) == Words.norm(w.en)
                record(w, right)
                col.addView(text(if (right) "صحيح " else "الصواب: ${w.en}", 22f, if (right) GOOD else BAD, true).apply { gravity = Gravity.CENTER }, lp(14))
                col.addView(button("التالي") { spell(words, i + 1, score + if (right) 1 else 0, done) }, lp(14))
            }
        }, lp(12))
    }

    private fun speak(words: List<Word>, i: Int, score: Int, done: () -> Unit) {
        if (i >= words.size) return result(score, words.size, done)
        val w = words[i]
        screen("Say ${i + 1} / ${words.size}|انطق", done, focus = true)
        col.addView(card(english(w.en, 34f), text(w.ar, 20f, DIM).apply { gravity = Gravity.CENTER }), lp(20))
        col.addView(listenRow(w.en), lp(12))
        val status = text("", 20f, DIM, true).apply { gravity = Gravity.CENTER }
        var ok = false
        col.addView(button("اضغط وانطق") {
            if (!listenEnglish()) status.text = "لا توجد خدمة تعرّف على الصوت في الهاتف"
        }, lp(12))
        col.addView(status, lp(12))
        onSpoken = { heard ->
            val right = Words.pronounced(w.en, heard)
            wordSaid(w.en, heard, right)
            if (right) { ok = true; record(w, true) }
            status.text = if (right) "ممتاز " else "سمعت: ${heard.firstOrNull().orEmpty()} — حاول مرة أخرى"
            status.setTextColor(Color.parseColor(if (right) GOOD else BAD))
        }
        col.addView(button("التالي") { speak(words, i + 1, score + if (ok) 1 else 0, done) }, lp(18))
    }

    @Deprecated("") override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_REQ && resultCode == RESULT_OK) {
            val uris = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            keepAll(uris); return
        }
        if (requestCode != SPEAK_REQ) return
        if (resultCode != RESULT_OK) {
            when (resultCode) {
                RecognizerIntent.RESULT_NO_MATCH -> "ما سمعت كلامًا واضحًا، حاول مرة ثانية"
                RecognizerIntent.RESULT_NETWORK_ERROR, RecognizerIntent.RESULT_SERVER_ERROR -> "التعرّف على الصوت يحتاج إنترنت"
                RecognizerIntent.RESULT_AUDIO_ERROR -> "تعذّر التسجيل من المايك"
                else -> null
            }?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
            return
        }
        onSpoken?.invoke(data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty())
    }

    private var examType: String? = null
    private fun examLog() = prefs.getStringSet("exam_log", emptySet())!!.mapNotNull { e -> e.split('|').takeIf { it.size == 4 }?.let { Triple(it[0].toLong(), it[1], it[2].toInt() to it[3].toInt()) } }.sortedByDescending { it.first }

    private fun result(score: Int, total: Int, done: () -> Unit) {
        examType?.let { t -> prefs.edit().putStringSet("exam_log", prefs.getStringSet("exam_log", emptySet())!! + "${System.currentTimeMillis()}|$t|$score|$total").apply(); examType = null }
        screen("Result|النتيجة", done)
        col.addView(card(
            text("$score / $total", 44f, if (score * 10 >= total * 7) GOOD else BAD, true).apply { gravity = Gravity.CENTER },
            text(if (score == total) "رائع، كلها صحيحة! " else if (score * 10 >= total * 7) "أحسنت، استمر " else "راجع الكلمات وحاول مرة ثانية", 18f, DIM).apply { gravity = Gravity.CENTER }
        ), lp(24))
        col.addView(button("متابعة") { done() }, lp(18))
    }

    // ---------- أدوات الشاشات الجديدة ----------
    private fun recentLog() = logs(today() - 27..today())
    /** صوت اليوم الصعب: يُختار مرة واحدة في اليوم حتى لا تتغير خطوات اليوم وسطه. */
    private fun hardToday(): Int {
        val saved = prefs.getString("hardDay", "")!!.split(':')
        if (saved[0].toLongOrNull() == today()) return saved.getOrNull(1)?.toIntOrNull() ?: -1
        val k = HardSounds.weak(recentLog(), sounds.size).firstOrNull() ?: -1
        prefs.edit().putString("hardDay", "${today()}:$k").apply(); return k
    }

    /** زر من أزرار شريط القصة نفسه: دائرة بيضاء أو زرقاء للرئيسي، وتحتها اسمها. */
    private inner class Round(res: Int, private val main: Boolean, label: String, onTap: () -> Unit) {
        private val size = if (main) 54 else 46
        private val icon = ImageView(this@MainActivity).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(Color.parseColor(if (main) "#FFFFFF" else "#3D5AF1")) }
        private val circle = android.widget.FrameLayout(this@MainActivity).apply {
            background = oval(if (main) "#3D5AF1" else "#FFFFFF"); elevation = dp(if (main) 8 else 3).toFloat(); contentDescription = label
            if (main && android.os.Build.VERSION.SDK_INT >= 28) { outlineSpotShadowColor = Color.parseColor("#3D5AF1"); outlineAmbientShadowColor = Color.parseColor("#3D5AF1") }
            addView(icon, android.widget.FrameLayout.LayoutParams(dp(size / 2), dp(size / 2), Gravity.CENTER))
            isClickable = true; isFocusable = true; setOnClickListener { onTap() }
        }
        val cap = text(label, 11f, if (main) "#3D5AF1" else DIM, main).apply { gravity = Gravity.CENTER; maxLines = 1 }
        val box = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; addView(circle, LinearLayout.LayoutParams(dp(size), dp(size))); addView(cap, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }) }
        fun show(res: Int, label: String) { icon.setImageResource(res); circle.contentDescription = label; cap.text = label }
        fun enable(on: Boolean) { circle.isEnabled = on; box.alpha = if (on) 1f else .4f }
    }

    /** شريط القصة نفسه بأزرار أخرى: الكرة في الوسط، والزر الرئيسي على اليمين، وسطر حالة فوقه إن وُجد. */
    private fun bottomPanel(status: TextView?, left: List<Round>, right: List<Round>): SpeakOrb {
        val orb = SpeakOrb(this).apply { elevation = dp(6).toFloat() }
        dockOrb = orb
        val bar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(Color.parseColor("#F4F5F8")); setPadding(dp(14), dp(6), dp(14), dp(8)) }
        status?.let { bar.addView(it.apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }) }
        bar.addView(LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL
            background = GlowBarDrawable(); elevation = dp(4).toFloat(); clipToOutline = true; setPadding(dp(8), dp(12), dp(8), dp(8))
            left.forEach { addView(it.box, LinearLayout.LayoutParams(0, -2, 1f)) }
            addView(orb, LinearLayout.LayoutParams(dp(66), dp(66)))
            right.forEach { addView(it.box, LinearLayout.LayoutParams(0, -2, 1f)) }
        }, LinearLayout.LayoutParams(-1, -2))
        (scroll!!.parent as LinearLayout).addView(bar, LinearLayout.LayoutParams(-1, -2))
        return orb
    }

    private val micReq = 9
    private fun hasMic(): Boolean {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) return true
        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), micReq); return false
    }
    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, names, results)
        if (code == micReq && results.isNotEmpty()) Toast.makeText(this, if (results[0] == 0) "تمام، اضغط المايك مرة ثانية" else "التسجيل يحتاج إذن المايك: إعدادات التلفون ← التطبيقات ← طلاقة", Toast.LENGTH_LONG).show()
    }

    /** أزرار قصيرة تلتف على أكثر من سطر؛ واحد منها مختار. */
    private fun choices(labels: List<String>, selected: Int, then: (Int) -> Unit): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val chips = ArrayList<TextView>()
        fun paint(sel: Int) = chips.forEachIndexed { k, c -> c.background = shape(if (k == sel) PRIMARY else "#E4E9F2", 14); c.setTextColor(Color.parseColor(if (k == sel) "#FFFFFF" else TEXT)) }
        val room = resources.displayMetrics.widthPixels - dp(66)
        var line: LinearLayout? = null; var used = 0
        labels.forEachIndexed { k, l ->
            val c = text(l, 14f, TEXT, true).apply { gravity = Gravity.CENTER; minHeight = dp(44); setPadding(dp(14), dp(8), dp(14), dp(8)); isClickable = true; isFocusable = true; setOnClickListener { paint(k); then(k) } }
            chips.add(c); c.measure(0, 0); val w = c.measuredWidth + dp(8)
            if (line == null || used + w > room) { line = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }; box.addView(line, lp(6)); used = 0 }
            line!!.addView(c, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) }); used += w
        }
        paint(selected); return box
    }

    // ---------- قلّد الجملة ----------
    /** جمل قصيرة لها تسجيل كامل: من القصص المقروءة والقصة القادمة ودروس الطريق المفتوحة. */
    private fun shadowList(): List<Pair<String, String>> {
        val seen = read("stories")
        val mine = (stories.filter { it.title in seen }.takeLast(8) + nextStory()).flatMap { s -> s.parts.flatMap { Library.lines(it.first, it.second) } } + lessons.take(done() + 1).flatMap { it.sentences }
        return mine.distinctBy { it.first }.filter { (en, _) -> en.trim().split(' ').size in 4..12 && Library.recorded(en, voice).size == 1 }.shuffled().take(8)
    }

    private fun shadow(list: List<Pair<String, String>>, i: Int) {
        if (i >= list.size) {
            if (list.isNotEmpty()) markStreak()
            screen("Well done |أحسنت", ::more)
            col.addView(card(text("قلّدت ${list.size} جمل. التكرار اليومي هو اللي يخلي لسانك يمشي وحده.", 18f)), lp(16))
            col.addView(button("جمل ثانية") { shadow(shadowList(), 0) }, lp(14))
            col.addView(button("إلى المكتبة", "#E5E7EB", TEXT) { more() }, lp())
            return
        }
        val (en, ar) = list[i]
        screen("Sentence ${i + 1} / ${list.size}|جملة", ::more, focus = true)
        val here = col
        val line = tappable(en, 25f).apply { gravity = Gravity.CENTER }
        col.addView(card(line, text(ar, 16f, DIM).apply { gravity = Gravity.CENTER }), lp(14))

        class Lane(color: String, name: String, onTap: () -> Unit) {
            val button = ImageView(this@MainActivity).apply { setImageResource(R.drawable.ic_play); imageTintList = ColorStateList.valueOf(Color.WHITE); setPadding(dp(11), dp(11), dp(11), dp(11)); background = oval(color); contentDescription = "تشغيل $name"; isClickable = true; isFocusable = true; setOnClickListener { onTap() } }
            val wave = WaveView(this@MainActivity, Color.parseColor(color))
            val cap = text(name, 13f, DIM)
            val row = LinearLayout(this@MainActivity).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL
                addView(button, LinearLayout.LayoutParams(dp(46), dp(46)).apply { leftMargin = dp(10) }); addView(wave, LinearLayout.LayoutParams(0, dp(48), 1f)) }
            fun playing(on: Boolean) { button.setImageResource(if (on) R.drawable.ic_stop else R.drawable.ic_play); if (!on) wave.heard = -1f }
        }
        fun secs(ms: Int) = String.format(Locale.ENGLISH, "%.1f", ms / 1000f) + " ثانية"
        var model: Shadow.Shape? = null
        var mine: ByteArray? = null
        var speaker: Speaker? = null
        var rec: Mic? = null
        var thenMine = false
        val raw = java.io.ByteArrayOutputStream()
        val meter = FloatArray(WaveView.COUNT)
        var hushMine: () -> Unit = {}; var playMine: () -> Unit = {}; var playModel: (Boolean) -> Unit = {}; var toggleRec: () -> Unit = {}

        val his = Lane("#3D5AF1", "جمناي") { if (playingSeq) { thenMine = false; pauseReading() } else playModel(false) }
        val my = Lane("#B45309", "أنت") { if (speaker != null) hushMine() else playMine() }
        val noteHead = text("اسمع الجملة، وبعدها اضغط المايك وقلّدها", 16f, TEXT, true)
        val noteBody = text("حاول تقولها بنفس السرعة والنغمة.", 13f, DIM)
        val note = card(noteHead, noteBody)
        val both = Round(R.drawable.ic_echo, false, "قارن الاثنين") { if (mine != null) playModel(true) }.apply { enable(false) }
        val mic = Round(R.drawable.ic_mic, true, "سجّل صوتك") { toggleRec() }
        val next = Round(if (i == list.lastIndex) R.drawable.ic_check else R.drawable.ic_next, false, if (i == list.lastIndex) "إنهاء" else "التالي") { shadow(list, i + 1) }
        my.row.alpha = .35f; my.button.isEnabled = false
        col.addView(card(his.row, his.cap, my.row.apply { setPadding(0, dp(12), 0, 0) }, my.cap), lp(10))
        col.addView(note, lp(10))
        val orb = bottomPanel(null, listOf(next), listOf(both, mic))

        hushMine = { speaker?.let { it.release(); orb.setActive(false) }; speaker = null; my.playing(false) }
        playMine = {
            mine?.let { pcm ->
                pauseReading(); hushMine()
                val ms = pcm.size / 2 * 1000L / Mic.RATE; val t0 = android.os.SystemClock.uptimeMillis()
                var sp: Speaker? = null
                sp = Speaker(Mic.RATE) { here.post { if (speaker === sp) hushMine() } }
                speaker = sp; sp.play(pcm); sp.finish(); my.playing(true); orb.setActive(true)
                val tick = object : Runnable { override fun run() { if (speaker !== sp) return; my.wave.heard = ((android.os.SystemClock.uptimeMillis() - t0) / ms.toFloat()).coerceAtMost(1f); here.postDelayed(this, 40) } }
                here.post(tick)
            }
        }
        fun stopRec() {
            val m = rec ?: return
            rec = null; m.stop(); mic.show(R.drawable.ic_mic, "سجّل مرة ثانية")
            val pcm = Pcm.shorts(synchronized(raw) { raw.toByteArray() })
            val shape = Shadow.shape(Shadow.levels(pcm, Mic.RATE)); val good = Shadow.clean(pcm, Mic.RATE, shape)
            mine = Pcm.bytes(good); my.wave.bars = Shadow.bars(Shadow.levels(good, Mic.RATE), WaveView.COUNT); my.cap.text = "أنت • ${secs(shape.speechMs)}"
            my.row.alpha = 1f; my.button.isEnabled = true; both.enable(true)
            val (head, tip, fine) = model?.let { Shadow.advice(it, shape) } ?: Triple("تسجّل صوتك", "اسمع الاثنين ولاحظ الفرق.", true)
            noteHead.text = head; noteBody.text = tip; note.background = shape(if (fine) "#DCFCE7" else "#FEF3C7", 22)
        }
        val quit = { thenMine = false; rec?.let { rec = null; it.stop(); mic.show(R.drawable.ic_mic, "سجّل صوتك") }; hushMine(); onUtterance = null; player.stop(); playingSeq = false }
        playModel = { compare ->
            stopRec(); hushMine(); thenMine = compare
            playAll(listOf(en), listOf(line))
            val clear = leave; leave = { quit(); clear?.invoke() }
        }
        toggleRec = {
            if (rec != null) stopRec() else if (hasMic()) {
                thenMine = false; pauseReading(); hushMine(); synchronized(raw) { raw.reset() }; meter.fill(0f)
                val m = Mic { chunk ->
                    synchronized(raw) { raw.write(chunk) }
                    val level = (Shadow.levels(Pcm.shorts(chunk), Mic.RATE).maxOrNull() ?: 0f) / 4000f
                    here.post { if (rec != null) { System.arraycopy(meter, 1, meter, 0, meter.size - 1); meter[meter.size - 1] = level.coerceIn(0f, 1f); my.wave.bars = meter.copyOf() } }
                }
                if (!m.start()) Toast.makeText(this, "المايك مشغول بتطبيق ثاني", Toast.LENGTH_LONG).show()
                else {
                    rec = m; mic.show(R.drawable.ic_stop, "خلصت"); my.row.alpha = 1f; my.button.isEnabled = false; both.enable(false)
                    noteHead.text = "دا أسجّل… احچي هسه"; noteBody.text = "اضغط «خلصت» من تكمّل."; note.background = shape("#FFFFFF", 22)
                    here.postDelayed({ if (rec === m) stopRec() }, maxOf(8000L, (model?.speechMs ?: 0) * 3L))
                }
            }
        }
        dockToggle = { on ->
            his.playing(on)
            if (on) here.post(object : Runnable { override fun run() { if (!playingSeq || here !== col) return; his.wave.heard = player.fraction(); here.postDelayed(this, 40) } })
            else if (thenMine) { thenMine = false; playMine() }
        }
        leave = { quit() }
        Thread { runCatching {
            val (pcm, rate) = Pcm.decode(assets.openFd("voice/${voice[Library.recorded(en, voice).first()]}.m4a"))
            val levels = Shadow.levels(pcm, rate); val shape = Shadow.shape(levels)
            here.post { model = shape; his.wave.bars = Shadow.bars(levels, WaveView.COUNT); his.cap.text = "جمناي • ${secs(shape.speechMs)}" }
        } }.start()
        here.postDelayed({ if (here === col && rec == null && !playingSeq && speaker == null) playModel(false) }, 500)
    }

    // ---------- أصواتك الصعبة ----------
    private fun percentBar(p: Int) = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100; progress = p; progressTintList = ColorStateList.valueOf(Color.parseColor("#3D5AF1")); progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#E4E9F2"))
    }

    private fun hardSounds() {
        screen("Hard sounds|أصواتك الصعبة", ::more)
        val log = recentLog(); val weak = HardSounds.weak(log, sounds.size)
        val k = weak.firstOrNull() ?: (today() % sounds.size).toInt()
        col.addView(LinearLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(16))
            background = WaveDrawable.card(PRIMARY, 26)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(text(if (weak.isEmpty()) "تمرين اليوم • 3 دقائق" else "أضعف صوت عندك • 3 دقائق", 13f, "#C9D3E6"))
                addView(text("\u2066${HardSounds.label(sounds[k], k)}\u2069", 24f, "#FFFFFF", true))
                addView(text("تسمع 4 كلمات وتختار، وبعدها تلفظ 4", 13f, "#C9D3E6").apply { setPadding(0, dp(4), 0, 0) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(FrameLayoutOf(R.drawable.ic_play, 48), LinearLayout.LayoutParams(dp(48), dp(48)))
            contentDescription = "ابدأ التمرين"; setOnClickListener { drill(k, 0, 0) }
        }, lp(12))
        val tried = sounds.indices.filter { HardSounds.total(log, it) > 0 }.sortedBy { HardSounds.percent(log, it) }
        if (tried.isNotEmpty()) col.addView(card(text("نسبة الصح بكل صوت (آخر 4 أسابيع)", 16f, TEXT, true)).apply {
            tried.forEach { n ->
                val p = HardSounds.percent(log, n)!!
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, 0); isClickable = true; isFocusable = true; setOnClickListener { drill(n, 0, 0) }
                    addView(LinearLayout(this@MainActivity).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL
                        addView(text(HardSounds.label(sounds[n], n), 18f, TEXT, true).apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.RIGHT }, LinearLayout.LayoutParams(0, -2, 1f)); addView(text("$p%", 16f, TEXT, true)) })
                    addView(text("${sounds[n].rows.first().joinToString(" • ")}   (${HardSounds.total(log, n)})", 13f, DIM).apply { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.RIGHT })
                    addView(percentBar(p), LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(6) })
                })
            }
        }, lp(12))
        col.addView(text("تنحسب من أغلاطك بالنطق والإملاء وتمييز الأصوات. الصوت يطلع من تمرين اليوم إذا وصل ${HardSounds.MASTERED}%.", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(14))
    }

    /** أربع كلمات تُسمع وأربع تُلفظ، كلها من درس الصوت نفسه. */
    private fun drill(k: Int, i: Int, right: Int) {
        val l = sounds[k]; val back = if (section == 0) ({ home() }) else ({ hardSounds() })
        if (i >= 8) {
            val daily = hardToday() == k && !did("hard"); if (hardToday() == k) stampToday("hard"); markStreak()
            screen("$right / 8", back)
            col.addView(card(text("${right * 100 / 8}%", 44f, if (right >= 6) GOOD else BAD, true).apply { gravity = Gravity.CENTER },
                text(if (right >= 7) "ممتاز، هذا الصوت دا يثبت عندك." else if (right >= 5) "زين. تمرين ثاني باچر ويصير أقوى." else "صوت صعب، اسمع كلماته بهدوء وعيد التمرين.", 17f, DIM).apply { gravity = Gravity.CENTER }), lp(20))
            if (daily && section == 0) addNext()
            col.addView(button("أعد التمرين") { drill(k, 0, 0) }, lp(14))
            col.addView(button("اسمع كلمات الصوت", "#E4E9F2", TEXT) { classLesson(l) }, lp())
            col.addView(button("رجوع", "#E5E7EB", TEXT) { back() }, lp())
            return
        }
        val row = l.rows.shuffled().first()
        if (i < 4) { pick("Listen ${i + 1} / 8|استمع", row, row.random(), back) { ok -> drill(k, i + 1, right + if (ok) 1 else 0) }; return }
        val word = row.random()
        screen("Say ${i + 1} / 8|الفظ", back, focus = true)
        col.addView(card(english(word, 38f), text(Library.meaning(word, dict).orEmpty(), 18f, DIM).apply { gravity = Gravity.CENTER }), lp(18))
        col.addView(listenRow(word, base = true), lp(12))
        val status = text("", 17f, DIM, true).apply { gravity = Gravity.CENTER }
        var first: Boolean? = null
        val go = button("التالي") { drill(k, i + 1, right + if (first == true) 1 else 0) }.apply { visibility = View.GONE }
        col.addView(button("اضغط والفظ") { if (!listenEnglish()) { status.text = "لا توجد خدمة تعرّف على الصوت في الهاتف"; go.visibility = View.VISIBLE } }, lp(12))
        col.addView(status, lp(12)); col.addView(go, lp(14))
        onSpoken = { heard ->
            val ok = Words.pronounced(word, heard)
            // المحاولة الأولى وحدها تُحسب، والباقي تدريب
            if (first == null && heard.isNotEmpty()) { first = ok; log((if (ok) "sr" else "sw") to 1); soundResult(k, ok) }
            status.text = if (ok) "ممتاز ✓" else "سمعت: ${heard.firstOrNull().orEmpty()} — استمع وحاول مرة ثانية"
            status.setTextColor(Color.parseColor(if (ok) GOOD else BAD)); go.visibility = View.VISIBLE
        }
    }

    // ---------- تقرير الأسبوع ----------
    private fun weekly(back: Int = 0) {
        val week = Weekly.week(today(), back); val old = Weekly.week(today(), back + 1)
        val now = logs(week); val before = logs(old)
        val days = read("days").map { it.toLong() }.toSet()
        screen("Weekly report|تقرير الأسبوع", { settings() })
        val months = listOf("كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران", "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول")
        fun date(d: Long) = LocalDate.ofEpochDay(d).let { "${it.dayOfMonth} ${months[it.monthValue - 1]}" }
        col.addView(text("${date(week.first)} – ${date(week.last)}", 14f, DIM).apply { gravity = Gravity.CENTER }, lp(8))
        fun rate(m: Map<String, Int>) = Weekly.percent(m["sr"] ?: 0, m["sw"] ?: 0)
        val had = before.isNotEmpty()
        fun tile(value: String, label: String, last: String?) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = shape("#FFFFFF", 22); elevation = dp(1).toFloat(); setPadding(dp(14), dp(12), dp(14), dp(12))
            addView(text(value, 27f, TEXT, true).apply { textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.RIGHT }); addView(text(label, 14f, TEXT)); addView(text(if (last == null) " " else "الأسبوع اللي قبله $last", 12f, DIM))
        }
        val dn = week.count { it in days }; val db = old.count { it in days }
        col.addView(columns(listOf(tile("$dn من 7", "أيام تمرّنت", "$db".takeIf { db > 0 }), tile("${now["new"] ?: 0}", "كلمة جديدة", "${before["new"] ?: 0}".takeIf { had }))), lp(8))
        col.addView(columns(listOf(tile(rate(now)?.let { "$it%" } ?: "—", "نطقك صح", rate(before)?.let { "$it%" }), tile("${now["read"] ?: 0}", "قصص ومحادثات", "${before["read"] ?: 0}".takeIf { had }))), lp(8))

        // دقائق التمرين: عمود لكل يوم ورقمه فوقه
        val mins = week.map { d -> val s = Weekly.parse(prefs.getString("w_$d", null))["sec"] ?: 0; if (s == 0) 0 else (s / 60).coerceAtLeast(1) }
        val top = mins.max().coerceAtLeast(1); val names = listOf("اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت", "أحد")
        val head = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; addView(text("دقائق التمرين", 16f, TEXT, true), LinearLayout.LayoutParams(0, -2, 1f)); addView(text("المجموع ${mins.sum()}", 13f, DIM)) }
        val chart = LinearLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.BOTTOM
            mins.forEachIndexed { i, m -> addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(text(if (m > 0) "$m" else "–", 13f, if (m > 0) TEXT else DIM, m > 0).apply { gravity = Gravity.CENTER })
                addView(View(this@MainActivity).apply { background = GradientDrawable().apply { setColor(Color.parseColor(if (m > 0) "#3D5AF1" else "#D5DAE5")); val r = dp(4).toFloat(); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) } }, LinearLayout.LayoutParams(dp(22), dp(if (m > 0) (84 * m / top).coerceAtLeast(4) else 2)).apply { topMargin = dp(3) })
                addView(View(this@MainActivity).apply { setBackgroundColor(Color.parseColor("#D5DAE5")) }, LinearLayout.LayoutParams(-1, dp(1)))
                addView(text(names[i], 11f, DIM).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0); maxLines = 1 })
            }, LinearLayout.LayoutParams(0, -2, 1f)) } }
        col.addView(card(head, chart.apply { setPadding(0, dp(10), 0, 0) }), lp(10))

        val (up, down) = Weekly.change(before, now, sounds.size)
        fun line(t: Triple<Int, Int, Int>) = text("صوت \u2066${HardSounds.label(sounds[t.first], t.first)}\u2069: من ${t.second}% إلى ${t.third}%", 15f, TEXT)
        if (up != null || down != null) col.addView(card(*listOfNotNull(
            up?.let { text("↑ تحسنت", 16f, "#0F6B63", true) }, up?.let { line(it) }, down?.let { text("↓ يحتاج شغل", 16f, "#B45309", true).apply { setPadding(0, dp(if (up != null) 8 else 0), 0, 0) } }, down?.let { line(it) }).toTypedArray()), lp(10))
        (down?.first ?: HardSounds.weak(recentLog(), sounds.size).firstOrNull())?.let { k -> col.addView(button("تمرّن على \u2066${HardSounds.label(sounds[k], k)}\u2069") { drill(k, 0, 0) }, lp(12)) }
        if (now.isEmpty()) col.addView(text("الأرقام تنحسب من نسخة 86 وطالع، فأول تقرير كامل يطلع بعد أسبوع.", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(12))
        col.addView(button(if (back == 0) "الأسبوع اللي قبله" else "هذا الأسبوع", "#E4E9F2", TEXT) { weekly(if (back == 0) 1 else 0) }, lp(10))
    }

    // ---------- المحادثة الحرة مع جمناي ----------
    /** المفتاح في ملف وحده: لا يدخل النسخ الاحتياطي ولا يمسحه التصفير. */
    private val secret by lazy { getSharedPreferences("gk", MODE_PRIVATE) }
    private fun liveKey() = secret.getString("key", "")!!
    private var talkLive: LiveTalk? = null

    private fun freeTalk() {
        screen("Free talk|محادثة حرة", ::more)
        val topics = LivePrompt.TOPICS
        col.addView(card(text("اختار موضوع", 17f, TEXT, true), choices(topics.map { it.first }, prefs.getInt("ftTopic", 0).coerceIn(topics.indices)) { prefs.edit().putInt("ftTopic", it).apply() }), lp(12))
        col.addView(card(text("شلون يصلّحلك؟", 17f, TEXT, true), choices(listOf("بعد كل جملة", "بس الغلط الكبير"), prefs.getInt("ftFix", 0).coerceIn(0, 1)) { prefs.edit().putInt("ftFix", it).apply() }), lp(10))
        val ready = liveKey().isNotEmpty()
        col.addView(button(if (ready) "ابدأ المحادثة" else "أول شي: حط مفتاح جمناي المجاني") { if (!ready) geminiKey() else if (hasMic()) liveTalk() }, lp(14))
        if (ready) col.addView(row("Gemini key|مفتاح جمناي", "محفوظ بتلفونك بس • اضغط للتغيير", look = Triple(R.drawable.ic_settings, "#4C2A9A", "#EDE4FF")) { geminiKey() }, lp(16))
        col.addView(text("يحتاج إنترنت. بالخطة المجانية ممكن كوكل تراجع المحادثات وتستخدمها لتحسين خدماتها، فلا تذكر معلومات خاصة. شروط كوكل: لعمر 18 وفوق.", 13f, DIM).apply { setLineSpacing(0f, 1.25f) }, lp(14))
    }

    private fun geminiKey() {
        screen("Gemini key|مفتاح جمناي", ::freeTalk)
        col.addView(card(text("شلون تجيب المفتاح؟ (مرة وحدة، ومجاني)", 17f, TEXT, true),
            text("1. اضغط الزر جوه وسجّل دخول بحساب كوكل.\n2. اضغط Create API key وانسخ المفتاح.\n3. ارجع هنا، الصقه واحفظه.\n\nلا تربط بطاقة دفع بالمشروع، وهيچ يبقى مجاني.", 15f, DIM).apply { setLineSpacing(0f, 1.35f) }), lp(12))
        col.addView(button("افتح صفحة المفتاح", "#E4E9F2", TEXT) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) } catch (_: ActivityNotFoundException) { Toast.makeText(this, "افتح بالمتصفح: aistudio.google.com/apikey", Toast.LENGTH_LONG).show() }
        }, lp(12))
        val field = EditText(this).apply {
            hint = if (liveKey().isEmpty()) "الصق المفتاح هنا" else "المفتاح محفوظ • الصق واحد جديد لتغييره"; textSize = 16f; textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO; background = shape("#FFFFFF"); setPadding(dp(14), dp(16), dp(14), dp(16))
        }
        col.addView(field, lp(14))
        val status = text("", 15f, DIM, true).apply { gravity = Gravity.CENTER }
        val here = col
        col.addView(button("احفظ وتأكد") { b ->
            val key = field.text.toString().trim()
            if (key.length < 20 || key.any { it.isWhitespace() }) { status.text = "هذا مو مفتاح كامل. انسخه كله من الصفحة."; status.setTextColor(Color.parseColor(BAD)); return@button }
            b.isEnabled = false; status.text = "دا أتأكد من المفتاح…"; status.setTextColor(Color.parseColor(DIM))
            Thread {
                val code = runCatching {
                    val c = java.net.URL("https://${LivePrompt.HOST}/v1beta/models?pageSize=1").openConnection() as java.net.HttpURLConnection
                    c.connectTimeout = 15_000; c.readTimeout = 15_000; c.setRequestProperty("x-goog-api-key", key)
                    try { c.responseCode } finally { c.disconnect() }
                }.getOrDefault(0)
                here.post {
                    b.isEnabled = true
                    if (code in 400..403) { status.text = "كوكل ما قبلت هذا المفتاح. انسخه مرة ثانية."; status.setTextColor(Color.parseColor(BAD)) }
                    else {
                        secret.edit().putString("key", key).remove("model").apply()
                        Toast.makeText(this, if (code == 200) "المفتاح شغّال ✓" else "انحفظ، بس ما كدرت أتأكد منه هسه", Toast.LENGTH_LONG).show()
                        if (here === col) freeTalk()
                    }
                }
            }.start()
        }, lp(12))
        col.addView(status, lp(10))
        if (liveKey().isNotEmpty()) col.addView(button("احذف المفتاح من التلفون", "#FEE2E2", BAD) { secret.edit().clear().apply(); freeTalk() }, lp(20))
    }

    private fun liveTalk() {
        val (ar, en, about) = LivePrompt.TOPICS[prefs.getInt("ftTopic", 0).coerceIn(LivePrompt.TOPICS.indices)]
        screen("$en|$ar", ::freeTalk, focus = true)
        val here = col
        col.addView(text("اضغط الكلمة لمعناها • ضغطة طويلة تترجم الجملة", 13f, DIM).apply { gravity = Gravity.CENTER }, lp(8))
        val status = text("", 16f, PRIMARY, true)
        var live: LiveTalk? = null; var ended = false; var counted = false
        var mySaid = 0; val mine = StringBuilder(); val his = StringBuilder()
        var myView: TextView? = null; var hisView: TextView? = null; var hisBox: LinearLayout? = null

        fun down() { scroll?.let { sc -> sc.post { sc.smoothScrollTo(0, here.height) } } }
        fun bubble(me: Boolean): Pair<LinearLayout, TextView> {
            val t = english("…", 19f, false).apply { gravity = Gravity.LEFT; typeface = Typeface.DEFAULT; setLineSpacing(0f, 1.4f) } // نفس خط نص المحادثات
            val box = card(english(if (me) "You" else "Gemini", 13f).apply { gravity = Gravity.LEFT; setTextColor(Color.parseColor(PRIMARY)) }, t).apply { background = shape(if (me) "#E4E9F2" else "#FFFFFF", 20) }
            here.addView(box, lp(8).apply { if (me) leftMargin = dp(28) else rightMargin = dp(28) }); down(); return box to t
        }
        /** اكتمل كلام جمناي: تصبح كلماته قابلة للضغط، ويتلون التصليح. */
        fun settle() {
            val box = hisBox ?: return; val t = his.toString().trim(); hisBox = null
            if (t.isEmpty()) return
            val v = tappable(t, 19f).apply { setOnLongClickListener { held = true; translateOnline(t); true } }
            Regex("(?i)you (?:can|could) say[:,]?\\s*(.+?[.!?])").find(t)?.groups?.get(1)?.range?.let { g ->
                (v.text as android.text.Spannable).setSpan(android.text.style.ForegroundColorSpan(Color.parseColor("#0F6B63")), g.first, g.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                (v.text as android.text.Spannable).setSpan(android.text.style.StyleSpan(Typeface.BOLD), g.first, g.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            box.removeViewAt(1); box.addView(v, LinearLayout.LayoutParams(-1, -2)); down()
        }
        fun count() {
            if (counted) return; counted = true
            mySaid += Plan.spoken(mine.toString()); mine.setLength(0)
            if (mySaid > 0) { log("read" to 1); markStreak() }
            if (mySaid >= 30) stampToday("speak") // تكفي خطوة «تحدّث عن نفسك» في يومك
        }
        val again = Round(R.drawable.ic_review, false, "ما فهمت") { live?.again() }
        lateinit var mic: Round
        mic = Round(R.drawable.ic_mic, true, "احچي") {
            when {
                ended -> liveTalk()
                mic.cap.text == "خلصت" -> live?.heard()
                live?.listen() == false -> Toast.makeText(this, "المايك مشغول بتطبيق ثاني", Toast.LENGTH_LONG).show()
            }
        }
        val end = Round(R.drawable.ic_check, false, "إنهاء") { freeTalk() }
        val orb = bottomPanel(status, listOf(end), listOf(again, mic))

        val ui = object : LiveTalk.Ui {
            override fun state(s: LiveTalk.State, note: String?) {
                status.text = note ?: when (s) {
                    LiveTalk.State.CONNECTING -> "دا أتصل بجمناي…"; LiveTalk.State.SPEAKING -> "جمناي يحچي… اضغط إذا تريد تقاطعه"
                    LiveTalk.State.READY -> "دورك: اضغط المايك واحچي"; LiveTalk.State.LISTENING -> "دا أسمعك… اضغط من تخلص"
                    LiveTalk.State.THINKING -> "لحظة…"; LiveTalk.State.ENDED -> "انتهت المحادثة"
                }
                orb.setActive(s == LiveTalk.State.SPEAKING || s == LiveTalk.State.LISTENING)
                if (s == LiveTalk.State.LISTENING) { settle(); mySaid += Plan.spoken(mine.toString()); mine.setLength(0); myView = bubble(true).second }
                when (s) { LiveTalk.State.LISTENING -> mic.show(R.drawable.ic_stop, "خلصت"); LiveTalk.State.ENDED -> mic.show(R.drawable.ic_mic, "ابدأ من جديد"); else -> mic.show(R.drawable.ic_mic, "احچي") }
                mic.enable(s != LiveTalk.State.CONNECTING && s != LiveTalk.State.THINKING); again.enable(s == LiveTalk.State.READY || s == LiveTalk.State.SPEAKING)
                if (s == LiveTalk.State.ENDED) { ended = true; settle(); count(); talkLive = null; keepAwake(false) }
            }
            override fun words(me: Boolean, text: String, fresh: Boolean) {
                if (me) { mine.append(text); (myView ?: bubble(true).second.also { myView = it }).text = mine.toString().trim() }
                else { if (fresh || hisBox == null) { settle(); his.setLength(0); bubble(false).let { hisBox = it.first; hisView = it.second } }; his.append(text); hisView?.text = his.toString().trim() }
                down()
            }
            override fun turnDone() { settle(); if (myView != null && mine.isBlank()) myView?.text = "(ما انسمع كلام واضح)" }
            override fun model(name: String) { secret.edit().putString("model", name).apply() }
        }
        val t = LiveTalk(liveKey(), LivePrompt.system(about, nextStory().level, prefs.getInt("ftFix", 0) == 0), (listOfNotNull(secret.getString("model", null)) + LivePrompt.MODELS).distinct(), ui)
        live = t; talkLive = t; keepAwake(true)
        // مغادرة الشاشة أو التطبيق تنهي الاتصال ولا يبقى المايك مفتوحًا
        leave = { if (!ended) { t.stop(); ui.state(LiveTalk.State.ENDED, null) } }
        t.start()
    }
}
