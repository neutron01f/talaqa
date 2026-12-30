import io
J='F:/school/english_app/app/src/main/java/com/iqadam/english/'
def patch(f,reps):
    s=io.open(J+f,encoding='utf8',newline='').read(); crlf='\r\n' in s; s=s.replace('\r\n','\n')
    for i,(a,b,n) in enumerate(reps):
        c=s.count(a)
        if c!=n: raise SystemExit(f'{f} #{i}: found {c}, wanted {n}: {a[:80]}')
        s=s.replace(a,b)
    io.open(J+f,'w',encoding='utf8',newline='').write(s.replace('\n','\r\n') if crlf else s); print('ok',f,len(reps))

patch('Library.kt',[
 ("val cells = text.split(\", \").map { voiceKey(it) }\n",
  "val cells = text.split(\", \").map { voiceKey(it) }.filter { it.isNotEmpty() } // خلية فيها سهم أو شرطة لا تُنطق\n",1),
 ("if (cells.size > 1 && cells.all { it in voice }) return cells","if (cells.isNotEmpty() && cells.all { it in voice }) return cells",1),
 ("fun plain(t: String) { if (t.any { it.isLetterOrDigit() }) out.add(t.trim()) }",
  "fun plain(t: String) { if (voiceKey(t).isNotEmpty()) out.add(t.trim()) } // رقم السطر «1.» وحده لا يُنطق",1),
])
patch('Words.kt',[
 ("""    private val DIGITS = mapOf("one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5", "six" to "6",
        "seven" to "7", "eight" to "8", "nine" to "9", "ten" to "10", "twenty" to "20", "hundred" to "100")

    /** هل ما سمعه الهاتف هو الكلمة؟ (قد يكتب الأرقام أرقامًا). */
    fun said(word: String, heard: List<String>) =
        heard.any { norm(it) == norm(word) || norm(it) == DIGITS[norm(word)] }
""","""    /** هل ما سمعه الهاتف هو الكلمة؟ (قد يكتب الأرقام أرقامًا، أي رقم كان). */
    fun said(word: String, heard: List<String>) =
        heard.any { norm(it) == norm(word) || (it.any { c -> c.isDigit() } && Course.tokens(it) == Course.tokens(word)) }

    /** إملاء كلمة مسموعة وحدها: يُقبل ما يُلفظ مثلها تمامًا. */
    fun written(word: String, typed: String): Boolean {
        val w = norm(word); val t = norm(typed)
        return t.isNotEmpty() && (t == w || SAME_SOUND.any { w in it && t in it })
    }
""",1)])
patch('Course.kt',[("    private fun tokens(s: String) =","    fun tokens(s: String) =",1)])
patch('Reminder.kt',[
 ("if (c.getSharedPreferences(\"p\", Context.MODE_PRIVATE).getLong(\"lastDone\", 0) >= LocalDate.now().toEpochDay()) return",
  "// «day» يوم آخر تمرين من أي نوع: من تمرّن اليوم لا يُذكَّر\n        val p = c.getSharedPreferences(\"p\", Context.MODE_PRIVATE)\n        if (maxOf(p.getLong(\"lastDone\", 0), p.getLong(\"day\", 0)) >= LocalDate.now().toEpochDay()) return",1)])
patch('ClipPlayer.kt',[
 ("    private val main = Handler(Looper.getMainLooper())\n",
  """    private val main = Handler(Looper.getMainLooper())
    /** يخفت صوت التطبيقات الأخرى أثناء القراءة، وتتوقف القراءة حين تأتي مكالمة أو يبدأ صوت آخر. */
    private val audio = ctx.getSystemService(android.media.AudioManager::class.java)
    private val attrs = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()
    var onLost: (() -> Unit)? = null
    private val focus = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener({ c -> if (c == android.media.AudioManager.AUDIOFOCUS_LOSS || c == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onLost?.invoke() }, main).build()
    private var focused = false
    private val dropFocus = Runnable { if (focused && !isSpeaking) { focused = false; audio.abandonAudioFocusRequest(focus) } }
""",1),
 ("        isSpeaking = true\n        curCount","        main.removeCallbacks(dropFocus)\n        if (!focused) focused = audio.requestAudioFocus(focus) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED\n        isSpeaking = true\n        curCount",1),
 ("private set(v) { if (field != v) { field = v; onState?.invoke(v) } }",
  "private set(v) { if (field != v) { field = v; if (!v) { main.removeCallbacks(dropFocus); main.postDelayed(dropFocus, 1500) }; onState?.invoke(v) } }",1),
 ("    fun release() = stop()\n","    fun release() { stop(); main.removeCallbacks(dropFocus); dropFocus.run() }\n",1),
 ("        val mp = MediaPlayer()\n        try {\n","        val mp = MediaPlayer()\n        try {\n            mp.setAudioAttributes(attrs)\n",1),
])
