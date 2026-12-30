package com.iqadam.english

import android.graphics.Bitmap

/** باركود QR لرابط قصير: بايتات، تصحيح أخطاء متوسط (M)، الإصدارات ١ إلى ١٠ (حتى ٢١٣ حرفًا). */
object Qr {
    private val RAW = intArrayOf(26, 44, 70, 100, 134, 172, 196, 242, 292, 346)
    private val ECC = intArrayOf(10, 16, 26, 18, 24, 16, 18, 22, 22, 26)
    private val BLOCKS = intArrayOf(1, 1, 1, 2, 2, 4, 4, 4, 5, 5)
    private val ALIGN = arrayOf(intArrayOf(), intArrayOf(6, 18), intArrayOf(6, 22), intArrayOf(6, 26), intArrayOf(6, 30), intArrayOf(6, 34), intArrayOf(6, 22, 38), intArrayOf(6, 24, 42), intArrayOf(6, 26, 46), intArrayOf(6, 28, 50))
    private fun room(v: Int) = RAW[v - 1] - ECC[v - 1] * BLOCKS[v - 1]

    /** المربعات صفًا صفًا؛ true = غامق. null إن طال النص. */
    fun encode(text: String): Array<BooleanArray>? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val ver = (1..10).firstOrNull { 4 + (if (it < 10) 8 else 16) + bytes.size * 8 <= room(it) * 8 } ?: return null
        val bits = ArrayList<Boolean>()
        fun put(v: Int, n: Int) { for (i in n - 1 downTo 0) bits.add(v shr i and 1 == 1) }
        put(4, 4); put(bytes.size, if (ver < 10) 8 else 16); bytes.forEach { put(it.toInt() and 255, 8) }
        val cap = room(ver) * 8
        put(0, minOf(4, cap - bits.size)); put(0, (8 - bits.size % 8) % 8)
        var pad = 0xEC; while (bits.size < cap) { put(pad, 8); pad = pad xor 0xEC xor 0x11 }
        val data = IntArray(cap / 8) { i -> (0..7).fold(0) { a, k -> a * 2 + if (bits[i * 8 + k]) 1 else 0 } }
        return (0..7).map { draw(ver, protect(data, ver), it) }.minByOrNull(::penalty)
    }

    /** صورة بحافة بيضاء من ٤ مربعات، فالقارئ يحتاجها. */
    fun bitmap(text: String, color: Int, scale: Int = 12): Bitmap? {
        val m = encode(text) ?: return null; val n = (m.size + 8) * scale
        val px = IntArray(n * n) { i -> val y = i / n / scale - 4; val x = i % n / scale - 4; if (y in m.indices && x in m.indices && m[y][x]) color else -1 }
        return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
    }

    // ----- تصحيح الأخطاء (ريد سولومون) -----
    private fun mul(x: Int, y: Int): Int { var z = 0; for (i in 7 downTo 0) { z = (z shl 1) xor ((z ushr 7) * 0x11D); if (y ushr i and 1 == 1) z = z xor x }; return z }
    private fun protect(data: IntArray, ver: Int): IntArray {
        val ecc = ECC[ver - 1]; val n = BLOCKS[ver - 1]; val raw = RAW[ver - 1]; val short = n - raw % n; val len = raw / n - ecc
        val div = IntArray(ecc).also { it[ecc - 1] = 1 }; var root = 1
        repeat(ecc) { for (j in 0 until ecc) { div[j] = mul(div[j], root); if (j + 1 < ecc) div[j] = div[j] xor div[j + 1] }; root = mul(root, 2) }
        var k = 0
        val blocks = (0 until n).map { b -> val size = len + if (b < short) 0 else 1; data.copyOfRange(k, k + size).also { k += size } }
        val checks = blocks.map { d ->
            val r = IntArray(ecc)
            for (b in d) { val f = b xor r[0]; for (j in 0 until ecc) r[j] = (if (j + 1 < ecc) r[j + 1] else 0) xor mul(div[j], f) }
            r
        }
        val out = ArrayList<Int>()
        for (i in 0..len) blocks.forEach { if (i < it.size) out.add(it[i]) }
        for (i in 0 until ecc) checks.forEach { out.add(it[i]) }
        return out.toIntArray()
    }

    // ----- الرسم -----
    private fun draw(ver: Int, code: IntArray, mask: Int): Array<BooleanArray> {
        val n = ver * 4 + 17; val m = Array(n) { BooleanArray(n) }; val used = Array(n) { BooleanArray(n) }
        fun set(x: Int, y: Int, on: Boolean) { m[y][x] = on; used[y][x] = true }
        for (i in 0 until n) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
        for ((cx, cy) in listOf(3 to 3, n - 4 to 3, 3 to n - 4)) for (dy in -4..4) for (dx in -4..4) {
            val d = maxOf(Math.abs(dx), Math.abs(dy)); if (cx + dx in 0 until n && cy + dy in 0 until n) set(cx + dx, cy + dy, d != 2 && d != 4)
        }
        val al = ALIGN[ver - 1]
        for (i in al.indices) for (j in al.indices) if (!(i == 0 && j == 0 || i == 0 && j == al.lastIndex || i == al.lastIndex && j == 0))
            for (dy in -2..2) for (dx in -2..2) set(al[i] + dx, al[j] + dy, maxOf(Math.abs(dx), Math.abs(dy)) != 1)
        var rem = mask; repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val f = ((mask shl 10) or rem) xor 0x5412; fun bit(i: Int) = f ushr i and 1 == 1
        for (i in 0..5) set(8, i, bit(i)); set(8, 7, bit(6)); set(8, 8, bit(7)); set(7, 8, bit(8)); for (i in 9..14) set(14 - i, 8, bit(i))
        for (i in 0..7) set(n - 1 - i, 8, bit(i)); for (i in 8..14) set(8, n - 15 + i, bit(i)); set(8, n - 8, true)
        if (ver >= 7) {
            var r = ver; repeat(12) { r = (r shl 1) xor ((r ushr 11) * 0x1F25) }
            val v = (ver shl 12) or r
            for (i in 0..17) { val on = v ushr i and 1 == 1; val a = n - 11 + i % 3; set(a, i / 3, on); set(i / 3, a, on) }
        }
        var i = 0; var right = n - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (k in 0 until n) for (j in 0..1) {
                val x = right - j; val y = if ((right + 1) and 2 == 0) n - 1 - k else k
                if (used[y][x]) continue
                val on = i < code.size * 8 && code[i / 8] ushr (7 - i % 8) and 1 == 1; i++
                m[y][x] = on xor when (mask) {
                    0 -> (x + y) % 2 == 0; 1 -> y % 2 == 0; 2 -> x % 3 == 0; 3 -> (x + y) % 3 == 0; 4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0; 6 -> (x * y % 2 + x * y % 3) % 2 == 0; else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                }
            }
            right -= 2
        }
        return m
    }
    /** كلما قلّت الأشكال المتكررة سهلت القراءة على الكاميرا. */
    private fun penalty(m: Array<BooleanArray>): Int {
        val n = m.size; var p = 0
        for (flip in 0..1) for (a in 0 until n) {
            var run = 0; var last = false; val s = StringBuilder()
            for (b in 0 until n) { val v = if (flip == 0) m[a][b] else m[b][a]; s.append(if (v) '1' else '0'); if (b > 0 && v == last) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else run = 1; last = v }
            for (eye in listOf("10111010000", "00001011101")) { var at = s.indexOf(eye); while (at >= 0) { p += 40; at = s.indexOf(eye, at + 1) } }
        }
        for (y in 0 until n - 1) for (x in 0 until n - 1) if (m[y][x] == m[y][x + 1] && m[y][x] == m[y + 1][x] && m[y][x] == m[y + 1][x + 1]) p += 3
        val dark = m.sumOf { r -> r.count { it } }; return p + Math.abs(dark * 20 - n * n * 10) / (n * n) * 10
    }
}
