package com.iqadam.english

import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Handler
import android.os.Looper

/**
 * يشغّل تسجيلات جمناي المتتابعة مباشرةً من الأصول، بلا محرّك نطق في الهاتف:
 * كل جزء "§مفتاح" له ملف في assets/voice، وكل صوت "/x/" له ملف في res/raw.
 */
class ClipPlayer(private val ctx: Context, private val voice: () -> Map<String, String>, private val timings: () -> Map<String, Karaoke.Clip>, private val onDone: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    /** يخفت صوت التطبيقات الأخرى أثناء القراءة، وتتوقف القراءة حين تأتي مكالمة أو يبدأ صوت آخر. */
    private val audio = ctx.getSystemService(android.media.AudioManager::class.java)
    private val attrs = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()
    var onLost: (() -> Unit)? = null
    private val focus = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs)
        .setOnAudioFocusChangeListener({ c -> if (c == android.media.AudioManager.AUDIOFOCUS_LOSS || c == android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onLost?.invoke() }, main).build()
    private var focused = false
    private val dropFocus = Runnable { if (focused && !isSpeaking) { focused = false; audio.abandonAudioFocusRequest(focus) } }
    private var player: MediaPlayer? = null
    private var token = 0
    var rate = 1f
    var pitch = 1f
    var onState: ((Boolean) -> Unit)? = null
    private var curIndex = 0
    private var curCount = 1
    /** تقدّم الجملة الحالية من 0 إلى 1 بحسب أجزائها وموضع الجزء الذي يعمل. */
    private var durs = LongArray(0)
    private fun measure(part: String): Long = runCatching {
        // مدد مقاطع جمناي محسوبة مسبقًا، فلا تأخير قبل بدء الصوت
        if (part.startsWith("§")) voice()[part.substring(1)]?.let { timings()[it] }?.let { return@runCatching it.duration }
        val r = android.media.MediaMetadataRetriever()
        try {
            if (part.startsWith("§")) {
                val file = voice()[part.substring(1)] ?: return@runCatching 0L
                ctx.assets.openFd("voice/$file.m4a").use { r.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            } else {
                val name = Library.SOUNDS[part.trim('/')] ?: return@runCatching 0L
                ctx.resources.openRawResourceFd(ctx.resources.getIdentifier("ph_$name", "raw", ctx.packageName)).use { r.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            }
            r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
        } finally { r.release() }
    }.getOrDefault(0L)
    fun fraction(): Float {
        val mp = player ?: return 0f
        return runCatching {
            val total = durs.sum()
            if (total > 0 && curIndex < durs.size) ((durs.take(curIndex).sum() + mp.currentPosition) / total.toFloat()).coerceIn(0f, 1f)
            else ((curIndex + mp.currentPosition.toFloat() / mp.duration.coerceAtLeast(1)) / curCount).coerceIn(0f, 1f)
        }.getOrDefault(0f)
    }
    private var queue = emptyList<String>()
    /** الأجزاء الجاري تشغيلها، ورقم الجزء الحالي وموضعه بالميلي ثانية. */
    fun position(): Triple<List<String>, Int, Int>? {
        val mp = player ?: return null
        return runCatching { if (mp.isPlaying) Triple(queue, curIndex, mp.currentPosition) else null }.getOrNull()
    }

    var isSpeaking = false
        private set(v) { if (field != v) { field = v; if (!v) { main.removeCallbacks(dropFocus); main.postDelayed(dropFocus, 1500) }; onState?.invoke(v) } }

    /** يبدأ التشغيل من هذه النسبة (0..1) من الجملة بدل بدايتها، ثم يعود إلى 0. */
    var startAt = 0f
    private var seekMs = 0

    fun play(parts: List<String>, id: String) {
        stop()
        if (parts.isEmpty()) { main.post { onDone(id) }; return }
        main.removeCallbacks(dropFocus)
        if (!focused) focused = audio.requestAudioFocus(focus) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        isSpeaking = true
        curCount = parts.size; curIndex = 0; queue = parts
        durs = LongArray(parts.size) { measure(parts[it]) }
        var first = 0; seekMs = 0
        if (startAt > .02f && durs.sum() > 0) {
            var left = (durs.sum() * startAt).toLong()
            while (first < parts.size - 1 && left >= durs[first]) { left -= durs[first]; first++ }
            seekMs = left.toInt().coerceAtLeast(0)
        }
        startAt = 0f
        val mine = ++token
        next(parts, first, id, mine)
    }

    fun stop() {
        token++
        isSpeaking = false
        player?.let { runCatching { it.setOnCompletionListener(null); it.stop() }; it.release() }
        player = null
    }

    fun release() { stop(); main.removeCallbacks(dropFocus); dropFocus.run() }

    private fun next(parts: List<String>, i: Int, id: String, mine: Int) {
        if (mine != token) return
        if (i >= parts.size) { isSpeaking = false; player?.release(); player = null; onDone(id); return }
        curIndex = i
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(attrs)
            val part = parts[i]
            if (part.startsWith("§")) {
                val file = voice()[part.substring(1)] ?: throw IllegalStateException("no clip")
                ctx.assets.openFd("voice/$file.m4a").use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            } else {
                val name = Library.SOUNDS[part.trim('/')] ?: throw IllegalStateException("no sound")
                val res = ctx.resources.getIdentifier("ph_$name", "raw", ctx.packageName)
                ctx.resources.openRawResourceFd(res).use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            }
            mp.prepare()
            runCatching { mp.playbackParams = PlaybackParams().setSpeed(rate.coerceIn(0.3f, 2f)).setPitch(pitch.coerceIn(0.5f, 2f)) }
            mp.setOnCompletionListener { m -> m.release(); if (player === m) player = null; next(parts, i + 1, id, mine) }
            mp.setOnErrorListener { m, _, _ -> m.release(); if (player === m) player = null; next(parts, i + 1, id, mine); true }
            player?.release()
            player = mp
            if (seekMs > 0) { runCatching { mp.seekTo(seekMs) }; seekMs = 0 }
            mp.start()
        } catch (_: Exception) {
            mp.release()
            main.post { next(parts, i + 1, id, mine) }
        }
    }
}
