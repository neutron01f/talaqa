package com.iqadam.english

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** اتصال WebSocket صغير (RFC 6455) بلا مكتبات. كل النداءات تأتي من خيط القراءة. */
class LiveSocket(private val host: String, private val path: String, private val port: Int = 443, private val tls: Boolean = true, private val on: Listener) {
    interface Listener {
        fun onOpen()
        fun onText(text: String)
        /** مرة واحدة فقط. [code] رمز الإغلاق، أو رقم HTTP إن رُفض الاتصال، أو 0 لعطل في الشبكة. */
        fun onClose(code: Int, reason: String)
    }
    private val sender = Executors.newSingleThreadExecutor()
    @Volatile private var socket: Socket? = null
    @Volatile private var out: OutputStream? = null
    @Volatile private var ended = false
    private val random = SecureRandom()

    fun connect() { Thread({ run() }, "live-read").start() }

    private fun run() {
        var code = 0; var reason = ""
        try {
            val to = InetSocketAddress(host, port) // خارج apply: داخله port هو منفذ المقبس نفسه (صفر)
            val raw = Socket().apply { connect(to, 15_000); tcpNoDelay = true; soTimeout = 20_000 }
            socket = raw
            val s = if (!tls) raw else (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(raw, host, port, true).let { it as SSLSocket }.apply {
                sslParameters = sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" } // الشهادة يجب أن تخص هذا الخادم
                startHandshake()
            }
            socket = s
            if (ended) { s.close(); return }
            val input = BufferedInputStream(s.getInputStream()); val o = s.getOutputStream()
            val key = Base64.getEncoder().encodeToString(ByteArray(16).also { random.nextBytes(it) })
            o.write(("GET $path HTTP/1.1\r\nHost: $host\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\n\r\n").toByteArray()); o.flush()
            val head = readHead(input)
            val status = head.firstOrNull().orEmpty().split(' ').getOrNull(1)?.toIntOrNull() ?: 0
            val accept = head.firstOrNull { it.startsWith("sec-websocket-accept:", true) }?.substringAfter(':')?.trim()
            if (status != 101) { code = status; reason = "HTTP $status"; return }
            if (accept != acceptFor(key)) { reason = "bad handshake"; return }
            s.soTimeout = 0; out = o
            on.onOpen()
            val message = ByteArrayOutputStream()
            while (true) {
                val b0 = need(input); val b1 = need(input)
                var len = (b1 and 0x7F).toLong()
                if (len == 126L) len = (need(input).toLong() shl 8) or need(input).toLong()
                else if (len == 127L) { len = 0; repeat(8) { len = (len shl 8) or need(input).toLong() } }
                if (len > 32_000_000) { code = 1009; reason = "frame too big"; return }
                val mask = if (b1 and 0x80 != 0) readFully(input, 4) else null
                val data = readFully(input, len.toInt())
                if (mask != null) for (i in data.indices) data[i] = (data[i].toInt() xor mask[i and 3].toInt()).toByte()
                when (b0 and 0x0F) {
                    0, 1, 2 -> { // خادم جمناي يرسل JSON في إطارات نصية أو ثنائية
                        message.write(data)
                        if (b0 and 0x80 != 0) { val t = String(message.toByteArray(), Charsets.UTF_8); message.reset(); if (!ended) on.onText(t) }
                    }
                    8 -> { code = if (data.size >= 2) ((data[0].toInt() and 255) shl 8) or (data[1].toInt() and 255) else 1005
                        reason = if (data.size > 2) String(data, 2, data.size - 2, Charsets.UTF_8) else ""
                        frame(8, data.copyOf(minOf(2, data.size))); return }
                    9 -> frame(10, data)
                }
            }
        } catch (e: Exception) { if (reason.isEmpty()) reason = e.javaClass.simpleName } finally {
            val mine = !ended; ended = true
            // المقبس الآمن قد يكتب عند إغلاقه، فالإغلاق هنا لا في خيط الواجهة
            runCatching { socket?.close() }; sender.shutdown()
            if (mine) on.onClose(code, reason)
        }
    }

    fun send(text: String) = frame(1, text.toByteArray())

    /** إغلاق من عندنا: لا يصل بعده أي نداء. */
    fun close() {
        if (ended) return
        ended = true
        runCatching { sender.execute { runCatching { write(8, byteArrayOf(3, 232.toByte())) }; runCatching { socket?.close() } }; sender.shutdown() }
    }

    private fun frame(op: Int, data: ByteArray) { runCatching { sender.execute { runCatching { write(op, data) } } } }

    private fun write(op: Int, data: ByteArray) {
        val o = out ?: return
        val f = ByteArrayOutputStream(data.size + 14)
        f.write(0x80 or op)
        when {
            data.size < 126 -> f.write(0x80 or data.size)
            data.size < 65536 -> { f.write(0x80 or 126); f.write(data.size shr 8); f.write(data.size and 255) }
            else -> { f.write(0x80 or 127); for (k in 7 downTo 0) f.write(((data.size.toLong() shr (8 * k)) and 255).toInt()) }
        }
        val mask = ByteArray(4).also { random.nextBytes(it) }
        f.write(mask); for (i in data.indices) f.write(data[i].toInt() xor mask[i and 3].toInt())
        o.write(f.toByteArray()); o.flush()
    }

    private fun need(i: InputStream) = i.read().also { if (it < 0) throw EOFException() }
    private fun readFully(i: InputStream, n: Int): ByteArray {
        val b = ByteArray(n); var at = 0
        while (at < n) { val r = i.read(b, at, n - at); if (r < 0) throw EOFException(); at += r }
        return b
    }
    private fun readHead(i: InputStream): List<String> {
        val b = ByteArrayOutputStream()
        while (b.size() < 32_000) { b.write(need(i)); val s = b.toByteArray(); val n = s.size
            if (n >= 4 && s[n - 4] == 13.toByte() && s[n - 3] == 10.toByte() && s[n - 2] == 13.toByte() && s[n - 1] == 10.toByte()) break }
        return String(b.toByteArray(), Charsets.ISO_8859_1).split("\r\n")
    }

    companion object {
        fun acceptFor(key: String): String = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()))
    }
}
