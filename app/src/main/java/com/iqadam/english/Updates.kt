package com.iqadam.english

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import org.json.JSONObject

/** نسخة منشورة في صفحة الإصدارات. */
class Release(val tag: String, val notes: String, val url: String, val size: Long, val sha: String) {
    /** الرقم كما يُعرض: v92.0 تصير 92. */
    val number get() = tag.trimStart('v', 'V').removeSuffix(".0")
    val mb get() = size / 1_000_000
}

/**
 * التحديث من داخل التطبيق: يسأل GitHub عن آخر إصدار، ينزّله (ويكمل من حيث انقطع)، يفحصه، ثم يسلّمه لأندرويد.
 * لا يُرسل شيء عن المستخدم، ولا يبدأ تنزيل أو تثبيت إلا بلمسة منه.
 */
object Updates {
    const val PAGE = "https://github.com/neutron01f/talaqa/releases/latest"
    private const val API = "https://api.github.com/repos/neutron01f/talaqa/releases/latest"
    private const val MAX = 900L * 1024 * 1024
    private const val EVERY = 6 * 3600_000L

    class Fail(message: String) : Exception(message)
    private class Stopped : Exception()
    enum class Now { IDLE, CHECKING, DOWNLOADING, PREPARING }

    // ----- الحالة: تبقى حتى لو خرج المستخدم من الشاشة ورجع -----
    @Volatile var now = Now.IDLE; private set
    @Volatile var got = 0L; private set
    @Volatile var total = 0L; private set
    @Volatile var error: String? = null; private set
    @Volatile private var stop = false
    /** تُستدعى على خيط الواجهة كلما تغيّرت الحالة. */
    var onChange: (() -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())
    private fun tell() { main.post { onChange?.invoke() } }

    private fun sp(c: Context) = c.getSharedPreferences("upd", Context.MODE_PRIVATE)
    fun mine(c: Context): String = c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"
    /** آخر إصدار عرفناه من GitHub، حتى بلا إنترنت. */
    fun known(c: Context): Release? = sp(c).getString("last", null)?.let { runCatching { parse(it) }.getOrNull() }
    /** الإصدار المعروف إن كان أحدث من المثبّت. */
    fun fresh(c: Context): Release? = known(c)?.takeIf { newer(it.tag, mine(c)) }
    /** رابط التنزيل المباشر، أو صفحة الإصدارات قبل أول اتصال. */
    fun link(c: Context) = known(c)?.url ?: PAGE

