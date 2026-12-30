package com.iqadam.english

import android.annotation.SuppressLint
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue

/** المايك: 16 كيلوهرتز، قطع من 40 ميلي ثانية تصل إلى [onChunk] في خيط التسجيل. */
class Mic(private val onChunk: (ByteArray) -> Unit) {
    @Volatile private var on = false
    private var thread: Thread? = null

    /** false إن رفض النظام فتح المايك (مشغول أو بلا إذن). */
    @SuppressLint("MissingPermission") fun start(): Boolean {
        stop()
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = runCatching { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, CHUNK * 4)) }.getOrNull() ?: return false
        if (rec.state != AudioRecord.STATE_INITIALIZED || runCatching { rec.startRecording() }.isFailure || rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) { rec.release(); return false }
        on = true
        thread = Thread({
            val buf = ByteArray(CHUNK)
            while (on) { val n = rec.read(buf, 0, buf.size); if (n > 0) onChunk(buf.copyOf(n)) else if (n < 0) break }
            runCatching { rec.stop() }; rec.release()
        }, "mic").also { it.start() }
        return true
    }

    /** يعود بعد وصول آخر قطعة. */
    fun stop() { on = false; thread?.let { t -> if (t !== Thread.currentThread()) runCatching { t.join(400) } }; thread = null }

    companion object { const val RATE = 16000; private const val CHUNK = RATE / 25 * 2 }
}

/** يشغّل صوتًا خامًا يصل قطعةً بعد قطعة، ويبلّغ حين يسكت فعلًا. النداءات من خيطه. */
class Speaker(private val rate: Int, private val onDone: () -> Unit) {
    private val queue = LinkedBlockingQueue<ByteArray>()
    @Volatile private var dead = false
    @Volatile private var gen = 0
    private val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), rate / 2)).build()

    init {
        Thread({
            var written = 0L
            try {
                while (!dead) {
                    val chunk = queue.take()
                    if (dead) break
                    val mine = gen
                    if (chunk === END) {
                        // المكتوب في الجهاز لم يُسمع كله بعد: ننتظر حتى يصل رأس التشغيل إلى آخره
                        val until = System.currentTimeMillis() + 3000
                        while (!dead && mine == gen && heard() < written && System.currentTimeMillis() < until) Thread.sleep(20)
                        if (!dead && mine == gen) onDone()
                        continue
                    }
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) { track.flush(); written = 0; track.play() } // لا يبقى من الكلام المقطوع شيء
                    var at = 0
                    while (at < chunk.size && !dead && mine == gen) {
                        val n = track.write(chunk, at, minOf(chunk.size - at, 4800)); if (n <= 0) break
                        at += n; written += n / 2
                    }
                }
            } catch (_: Exception) {} finally { runCatching { track.stop() }; track.release() }
        }, "speaker").start()
    }
    private fun heard() = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL

    fun play(pcm: ByteArray) { queue.offer(pcm) }
    /** لا صوت بعد هذا: ينادي [onDone] حين ينتهي ما قبله. */
    fun finish() { queue.offer(END) }
    /** يسكت فورًا وينسى ما بقي، ولا ينادي [onDone]. */
    fun hush() { gen++; queue.clear(); runCatching { track.pause(); track.flush() } }
    fun release() { dead = true; gen++; queue.clear(); queue.offer(END); runCatching { track.pause() } }

    private companion object { val END = ByteArray(0) }
}

object Pcm {
    fun shorts(b: ByteArray): ShortArray = ShortArray(b.size / 2).also { java.nio.ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }

    fun bytes(s: ShortArray): ByteArray = ByteArray(s.size * 2).also { java.nio.ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(s) }

    /** يفك تسجيل جمناي (m4a) إلى صوت خام؛ مع معدّل العينات. */
    fun decode(fd: AssetFileDescriptor): Pair<ShortArray, Int> {
        val ex = MediaExtractor(); var codec: MediaCodec? = null
        try {
            fd.use { ex.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
            ex.selectTrack(track)
            val f = ex.getTrackFormat(track); var rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); var channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!).also { codec = it }
            c.configure(f, null, null, 0); c.start()
            val out = ByteArrayOutputStream(); val info = MediaCodec.BufferInfo(); var fed = false
            val until = System.currentTimeMillis() + 8000
            while (System.currentTimeMillis() < until) {
                if (!fed) { val i = c.dequeueInputBuffer(5000)
                    if (i >= 0) { val n = ex.readSampleData(c.getInputBuffer(i)!!, 0)
                        if (n < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { c.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() } } }
                val o = c.dequeueOutputBuffer(info, 5000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { rate = c.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE); channels = c.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }
                if (o >= 0) {
                    val b = c.getOutputBuffer(o)!!; val part = ByteArray(info.size); b.position(info.offset); b.get(part); out.write(part); c.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            val all = shorts(out.toByteArray())
            return (if (channels <= 1) all else ShortArray(all.size / channels) { all[it * channels] }) to rate
        } finally { runCatching { codec?.stop() }; codec?.release(); ex.release() }
    }
}
