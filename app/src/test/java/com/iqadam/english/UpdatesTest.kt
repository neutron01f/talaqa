package com.iqadam.english

import android.graphics.Bitmap
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UpdatesTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val file = ByteArray(300_000) { (it * 31 % 251).toByte() }
    private fun sha(b: ByteArray) = java.security.MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private val url = "https://github.com/neutron01f/talaqa/releases/download/v93/English-93.0.apk"
    private val store = "https://release-assets.githubusercontent.com/x"
    private fun rel(sha: String = sha(file)) = Release("v93", "", url, file.size.toLong(), sha)

    @Before fun clean() { app.getSharedPreferences("upd", 0).edit().clear().commit(); Updates.clean(app, null); Updates.verify = { _, _ -> null } }
    @After fun back() { Updates.open = Updates::http; Updates.verify = Updates::inspect; Updates.clean(app, null) }

    @Test fun versionsAreComparedAsNumbers() {
        assertTrue(Updates.newer("v92", "91.0")); assertTrue(Updates.newer("v100", "92.0")); assertTrue(Updates.newer("92.1", "92.0"))
        assertFalse(Updates.newer("v92", "92.0")); assertFalse(Updates.newer("v91", "92.0")); assertFalse(Updates.newer("v9.9", "92.0")); assertFalse(Updates.newer("latest", "92.0"))
        assertEquals("93", rel().number)
    }

    @Test fun readsGitHubsAnswer() {
        fun json(assets: String) = """{"tag_name":"v93","body":null,"assets":[$assets]}"""
        val good = """{"name":"English-93.0.apk","state":"uploaded","size":300000,"digest":"sha256:AB12","browser_download_url":"$url"}"""
        val r = Updates.parse(json("""{"name":"notes.txt","size":1,"browser_download_url":"$url"},$good"""))!!
        assertEquals(listOf("v93", url, "ab12", "", 300000L), listOf(r.tag, r.url, r.sha, r.notes, r.size))
        assertNull(Updates.parse(json(""))); assertNull(Updates.parse(json(good.replace("uploaded", "starter")))); assertNull(Updates.parse(json(good.replace("github.com", "github.com.evil.org"))))
        assertEquals("", Updates.parse(json(good.replace("\"sha256:AB12\"", "null")))!!.sha)
        for (bad in listOf("http://github.com/a", "https://github.com@evil.org/a", "https://evilgithubusercontent.com/a", "file:///a")) assertFalse(bad, Updates.allowed(bad))
    }

    /** ينقطع بعد [cut] بايت ثم يُطلب الباقي فقط. */
    @Test fun aCutDownloadContinues() {
        val asked = ArrayList<Long>(); var cut = 120_000
        Updates.open = { u, from ->
            if (u == url) Updates.Conn(302, 0, null, store)
            else { asked.add(from); val rest = file.copyOfRange(from.toInt(), file.size)
                Updates.Conn(if (from > 0) 206 else 200, rest.size.toLong(), object : InputStream() {
                    var at = 0
                    override fun read() = throw IOException()
                    override fun read(b: ByteArray, off: Int, len: Int): Int { if (at >= rest.size) return -1; if (at >= cut) throw IOException("cut"); val n = minOf(len, 50_000, rest.size - at); rest.copyInto(b, off, at, at + n); at += n; return n }
                }) }
        }
        assertThrows(IOException::class.java) { Updates.fetch(app, rel()) }
        val left = Updates.partial(app, rel()); assertTrue("$left", left >= cut && left < file.size); assertNull(Updates.ready(app, rel()))
        cut = Int.MAX_VALUE; val f = Updates.fetch(app, rel())
        assertEquals(listOf(0L, left), asked); assertArrayEquals(file, f.readBytes()); assertEquals(f, Updates.ready(app, rel()))
        Updates.fetch(app, rel()); assertEquals("لا يُنزَّل مرتين", 2, asked.size)
        Updates.clean(app, null); assertNull(Updates.ready(app, rel()))
    }

    @Test fun aWrongFileIsThrownAway() {
        Updates.open = { _, _ -> Updates.Conn(200, file.size.toLong(), file.inputStream()) }
        assertThrows(Updates.Fail::class.java) { Updates.fetch(app, rel("00")) }; assertEquals(0L, Updates.partial(app, rel()))
        Updates.verify = Updates::inspect // بايتات عشوائية ليست تطبيقًا
        assertThrows(Updates.Fail::class.java) { Updates.fetch(app, rel()) }; assertNull(Updates.ready(app, rel()))
        Updates.open = { _, _ -> Updates.Conn(302, 0, null, "https://example.com/a.apk") }
        assertThrows(Updates.Fail::class.java) { Updates.fetch(app, rel()) }
    }

    @Test fun barcodes() {
        val dir = File(System.getProperty("shots.dir") ?: "build/screens", "qr").apply { mkdirs() }
        val base = "https://github.com/neutron01f/talaqa/releases/"
        val texts = listOf("talaqa", "https://a.co/12345", base + "latest", url.replace("93", "92")) + listOf(100, 120, 150, 178, 210).map { n -> (base + "download/" + "abcXYZ-0123456789".repeat(20)).take(n) }
        texts.forEachIndexed { i, t ->
            assertEquals("إصدار ${i + 1}", 0, (Qr.encode(t)!!.size - 17) % 4)
            File(dir, "$i.txt").writeText(t); File(dir, "$i.png").outputStream().use { Qr.bitmap(t, 0xFF14305C.toInt(), 6)!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertNull(Qr.encode("x".repeat(214)))
    }

    /** يُشغَّل بطلب فقط (LIVE_NET): GitHub الحقيقي، ونقارن أول الملف بالنسخة التي على الحاسبة. */
    @Test fun realGitHub() {
        assumeTrue(System.getenv("LIVE_NET") != null)
        val r = Updates.ask(app)!!; println("LIVE ${r.tag} ${r.size} ${r.sha} ${r.url}")
        assertEquals(r.url, Updates.link(app)); assertNotNull(Updates.known(app))
        var budget = 3_000_000L; val froms = ArrayList<Long>()
        Updates.open = { u, from -> val c = Updates.http(u, from); if (c.body == null) c else { froms.add(from); val s = c.body!!
            Updates.Conn(c.code, c.length, object : InputStream() { var n = 0L; override fun read() = s.read()
                override fun read(b: ByteArray, o: Int, l: Int): Int { if (n > budget) throw IOException("cut"); return s.read(b, o, l).also { n += it } } }, null, c.close) } }
        repeat(2) { assertThrows(IOException::class.java) { Updates.fetch(app, r) } }
        assertEquals(0L, froms[0]); assertTrue("$froms", froms[1] >= budget)
        val got = File(app.noBackupFilesDir, "update/${r.tag}.part"); assertTrue(got.length() > 2 * budget)
        val mine = File(System.getenv("LIVE_NET")!!).inputStream().use { it.readNBytes(got.length().toInt()) }
        assertArrayEquals("الجزآن مطابقان للملف الأصلي", mine, got.readBytes()); println("LIVE same ${got.length()} bytes, second part from ${froms[1]}")
    }
}
