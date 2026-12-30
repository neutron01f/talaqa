package com.iqadam.english

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.ServerSocket
import java.time.LocalDate

/** الشاشات الجديدة تُفتح وتُصوَّر من الكود نفسه، والمحادثة الحرة تعمل مع خادم محلي يقلّد جمناي. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-ldrtl-w393dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("p", 0)
    private lateinit var a: MainActivity

    private var note: Any = ""
    private var n = 0 // عينات المايك الوهمي
    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(32))
    private fun until(what: String, seconds: Int = 15, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + seconds * 1000
        while (System.currentTimeMillis() < end) { idle(); if (ok()) return; Thread.sleep(30) }
        val threads = Thread.getAllStackTraces().filterKeys { it.name in listOf("live-read", "speaker", "mic") || it.name.startsWith("pool") || it.name == "gemini" }.map { (t, st) -> t.name + ":" + t.state + " " + st.take(9).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName + ":" + it.lineNumber } }
        throw AssertionError("لم يحدث: $what • $note • ${threads.joinToString(" || ")} • ${texts().take(12)}")
    }
    private fun View.all(): Sequence<View> = sequence { if (visibility == View.VISIBLE) { yield(this@all); if (this@all is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).all()) } }
    private fun texts() = a.window.decorView.all().filterIsInstance<TextView>().map { it.text.toString() }.toList()
    private fun has(s: String) = texts().any { s in it }
    private fun tap(label: String) {
        val hits = a.window.decorView.all().filter { (it is TextView && label in it.text) || it.contentDescription?.contains(label) == true }.toList()
        assertTrue("لم أجد «$label» • ${texts().take(60)}", hits.isNotEmpty())
        val v = hits.mapNotNull { h -> var v: View? = h; while (v != null && !v.hasOnClickListeners()) v = v.parent as? View; v }.lastOrNull()
        assertNotNull("«$label» لا يستجيب", v); v!!.performClick(); idle()
    }
    private fun call(name: String, vararg args: Any) { MainActivity::class.java.declaredMethods.first { it.name == name && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(a, *args); idle() }
    private fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
    private fun shot(name: String, scroll: Int = 0) {
        val dm = a.resources.displayMetrics; val decor = a.window.decorView
        repeat(40) { idle() } // حتى تستقر قطرة الشريط السفلي
        repeat(2) { idle(); decor.measure(exact(dm.widthPixels), exact(dm.heightPixels)); decor.layout(0, 0, dm.widthPixels, dm.heightPixels) }
        if (scroll > 0) decor.all().filterIsInstance<ScrollView>().forEach { it.scrollTo(0, scroll) }
        val b = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels, Bitmap.Config.ARGB_8888); decor.draw(Canvas(b))
        val dir = File(System.getProperty("shots.dir") ?: "build/screens").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Before fun open() {
        val today = LocalDate.now().toEpochDay(); val monday = Weekly.week(today).first
        prefs.edit().putInt("done", 6).putStringSet("days", (monday - 6..today).filter { it != monday - 3 }.map { "$it" }.toSet()).apply {
            putString("w_${monday - 5}", "sec=1500;new=21;sr=35;sw=15;read=5;r2=6;w2=4;r4=11;w4=9")
            (monday..today).forEachIndexed { i, d -> putString("w_$d", "sec=${listOf(1080, 1440, 1860, 1320, 720, 1620, 900)[i]};new=${5 + i};sr=${9 + i};sw=3;read=1;r2=2;w2=3;r4=5;w4=2;r5=4;w5=3;r8=8;w8=2") }
        }.commit()
        app.getSharedPreferences("gk", 0).edit().putString("key", "TEST-KEY-NOT-REAL-0000000000").commit()
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        // إطارات الشاشة تتبع ساعة الاختبار (32 مللي في كل انتظار) فلا تسرّعها الحركات؛ وكل مقطع صوتي يُحسب 3 ثوانٍ
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        org.robolectric.shadows.ShadowMediaPlayer.setMediaInfoProvider { org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(3000, 0) }
        // مايك وهمي بسرعة حقيقية: كلام متموّج ثانيتين وفيه وقفة
        org.robolectric.shadows.ShadowAudioRecord.setSourceProvider { object : org.robolectric.shadows.ShadowAudioRecord.AudioRecordSource {
            override fun readInByteArray(audioData: ByteArray, offsetInBytes: Int, sizeInBytes: Int, isBlocking: Boolean): Int {
                Thread.sleep(sizeInBytes / 32L)
                for (k in 0 until sizeInBytes / 2) { val t = n++ / 16000.0; val v = if (t % 1.6 < 1.0) (7000 * Math.sin(1200 * t) * (.6 + .4 * Math.sin(25 * t))).toInt() else 20; audioData[offsetInBytes + 2 * k] = v.toByte(); audioData[offsetInBytes + 2 * k + 1] = (v shr 8).toByte() }
                return sizeInBytes
            }
        } }
        a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); idle()
    }
    @After fun close() { runCatching { call("home") }; a.finish(); idle() }

    @Test fun libraryKeepsItsPlaceAndGainsThreeRows() {
        call("more"); assertTrue(has("Stories") && has("Talks") && has("Copy the sentence") && has("Hard sounds") && has("Free talk"))
        shot("1_library"); shot("1_library_end", 5000)
    }

    @Test fun hardSoundsListAndDrill() {
        call("more"); tap("Hard sounds"); shot("2_hard"); assertTrue(has("p / b"))
        tap("ابدأ التمرين"); assertTrue(has("Listen 1 / 8")); shot("2_hard_drill")
        call("drill", 2, 4, 3); assertTrue(has("5 / 8")); shot("2_hard_say")
        call("drill", 2, 8, 7); assertTrue(has("87%")); shot("2_hard_done")
    }

    @Test fun weeklyReportShowsBothWeeks() {
        call("settings"); shot("6_settings"); tap("Weekly report"); assertTrue(has("أيام تمرّنت") && has("دقائق التمرين")); shot("3_weekly"); shot("3_weekly_end", 5000)
        tap("الأسبوع اللي قبله"); assertTrue(has("21"))
    }

    @Test fun copyTheSentence() {
        call("more"); tap("Copy the sentence"); assertTrue(has("جمناي") && has("سجّل صوتك"))
        a.window.decorView.all().filterIsInstance<WaveView>().take(1).forEachIndexed { k, w -> w.bars = FloatArray(WaveView.COUNT) { i -> (.18f + .75f * Math.abs(Math.sin(i * (.53 + k * .11)) * Math.cos(i * .19 + k))).toFloat() } }
        tap("سجّل صوتك"); assertTrue(has("دا أسجّل")); Thread.sleep(2500); idle(); shot("4_shadow_rec"); tap("خلصت"); assertTrue(has("سجّل مرة ثانية") && !has("دا أسجّل")); shot("4_shadow")
        assertTrue("صف المتعلّم ظاهر", a.window.decorView.all().filterIsInstance<WaveView>().last().let { it.isShown && it.height > 20 && IntArray(2).also(it::getLocationInWindow)[1] < 1300 })
        assertTrue("" + texts(), texts().any { it.startsWith("أنت • ") }); tap("قارن الاثنين"); tap("التالي"); assertTrue(has("Sentence 2 / 8"))
    }

    @Test fun storyAndKeyPagesOpen() {
        call("more"); tap("Free talk"); shot("5_free"); assertTrue(has("ابدأ المحادثة")); tap("Gemini key"); shot("5_key"); assertTrue(has("احفظ وتأكد"))
        call("home"); shot("0_today")
        val st = Library.stories(app.assets.open("stories.txt").bufferedReader().readText()).sortedBy { it.level }.first(); call("story", st); shot("0_story")
        val tk = Library.talks(app.assets.open("talks.txt").bufferedReader().readText()).first(); call("talk", tk); shot("0_talk")
    }

    /** المسار كله: إعداد ← جاهز ← تحية بصوت ونص ← المتعلّم يتكلم ← تصليح ← إغلاق من الخادم. */
    @Test fun freeTalkWorksWithAGeminiLikeServer() {
        val got = java.util.Collections.synchronizedList(ArrayList<String>()); val server = ServerSocket(0); val audio = java.util.Base64.getEncoder().encodeToString(ByteArray(4800)); note = got
        Thread { runCatching { server.accept().use { s ->
            val i = DataInputStream(s.getInputStream()); val o = s.getOutputStream(); var key = ""
            while (true) { @Suppress("DEPRECATION") val l = i.readLine(); if (l.isNullOrEmpty()) break; if (l.startsWith("Sec-WebSocket-Key: ")) key = l.substring(19) }
            o.write("HTTP/1.1 101 Switching Protocols\r\nSec-WebSocket-Accept: ${LiveSocket.acceptFor(key)}\r\n\r\n".toByteArray())
            fun send(t: String) { val d = t.toByteArray(); o.write(0x82); if (d.size < 126) o.write(d.size) else { o.write(126); o.write(d.size shr 8); o.write(d.size and 255) }; o.write(d); o.flush() }
            fun read(): String {
                i.readUnsignedByte(); val n = when (val l = i.readUnsignedByte() and 127) { 126 -> i.readUnsignedShort(); 127 -> i.readLong().toInt(); else -> l }
                val m = ByteArray(4).also { i.readFully(it) }; val d = ByteArray(n).also { i.readFully(it) }; for (k in d.indices) d[k] = (d[k].toInt() xor m[k and 3].toInt()).toByte(); return String(d)
            }
            fun reply(t: String) { send("""{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$audio"}}]}}}"""); send("""{"serverContent":{"outputTranscription":{"text":"$t"}}}"""); send("""{"serverContent":{"turnComplete":true}}""") }
            got.add(read()); send("""{"setupComplete":{}}"""); got.add(read()); reply("Hi! How was your day today?")
            while (true) { val m = read(); got.add(m); if ("activityEnd" in m) break }
            send("""{"serverContent":{"inputTranscription":{"text":"I go to the work and I was tired."}}}"""); reply("You can say: I went to work and I was tired. Why were you tired?")
            while (true) { val m = read(); got.add(m); if ("clientContent" in m) break }
            o.write(byteArrayOf(0x88.toByte(), 2, 3, 241.toByte())); o.flush(); Thread.sleep(500)
        } }.onFailure { got.add("server: $it") } }.apply { name = "gemini" }.start()
        val real = LiveTalk.connector; LiveTalk.connector = { path, on -> assertTrue("TEST-KEY" in path); LiveSocket("127.0.0.1", path, server.localPort, tls = false, on = on) }
        try {
            call("more"); tap("Free talk"); tap("ابدأ المحادثة")
            until("التحية") { has("How was your day") }; until("دور المتعلّم") { has("دورك") }; shot("5_live_ready")
            tap("احچي"); until("التسجيل") { has("دا أسمعك") }; Thread.sleep(300); tap("خلصت")
            until("التصليح") { has("I went to work") }; until("الدور الثاني") { has("دورك") }; assertTrue(has("I go to the work")); shot("5_live")
            tap("ما فهمت"); until("الإغلاق") { has("ابدأ من جديد") }; shot("5_live_end")
        } finally { LiveTalk.connector = real; server.close() }
        val setup = org.json.JSONObject(got[0]).getJSONObject("setup")
        assertEquals("models/gemini-4-live", setup.getString("model")); assertTrue(setup.getJSONObject("realtimeInputConfig").getJSONObject("automaticActivityDetection").getBoolean("disabled"))
        assertTrue("clientContent" in got[1]); assertTrue(got.any { "activityStart" in it } && got.any { "audio/pcm;rate=16000" in it })
        assertTrue("" + got.filter { it.startsWith("server") }, got.none { it.startsWith("server") })
    }

    /** GitHub وهمي يعلن نسخة 93: بطاقة في الرئيسية، ثم تنزيل، ثم السماح، ثم التثبيت؛ والباركود من الرابط نفسه. */
    @Test fun updatingAndSharing() {
        val file = ByteArray(400_000) { (it % 251).toByte() }; val gate = java.util.concurrent.Semaphore(0)
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(file).joinToString("") { "%02x".format(it) }
        val url = "https://github.com/neutron01f/talaqa/releases/download/v93/English-93.0.apk"
        var json = """{"tag_name":"v93","body":"زر التحديث صار داخل التطبيق\nأصوات جديدة","assets":[{"name":"English-93.0.apk","state":"uploaded","size":264000000,"digest":"sha256:$sha","browser_download_url":"$url"}]}"""
        app.getSharedPreferences("upd", 0).edit().clear().commit(); Updates.clean(app, null); Updates.verify = { _, _ -> null }
        try {
            a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); idle()
            assertTrue("لا بطاقة قبل السؤال", !has("New version")); call("settings"); assertTrue(has("Update the app") && has("Share the app")); shot("8_settings")
            tap("Update the app"); shot("8_update_none")
            Updates.open = { _, _ -> throw java.io.IOException() }; tap("شوف إذا أكو"); until("رسالة الاتصال") { has("ما اكو اتصال") }
            Updates.open = { u, from -> if (u.startsWith("https://api")) Updates.Conn(200, -1, json.byteInputStream()) else Updates.Conn(200, file.size.toLong(), object : java.io.InputStream() {
                var at = 0; override fun read() = -1
                override fun read(b: ByteArray, off: Int, len: Int): Int { if (at == file.size) return -1; if (at in 190_000..260_000) gate.acquire(); val n = minOf(len, file.size - at); file.copyInto(b, off, at, at + n); at += n; return n }
            }) }
            tap("شوف إذا أكو"); until("النسخة الجديدة") { has("النسخة 93 جاهزة") }; assertTrue(has("أصوات جديدة")); shot("8_update_found")
            call("home"); assertTrue(has("New version 93")); shot("8_home_banner"); tap("New version 93"); assertTrue(has("نزّل التحديث"))
            shadowOf(app.packageManager).setCanRequestPackageInstalls(false)
            tap("نزّل التحديث"); until("التنزيل") { has("نزل 0 من 0 ميغا") && has("إيقاف") }
            run { // أرقام ملف حقيقي للصورة فقط
                val f = { n: String -> Updates::class.java.getDeclaredField(n).apply { isAccessible = true } }
                val old = f("got").getLong(null) to f("total").getLong(null)
                f("got").setLong(null, 121_000_000); f("total").setLong(null, 264_000_000); Updates.onChange!!(); assertTrue(has("نزل 121 من 264 ميغا")); shot("8_update_progress"); f("got").setLong(null, old.first); f("total").setLong(null, old.second)
            }; gate.release(10)
            until("السماح") { has("افتح صفحة السماح") }; shot("8_update_allow"); tap("افتح صفحة السماح")
            assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, shadowOf(a).nextStartedActivity.action)
            shadowOf(app.packageManager).setCanRequestPackageInstalls(true); Updates.onChange!!(); idle(); assertTrue(has("ثبّت التحديث")); shot("8_update_install")
            val got = java.util.concurrent.atomic.AtomicInteger(-1); app.packageManager.packageInstaller.registerSessionCallback(object : android.content.pm.PackageInstaller.SessionCallback() {
                override fun onCreated(id: Int) { got.set(id) }; override fun onBadgingChanged(id: Int) {}; override fun onActiveChanged(id: Int, on: Boolean) {}; override fun onProgressChanged(id: Int, p: Float) {}; override fun onFinished(id: Int, ok: Boolean) {}
            }, android.os.Handler(Looper.getMainLooper()))
            tap("ثبّت التحديث"); until("جلسة التثبيت") { got.get() >= 0 && Updates.now == Updates.Now.IDLE }; assertTrue("${Updates.error}", Updates.error == null)
            // أندرويد يطلب موافقة المستخدم: المستقبل يفتح نافذته
            UpdateReceiver().onReceive(app, android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(android.content.Intent.EXTRA_INTENT, android.content.Intent("ask.user")))
            assertTrue("نافذة التثبيت", generateSequence { shadowOf(app).nextStartedActivity }.any { it.action == "ask.user" })
            call("settings"); assertTrue(has("أكو نسخة جديدة: 93")); tap("Share the app"); assertTrue(has(url)); shot("8_share")
            autoUpdate = true; json = json.replace("93", "94"); call("settings"); tap("Share the app"); until("رابط النسخة الأحدث") { has(url.replace("93", "94")) }; json = json.replace("94", "93"); call("settings"); tap("Share the app"); until("الرابط") { has(url) }
            tap("انسخ الرابط"); assertTrue(has("انتسخ")); assertEquals(url, app.getSystemService(android.content.ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString())
            tap("أرسل الرابط"); val sent = generateSequence { shadowOf(a).nextStartedActivity }.first { it.action == android.content.Intent.ACTION_CHOOSER }.getParcelableExtra(android.content.Intent.EXTRA_INTENT, android.content.Intent::class.java)!!
            assertTrue(sent.getStringExtra(android.content.Intent.EXTRA_TEXT)!!.endsWith(url))
        } finally { autoUpdate = false; gate.release(10); Updates.open = Updates::http; Updates.verify = Updates::inspect; Updates.clean(app, null); Updates.onChange = null; app.getSharedPreferences("upd", 0).edit().clear().commit() }
    }

    @Test fun listeningGoesOnWithTheScreenOff() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup(); a = c.get(); idle()
        val st = Library.stories(app.assets.open("stories.txt").bufferedReader().readText()).sortedBy { it.level }.first(); call("story", st)
        @Suppress("UNCHECKED_CAST") (MainActivity::class.java.getDeclaredField("dockPlay").apply { isAccessible = true }.get(a) as () -> Unit)(); idle()
        val why = runCatching { val mp = android.media.MediaPlayer(); mp.setAudioAttributes(android.media.AudioAttributes.Builder().build()); app.assets.openFd("voice/v_000.m4a").use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }; mp.prepare(); mp.playbackParams = android.media.PlaybackParams().setSpeed(.9f); mp.start(); mp.currentPosition }
        assertTrue("القراءة بدأت: $why ${why.exceptionOrNull()?.stackTrace?.take(6)}", MainActivity::class.java.getDeclaredField("playingSeq").apply { isAccessible = true }.getBoolean(a))
        c.pause(); assertEquals(ListenService::class.java.name, shadowOf(app).nextStartedService?.component?.className); assertNotNull(ListenService.host)
        val service = Robolectric.buildService(ListenService::class.java).create().startCommand(0, 1)
        c.stop(); idle(); val h = ListenService.host!!
        assertTrue("القراءة مستمرة", h.playing); assertTrue(h.total > 10_000); assertTrue(st.title in h.title); shotNotification()
        h.move(1); assertTrue("الجملة 2" in h.line); h.toggle(); assertTrue(!h.playing); h.toggle(); assertTrue(h.playing); assertTrue("الجملة 2" in h.line)
        c.restart().start().resume(); idle(); assertTrue(ListenService.host == null); service.destroy()
        prefs.edit().putBoolean("bg", false).commit(); c.pause(); assertTrue(ListenService.host == null); c.stop(); idle()
        assertTrue("تتوقف حين يطفئ الإعداد", !MainActivity::class.java.getDeclaredField("playingSeq").apply { isAccessible = true }.getBoolean(a))
    }
    private fun shotNotification() {
        val n = shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).getNotification(7)
        // إشعار الخدمة يُعرض عبر startForeground؛ والتحديث عبر notify
        assertNotNull(n); assertEquals(3, n.actions.size)
    }
}
