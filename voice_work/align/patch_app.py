import io
base='F:/school/english_app/app/src/main/java/com/iqadam/english/'
def patch(name,pairs):
    p=base+name; s=io.open(p,encoding='utf8',newline='').read()
    nl='\r\n' if '\r\n' in s else '\n'; s=s.replace('\r\n','\n')
    for a,b in pairs:
        assert s.count(a)==1,(name,s.count(a),a[:80]); s=s.replace(a,b)
    io.open(p,'w',encoding='utf8',newline='').write(s.replace('\n',nl))

patch('ClipPlayer.kt',[
('class ClipPlayer(private val ctx: Context, private val voice: () -> Map<String, String>, private val onDone: (String) -> Unit) {',
 'class ClipPlayer(private val ctx: Context, private val voice: () -> Map<String, String>, private val timings: () -> Map<String, Karaoke.Clip>, private val onDone: (String) -> Unit) {'),
('''    private fun measure(part: String): Long = runCatching {
        val r''','''    private fun measure(part: String): Long = runCatching {
        // مدد مقاطع جمناي محسوبة مسبقًا، فلا تأخير قبل بدء الصوت
        if (part.startsWith("§")) voice()[part.substring(1)]?.let { timings()[it] }?.let { return@runCatching it.duration }
        val r'''),
('''    var isSpeaking = false''','''    private var queue = emptyList<String>()
    /** الأجزاء الجاري تشغيلها، ورقم الجزء الحالي وموضعه بالميلي ثانية. */
    fun position(): Triple<List<String>, Int, Int>? {
        val mp = player ?: return null
        return runCatching { if (mp.isPlaying) Triple(queue, curIndex, mp.currentPosition) else null }.getOrNull()
    }

    var isSpeaking = false'''),
('        curCount = parts.size; curIndex = 0\n','        curCount = parts.size; curIndex = 0; queue = parts\n'),
])

patch('MainActivity.kt',[
('private val player by lazy { ClipPlayer(this, { voice }, {','private val player by lazy { ClipPlayer(this, { voice }, { timings }, {'),
('    /** تسجيلات جمناي المتحقق منها: مفتاح الجملة ثم اسم ملفها. */\n','''    /** مدة كل تسجيل وبداية كل كلمة فيه (محسوبة من الصوت نفسه). */
    private val timings: Map<String, Karaoke.Clip> by lazy { Karaoke.parse(assets.open("timings.tsv").bufferedReader().readText()) }

    /** تسجيلات جمناي المتحقق منها: مفتاح الجملة ثم اسم ملفها. */
'''),
])
s=io.open(base+'MainActivity.kt',encoding='utf8',newline='').read()
nl='\r\n' if '\r\n' in s else '\n'; s=s.replace('\r\n','\n')
a=s.index('                    val body = tv.text as? android.text.Spannable\n                    if (body != null && body.isNotEmpty() && player.isSpeaking) {')
b=s.index('                    tv.postDelayed(this, 50)\n',a)
new='''                    val body = tv.text as? android.text.Spannable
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
'''
s=s[:a]+new+s[b:]
s=s.replace('                    tv.postDelayed(this, 50)\n                } }\n                tv.postDelayed(tick, 120)','                    tv.postDelayed(this, 30)\n                } }\n                tv.post(tick)')
io.open(base+'MainActivity.kt','w',encoding='utf8',newline='').write(s.replace('\n',nl))
print('ok')