    private fun parts(v: String) = Regex("\\d+(\\.\\d+)*").find(v)?.value?.split('.')?.map { it.toIntOrNull() ?: 0 } ?: emptyList()
    fun newer(tag: String, than: String): Boolean {
        val a = parts(tag); val b = parts(than)
        for (i in 0 until maxOf(a.size, b.size)) { val d = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0); if (d != 0) return d > 0 }
        return false
    }
    /** null: الإصدار بلا ملف تطبيق. */
    fun parse(json: String): Release? {
        val o = JSONObject(json); val files = o.getJSONArray("assets")
        val f = (0 until files.length()).map { files.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk", true) && it.optString("state", "uploaded") == "uploaded" } ?: return null
        val url = f.getString("browser_download_url"); if (!allowed(url)) return null
        val sha = if (f.isNull("digest")) "" else f.optString("digest").removePrefix("sha256:").lowercase()
        return Release(o.getString("tag_name"), if (o.isNull("body")) "" else o.optString("body").trim(), url, f.optLong("size"), sha)
    }

    // ----- الاتصال -----
    class Conn(val code: Int, val length: Long, val body: InputStream?, val location: String? = null, val close: () -> Unit = {})
    /** (العنوان، من أي بايت). تُستبدل في الاختبارات. */
    @Volatile var open: (String, Long) -> Conn = ::http
    fun http(url: String, from: Long): Conn {
        val cn = java.net.URL(url).openConnection() as HttpURLConnection
        cn.connectTimeout = 15_000; cn.readTimeout = 30_000; cn.instanceFollowRedirects = false
        cn.setRequestProperty("User-Agent", "talaqa-app"); cn.setRequestProperty("Accept-Encoding", "identity")
        if (from > 0) cn.setRequestProperty("Range", "bytes=$from-")
        val code = try { cn.responseCode } catch (e: IOException) { cn.disconnect(); throw e }
        return Conn(code, cn.contentLengthLong, if (code in 200..299) cn.inputStream else null, cn.getHeaderField("Location")) { cn.disconnect() }
    }
    /** GitHub يحوّل التنزيل إلى خادم ملفاته، ولا يُتبع تحويل إلى غيرهما. */
    fun allowed(url: String): Boolean { val u = Uri.parse(url); val h = u.host ?: return false; return u.scheme == "https" && u.userInfo == null && (h == "github.com" || h == "api.github.com" || h.endsWith(".githubusercontent.com")) }
    private fun follow(url: String, from: Long): Conn {
        var u = url
        repeat(6) {
            if (!allowed(u)) throw Fail("رابط التنزيل مو من GitHub")
            val r = open(u, from); if (r.code !in 300..399) return r
            r.close(); u = r.location ?: throw IOException()
        }
        throw IOException()
    }

    // ----- هل توجد نسخة جديدة؟ -----
    fun ask(c: Context): Release? {
        val r = follow(API, 0)
        try {
            if (r.code == 403 || r.code == 429) throw Fail("GitHub مشغول هسه، جرّب بعد ساعة")
            if (r.code != 200) throw IOException()
            val json = r.body!!.bufferedReader().readText()
            val rel = parse(json) ?: throw Fail("النسخة الجديدة بعدها ما كاملة الرفع")
            sp(c).edit().putString("last", json).putLong("at", System.currentTimeMillis()).apply()
            return rel
        } finally { r.close() }
    }
    /** [quiet]: بلا رسالة خطأ. وبلا [force]: كل ست ساعات على الأكثر. */
    fun check(c: Context, quiet: Boolean, force: Boolean = !quiet, then: () -> Unit = {}) {
        val app = c.applicationContext
        if (now != Now.IDLE || !force && System.currentTimeMillis() - sp(app).getLong("at", 0) in 0 until EVERY) return
        now = Now.CHECKING; error = null; tell()
        Thread({
            val why = try { ask(app); null } catch (e: Fail) { e.message } catch (_: IOException) { "ما اكو اتصال. افتح الإنترنت وجرّب" } catch (_: Exception) { "ما كدرت أقرأ جواب GitHub" }
            if (!quiet) error = why
            now = Now.IDLE; main.post { then() }; tell()
        }, "update").start()
    }

    // ----- الملف -----
    private fun dir(c: Context) = File(c.noBackupFilesDir, "update")
    private fun name(r: Release) = r.tag.replace(Regex("[^\\w.]"), "_")
    /** نزلت كاملة وفُحصت. */
    fun ready(c: Context, r: Release): File? = File(dir(c), "${name(r)}.apk").takeIf { it.exists() }
    /** ما نزل منها قبل الانقطاع. */
    fun partial(c: Context, r: Release) = File(dir(c), "${name(r)}.part").length()
    /** بعد التحديث، أو حين يصدر أحدث منها. */
    fun clean(c: Context, keep: Release? = fresh(c)) { dir(c).listFiles()?.filter { keep == null || !it.name.startsWith(name(keep) + ".") }?.forEach { it.delete() } }

    fun fetch(c: Context, v: Release): File {
        ready(c, v)?.let { return it }
        clean(c, v); val part = File(dir(c).apply { mkdirs() }, "${name(v)}.part")
        if (v.size <= 0 || part.length() != v.size) pull(c, v, part)
        now = Now.PREPARING; tell()
        if (v.sha.isNotEmpty() && sha(part) != v.sha) { part.delete(); throw Fail("الملف نزل ناقص أو خربان. نزّله من جديد") }
        verify(c, part)?.let { part.delete(); throw Fail(it) }
        return File(dir(c), "${name(v)}.apk").also { if (!part.renameTo(it)) throw IOException() }
    }
    private fun pull(c: Context, v: Release, part: File) {
        var from = part.length(); var r = follow(v.url, from)
        // الملف رُفع من جديد بحجم آخر، أو نزل كله من قبل
        if (r.code == 416) { r.close(); part.delete(); from = 0; r = follow(v.url, 0) }
        try {
            if (r.code == 404) throw Fail("ملف النسخة مو موجود على GitHub")
            if (r.code != 200 && r.code != 206) throw IOException()
            if (r.code == 200) from = 0
            val all = if (r.length > 0) from + r.length else v.size
            if (all > MAX) throw Fail("حجم الملف مو معقول")
            // نسخة هنا، ونسخة يصنعها أندرويد أثناء التثبيت
            val need = all * 2 - from
            if (dir(c).usableSpace in 1 until need) throw Fail("الذاكرة ما تكفي. فرّغ ${need / 1_000_000 + 1} ميغا وجرّب")
            got = from; total = all; tell()
            var shown = System.currentTimeMillis()
            FileOutputStream(part, from > 0).use { out ->
                val buf = ByteArray(64 * 1024); val i = r.body ?: throw IOException()
                while (true) {
                    if (stop) throw Stopped()
                    val n = i.read(buf); if (n < 0) break
                    out.write(buf, 0, n); got += n; if (got > MAX) throw Fail("حجم الملف مو معقول")
                    if (System.currentTimeMillis() - shown > 250) { shown = System.currentTimeMillis(); tell() }
                }
            }
            if (all > 0 && got < all) throw IOException()
        } finally { r.close() }
    }
    private fun sha(f: File): String {
        val d = java.security.MessageDigest.getInstance("SHA-256"); val buf = ByteArray(256 * 1024)
        f.inputStream().use { while (true) { val n = it.read(buf); if (n < 0) break; d.update(buf, 0, n) } }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION") private fun signers(p: PackageInfo): Set<String> = (if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else p.signatures)?.map { it.toCharsString() }?.toSet() ?: emptySet()
    @Suppress("DEPRECATION") private fun code(p: PackageInfo) = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
    /** null: سليم. أندرويد يفحص التوقيع بنفسه أيضًا، وهذا ليُقال السبب قبل التثبيت. */
    fun inspect(c: Context, f: File): String? {
        @Suppress("DEPRECATION") val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val n = runCatching { c.packageManager.getPackageArchiveInfo(f.path, flags) }.getOrNull() ?: return "الملف خربان. نزّله من جديد"
        val me = c.packageManager.getPackageInfo(c.packageName, flags); val theirs = signers(n); val ours = signers(me)
        return when {
            n.packageName != c.packageName -> "الملف المرفوع مو تطبيق طلاقة"
            code(n) <= code(me) -> "الملف المرفوع مو أحدث من نسختك"
            theirs.isNotEmpty() && ours.isNotEmpty() && theirs != ours -> "النسخة موقّعة بمفتاح ثاني، وتلفونك ما يقبلها"
            else -> null
        }
    }
    @Volatile var verify: (Context, File) -> String? = ::inspect

    /** ينزّل ثم يفتح نافذة أندرويد للتثبيت. */
    fun download(c: Context, v: Release) {
        if (now != Now.IDLE) return
        val app = c.applicationContext
        stop = false; error = null; got = partial(app, v); total = v.size; now = if (ready(app, v) == null) Now.DOWNLOADING else Now.PREPARING; tell()
        Thread({
            error = try { val f = fetch(app, v); if (mayInstall(app)) install(app, f); null } catch (_: Stopped) { null } catch (e: Fail) { e.message }
                catch (_: IOException) { "انقطع الاتصال. الي نزل محفوظ، اضغط حتى يكمل" } catch (_: Exception) { "ما اكتمل التثبيت. جرّب مرة ثانية" }
            now = Now.IDLE; tell()
        }, "update").start()
    }
    /** ما نزل يبقى، والمرة الجاية يكمل منه. */
    fun pause() { stop = true }

    // ----- التثبيت -----
    fun mayInstall(c: Context) = c.packageManager.canRequestPackageInstalls()
    fun permission(c: Context) = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}"))
    private fun install(c: Context, f: File) {
        val pi = c.packageManager.packageInstaller
        pi.mySessions.forEach { runCatching { pi.abandonSession(it.sessionId) } }
        val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(c.packageName); setSize(f.length()) })
        try {
            pi.openSession(id).use { s ->
                s.openWrite("talaqa", 0, f.length()).use { o -> f.inputStream().use { it.copyTo(o, 256 * 1024) }; s.fsync(o) }
                // أندرويد يضيف النتيجة إلى هذه الرسالة فلا بد أن تقبل الإضافة، ومستقبلها داخل التطبيق وحده
                val back = PendingIntent.getBroadcast(c, id, Intent(c, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                s.commit(back.intentSender)
            }
        } catch (e: Exception) { runCatching { pi.abandonSession(id) }; throw e }
    }
}

/** جواب أندرويد: يطلب موافقة المستخدم، أو يقول لماذا لم يكتمل التثبيت. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        fun say(t: String) = Toast.makeText(c, t, Toast.LENGTH_LONG).show()
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val sheet = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                runCatching { c.startActivity(sheet.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> {}
            PackageInstaller.STATUS_FAILURE_STORAGE -> say("الذاكرة ما تكفي للتثبيت")
            PackageInstaller.STATUS_FAILURE_CONFLICT -> say("النسخة موقّعة بمفتاح ثاني، وتلفونك ما قبلها")
            else -> say("ما اكتمل التثبيت. جرّب مرة ثانية")
        }
    }
}
