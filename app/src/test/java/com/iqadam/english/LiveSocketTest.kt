package com.iqadam.english

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataInputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** خادم صغير على هذا الجهاز يتصرف كخادم جمناي. */
class LiveSocketTest {
    private val events = LinkedBlockingQueue<String>()
    private fun next() = events.poll(5, TimeUnit.SECONDS)

    private fun frame(o: OutputStream, first: Int, data: ByteArray) {
        o.write(first)
        when { data.size < 126 -> o.write(data.size); data.size < 65536 -> { o.write(126); o.write(data.size shr 8); o.write(data.size and 255) }
            else -> { o.write(127); for (k in 7 downTo 0) o.write(((data.size.toLong() shr (8 * k)) and 255).toInt()) } }
        o.write(data); o.flush()
    }
    private fun read(i: DataInputStream): Pair<Int, String> {
        val b0 = i.readUnsignedByte(); val b1 = i.readUnsignedByte(); assertTrue("client frames are masked", b1 and 0x80 != 0)
        val n = when (val l = b1 and 127) { 126 -> i.readUnsignedShort(); 127 -> i.readLong().toInt(); else -> l }
        val m = ByteArray(4).also { i.readFully(it) }; val d = ByteArray(n).also { i.readFully(it) }
        for (k in d.indices) d[k] = (d[k].toInt() xor m[k and 3].toInt()).toByte()
        return (b0 and 15) to String(d)
    }
    private fun serve(talk: (DataInputStream, OutputStream) -> Unit, answer: ((String) -> String)? = null): LiveSocket {
        val server = ServerSocket(0)
        Thread { runCatching { server.accept().use { s ->
            val i = DataInputStream(s.getInputStream()); var key = ""
            while (true) { val l = i.readLine(); if (l.isNullOrEmpty()) break; if (l.startsWith("Sec-WebSocket-Key: ")) key = l.substring(19) }
            s.getOutputStream().write((answer?.invoke(key) ?: "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nSec-WebSocket-Accept: ${LiveSocket.acceptFor(key)}\r\n\r\n").toByteArray()); s.getOutputStream().flush()
            talk(i, s.getOutputStream())
        } }.onFailure { events.offer("server: $it") } }.start()
        return LiveSocket("127.0.0.1", "/x", server.localPort, tls = false, on = object : LiveSocket.Listener {
            override fun onOpen() { events.offer("open") }
            override fun onText(text: String) { events.offer(if (text.length > 200) "text of ${text.length}" else text) }
            override fun onClose(code: Int, reason: String) { events.offer("close $code $reason") }
        })
    }

    @Test fun acceptKeyFollowsTheStandard() = assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", LiveSocket.acceptFor("dGhlIHNhbXBsZSBub25jZQ=="))

    @Test fun talksBothWaysThenReportsTheCloseReason() {
        val seen = LinkedBlockingQueue<Pair<Int, String>>(); val big = "س".repeat(40_000)
        val s = serve({ i, o ->
            seen.offer(read(i)); frame(o, 0x81, "نعم".toByteArray()); frame(o, 0x82, "{}".toByteArray())
            frame(o, 0x01, "one ".toByteArray()); frame(o, 0x89, "p".toByteArray()); frame(o, 0x80, "two".toByteArray())
            seen.offer(read(i)); frame(o, 0x81, ByteArray(70_000) { 'a'.code.toByte() }); seen.offer(read(i))
            frame(o, 0x88, byteArrayOf(3, 239.toByte()) + "API key not valid".toByteArray()); Thread.sleep(300)
        })
        s.connect(); assertEquals("open", next()); s.send("hello")
        assertEquals("نعم", next()); assertEquals("{}", next()); assertEquals("one two", next()); assertEquals("text of 70000", next()); s.send(big)
        assertEquals("close 1007 API key not valid", next())
        assertEquals(1 to "hello", seen.poll(5, TimeUnit.SECONDS)); assertEquals(10 to "p", seen.poll(5, TimeUnit.SECONDS)); assertEquals(1 to big, seen.poll(5, TimeUnit.SECONDS))
    }

    @Test fun refusalAndDropAreReportedOnce() {
        serve({ _, _ -> }, { "HTTP/1.1 403 Forbidden\r\n\r\n" }).connect(); assertEquals("close 403 HTTP 403", next())
        serve({ _, _ -> }, { "HTTP/1.1 101 Switching Protocols\r\nSec-WebSocket-Accept: wrong\r\n\r\n" }).connect(); assertEquals("close 0 bad handshake", next())
        serve({ _, _ -> }).connect(); assertEquals("open", next()); assertTrue(next()!!.startsWith("close 0 ")); assertEquals(null, events.poll(300, TimeUnit.MILLISECONDS))
    }

    @Test fun closingOurselvesStaysQuiet() {
        val s = serve({ i, _ -> runCatching { read(i) }; Thread.sleep(300) }); s.connect(); assertEquals("open", next()); s.close(); assertEquals(null, events.poll(700, TimeUnit.MILLISECONDS))
    }

    @Test fun troublesAreExplained() {
        assertTrue("المفتاح" in LivePrompt.trouble(1007, "API key not valid. Please pass a valid API key."))
        assertTrue("الحد المجاني" in LivePrompt.trouble(1011, "You exceeded your current quota")); assertTrue("إنترنت" in LivePrompt.trouble(0, "UnknownHostException"))
        assertTrue("دقيقتين" in LivePrompt.trouble(1008, "Session closed due to client inactivity.")); assertTrue(LivePrompt.fatal(1007, "API key not valid")); assertTrue(!LivePrompt.fatal(1008, "models/x is not found")); assertTrue(!LivePrompt.fatal(1011, "quota"))
        LivePrompt.TOPICS.forEach { (_, _, t) -> (0..6).forEach { l -> assertTrue(t in LivePrompt.system(t, l, l % 2 == 0)) } }
    }
}
