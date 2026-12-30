package com.iqadam.english

import android.os.SystemClock
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/** قيم الثيم الرسمي السائل: مكان واحد للون المؤسسي والمقاسات. */
object Tokens {
    const val ACCENT = "#14305C"
    const val BACKGROUND = "#F4F5F8"
    const val SURFACE = "#FFFFFF"
    const val LINE = "#E8EBF0"
    const val MUTED = "#596172"
    /** لون كل صفحة رئيسية، ولون معاكس خفيف يظهر على طرف الرأس. */
    private val pages = mapOf(0 to ("#14305C" to "#2F6FD0"), 1 to ("#0F6B63" to "#25A99B"), 2 to ("#4C2A9A" to "#8B63E6"), 4 to ("#8B1E4A" to "#D6457A"), 3 to ("#334155" to "#5F7FA8"))
    fun accentOf(section: Int) = pages[section]?.first ?: ACCENT
    fun edgeHex(section: Int) = pages[section]?.second ?: "#2F6FD0"
    fun edgeOf(accent: Int): Int = Color.parseColor(pages.values.firstOrNull { Color.parseColor(it.first) == accent }?.second ?: "#F59E0B")
}

private fun g(x: Float, c: Float, w: Float) = exp(-(((x - c) / w).pow(2)))

/** خلفية الرأس: لون المؤسسة وأسفلها منحنى بنتوءين مثل القطرات. */
class WaveDrawable(private val base: Float = 284f, private val tint: Int = Color.parseColor(Tokens.ACCENT), private val live: Boolean = false) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = tint }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blobPath = Path()
    private class Blob(val x: Float, val y: Float, val ax: Float, val ay: Float, val sx: Float, val sy: Float, val r: Float, val p: Float, val spin: Float, val morph: Float, val c1: Int, val c2: Int)
    private val blobs = listOf(
        Blob(.18f, .30f, .20f, .12f, .16f, .13f, .34f, 0f, .06f, .38f, 0x6657A0F2, 0x0057A0F2),
        Blob(.85f, .62f, .14f, .16f, .13f, .17f, .32f, 2f, -.07f, .34f, 0x5538C6C0, 0x0038C6C0),
        Blob(.48f, .90f, .26f, .06f, .10f, .15f, .36f, 4f, .05f, .42f, 0x559B87E8, 0x009B87E8))
    private val path = Path()
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var edgeShader: Shader? = null; private var edgeShaderW = -1; private var edgeShaderH = -1
    private var shader: Shader? = null; private var shaderH = -1
    private val t0 = SystemClock.uptimeMillis()
    private val still get() = !live || reduceMotion || SystemClock.uptimeMillis() - t0 < 500
    private val tick = Runnable { invalidateSelf() }
    override fun draw(c: Canvas) {
        val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat(); val k = w / 390f
        val t = (SystemClock.uptimeMillis() - t0) / 1000f
        val shift = if (still) 0f else 9f * sin(t * .45f)
        val bottom = h - 28f * k
        path.reset(); path.moveTo(0f, 0f); path.lineTo(w, 0f)
        var x = 390f
        while (x >= -3f) {
            val y = bottom + k * (25 * g(x, 82f + shift, 34f) + 12 * g(x, 250f - shift, 40f) - 9 * g(x, 168f + shift * .6f, 40f) - 8 * g(x, 372f, 60f))
            path.lineTo(x * k, y); x -= 6f
        }
        path.close()
        if (shaderH != b.height()) {
            shaderH = b.height()
            shader = LinearGradient(0f, 0f, w * .35f, h, intArrayOf(ColorUtils.blend(tint, Color.WHITE, .13f), tint, ColorUtils.blend(tint, Color.BLACK, .30f)), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        }
        paint.shader = shader
        c.drawPath(path, paint)
        // لون معاكس خفيف عند الطرف الأيسر يخفت نحو الوسط
        if (edgeShaderW != b.width() || edgeShaderH != b.height()) {
            edgeShaderW = b.width(); edgeShaderH = b.height()
            val e = Tokens.edgeOf(tint)
            edgeShader = LinearGradient(0f, h, w * .62f, h * .1f, intArrayOf(Color.argb(120, Color.red(e), Color.green(e), Color.blue(e)), Color.argb(0, Color.red(e), Color.green(e), Color.blue(e))), null, Shader.TileMode.CLAMP)
        }
        edgePaint.shader = edgeShader
        c.drawPath(path, edgePaint)
        if (live && !reduceMotion && still) scheduleSelf(tick, t0 + 520)
        if (live && !still) {
            c.save(); c.clipPath(path)
            // شبكة نقاط دقيقة منتظمة تمر عليها موجة ضوء قطرية بإيقاع ثابت
            glow.shader = null; glow.style = Paint.Style.FILL
            val gap = 32f * k; val cols = (w / gap).toInt() + 1; val rows = (h / gap).toInt() + 1
            for (j in 0..rows) for (i in 0..cols) {
                val px = gap * .5f + i * gap; val py = gap * .5f + j * gap
                val s = .5f + .5f * sin((px + py) / (90f * k) - t * 1.1f)
                val e = s * s
                glow.color = ((.04f + .22f * e) * 255).toInt().coerceIn(0, 255) shl 24 or 0x00FFFFFF
                c.drawCircle(px, py, k * (1.5f + 1.3f * e), glow)
            }
            glow.shader = null
            c.restore()
            scheduleSelf(tick, SystemClock.uptimeMillis() + 40)
        }
    }
    override fun setAlpha(a: Int) { paint.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { paint.colorFilter = f }
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
    companion object {
        var reduceMotion = false
        fun card(color: String, radius: Int): Drawable = android.graphics.drawable.GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = radius * 3f }
    }
}

/** شريط التبويب السائل: نتوء أبيض وقطرة ماء واحدة تتبع التبويب بنابضين، والذيل يتأخر فتتمدد القطرة ثم تلتئم. */
class LiquidNav(ctx: Context, private val labels: List<String>, private val icons: List<Int>, private var selected: Int, private var accent: Int = Color.parseColor(Tokens.ACCENT), private val tones: List<Pair<Int, Int>>? = null, private val delay: Long = 240L, private val accents: List<Int>? = null, private val onTab: (Int) -> Unit) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val reduce = android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; setShadowLayer(10 * d, 0f, -2 * d, 0x1A141E37) }
    private val drop = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private var going = false
    private val rect = RectF()
    private val hump = Path()
    private val blob = Path()
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 11 * d; typeface = ctx.resources.getFont(R.font.plex_semibold) }
    private val icon = icons.map { ctx.getDrawable(it)!!.mutate() }
    private val owl = ctx.getDrawable(R.drawable.ic_owl_nav)!!.mutate()
    private val grey = Color.parseColor("#8B93A3")
    private var cx = 0f; private var tx = 0f; private var vx = 0f; private var vt = 0f
    /** ارتفاع كل رمز نحو القطرة: 0 في مكانه، 1 في وسطها. */
    private val rise = FloatArray(labels.size)
    /** لون القطرة ينتقل بالتدريج من لون القسم السابق. */
    private var from = accent; private var mix = 1f
    private val shown get() = if (mix >= 1f) accent else ColorUtils.blend(from, accent, mix)
    /** موضع الورقة أثناء السحب بالإصبع، وسالب حين لا سحب. */
    private var drag = -1f
    private var last = 0L; private var running = false
    init { setWillNotDraw(false) }
    private fun centre(i: Int) = width * (1 - (i + .5f) / labels.size)
    private fun near(i: Int) = 1 - min(1f, abs(centre(i) - cx) / (44 * d))
    private val goal get() = if (drag >= 0f) width * (1 - (drag + .5f) / labels.size) else centre(selected)

    /** يحدّد التبويب المختار من الخارج، ويغيّر لون القطرة. */
    fun select(i: Int, color: Int? = null) {
        if (color != null && color != accent) { from = shown; accent = color; mix = 0f }
        selected = i; start(); invalidate()
    }
    /** القطرة تتبع الإصبع أثناء سحب الورقة؛ قيمة سالبة تنهي السحب. */
    fun follow(pos: Float) { drag = if (pos < 0f) -1f else pos.coerceIn(0f, labels.size - 1f); start() }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (84 * d).toInt())
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { adopt(); start() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); adopt(); start() }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); Choreographer.getInstance().removeFrameCallback(frame); running = false; drag = -1f }

    /** يكمل من مكان القطرة في الشريط السابق، فلا تقفز ولا تعيد حركتها عند فتح صفحة أو إغلاقها. */
    private fun adopt() {
        if (width == 0) return
        if (lastF < 0f || lastRise.size != rise.size) { cx = goal; tx = goal; for (i in rise.indices) rise[i] = near(i); return }
        cx = lastF * width; tx = lastTail * width; vx = lastV; vt = lastTv; lastRise.copyInto(rise)
        if (lastColor != accent) { from = lastColor; mix = 0f }
    }
    private fun remember() { if (width == 0) return; lastF = cx / width; lastTail = tx / width; lastV = vx; lastTv = vt; lastRise = rise.copyOf(); lastColor = shown }
    private fun settle() { cx = goal; tx = goal; vx = 0f; vt = 0f; mix = 1f; for (i in rise.indices) rise[i] = aim(i); remember() }
    private fun aim(i: Int) = if (i == selected || drag >= 0f) near(i) else 0f

    private fun start() {
        if (width == 0 || !isAttachedToWindow) return
        if (reduce) { settle(); invalidate(); return }
        if (!running) { running = true; last = 0L; Choreographer.getInstance().postFrameCallback(frame) }
    }
    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(t: Long) {
            val dt = if (last == 0L) .016f else min(.032f, (t - last) / 1e9f); last = t
            val goal = goal
            repeat(4) { val h = dt / 4; vx += (210 * (goal - cx) - 24 * vx) * h; cx += vx * h; vt += (130 * (goal - tx) - 20 * vt) * h; tx += vt * h }
            // الذيل لا يطول أكثر من هذا، حتى في القفزة من أول تبويب إلى آخره
            if (abs(tx - cx) > TAIL * d) { tx = cx + sign(tx - cx) * TAIL * d; vt = vx }
            mix = min(1f, mix + dt / .28f)
            var calm = mix >= 1f
            for (i in rise.indices) { val a = aim(i); rise[i] += (a - rise[i]) * (1 - exp(-dt * 20)); if (abs(a - rise[i]) > .01f) calm = false }
            val rest = calm && abs(goal - cx) + abs(goal - tx) < .3f * d && abs(vx) + abs(vt) < 3f * d
            if (rest) settle() else remember()
            invalidate()
            if (rest) running = false else Choreographer.getInstance().postFrameCallback(this)
        }
    }
    /** الشكل «أ»: شريط أبيض مسطّح، رموز نظيفة، والمختار داخل كبسولة بلون القسم. */
    private fun drawFlat(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val k = d
        rect.set(0f, 12 * k, w, h); c.drawRect(rect, white)
        val cyp = 38 * k; val pw = 50 * k; val ph = 34 * k
        val stretch = min(1f, abs(cx - tx) / (80 * k))
        rect.set(cx - pw / 2 - 6 * k * stretch, cyp - ph / 2, cx + pw / 2 + 6 * k * stretch, cyp + ph / 2); c.drawRoundRect(rect, ph / 2, ph / 2, drop)
        for (i in labels.indices) {
            val ix = centre(i); val near = (1 - min(1f, abs(ix - cx) / (50 * k))).coerceIn(0f, 1f)
            val sz = (23 * k).toInt(); val dr = icon[i]
            dr.setBounds((ix - sz / 2).toInt(), (cyp - sz / 2).toInt(), (ix + sz / 2).toInt(), (cyp + sz / 2).toInt())
            dr.setTint(ColorUtils.blend(Color.parseColor("#8B93A3"), Color.WHITE, near)); dr.draw(c)
            txt.color = if (i == selected) accent else Color.parseColor("#8B93A3")
            c.drawText(labels[i], ix, h - 12 * k, txt)
        }
    }

    /** قطرة ماء واحدة: رأس مدوّر وذيل أصغر، والجانبان يمسّان الدائرتين فلا يظهر سنّ ولا وصلة ولا شقّ. */
    private fun shapeDrop(hx: Float, y: Float, hr: Float, tx: Float, tr: Float, lag: Float) {
        blob.rewind()
        val gap = abs(tx - hx)
        if (gap <= hr - tr + .5f) { blob.addCircle(hx, y, hr, Path.Direction.CW); return }
        val pi = PI.toFloat(); val sg = sign(tx - hx)
        val a = acos(((hr - tr) / gap).coerceIn(-1f, 1f)); val bend = .06f * lag
        val ah = a - bend; val at = a + bend
        val hpx = hx + sg * hr * cos(ah); val hpy = hr * sin(ah); val tpx = tx + sg * tr * cos(at); val tpy = tr * sin(at)
        val len = .36f * hypot(tpx - hpx, tpy - hpy); val degH = ah * 180 / pi; val degT = at * 180 / pi
        blob.moveTo(hpx, y - hpy)
        blob.cubicTo(hpx + sg * len * sin(ah), y - hpy + len * cos(ah), tpx - sg * len * sin(at), y - tpy - len * cos(at), tpx, y - tpy)
        rect.set(tx - tr, y - tr, tx + tr, y + tr); blob.arcTo(rect, if (sg > 0) -degT else 180 + degT, sg * 2 * degT, false)
        blob.cubicTo(tpx - sg * len * sin(at), y + tpy + len * cos(at), hpx + sg * len * sin(ah), y + hpy - len * cos(ah), hpx, y + hpy)
        rect.set(hx - hr, y - hr, hx + hr, y + hr); blob.arcTo(rect, if (sg > 0) degH else 180 - degH, sg * (360 - 2 * degH), false)
        blob.close()
    }

    override fun onDraw(c: Canvas) {
        if (tones != null) { drawFlat(c); return }
        val w = width.toFloat(); val h = height.toFloat(); val k = d
        val top = 30 * k; val s = min(1f, abs(vx) / (900f * k)); val lag = min(1f, abs(cx - tx) / (TAIL * k))
        val bw = (62 + 14 * s) * k; val bh = (23 - 6 * s) * k; val m = cx + (tx - cx) * .18f
        hump.rewind(); hump.moveTo(0f, h); hump.lineTo(0f, top)
        var x = 0f
        while (x <= w) { val u = abs(x - m) / bw; hump.lineTo(x, top - if (u < 1) bh * (.5f + .5f * cos(PI.toFloat() * u)) else 0f); x += 3f }
        hump.lineTo(w, top); hump.lineTo(w, h); hump.close(); c.drawPath(hump, white)
        // القطرة تنزل وتصعد مع النتوء، فلا تخرج منه وهي مسرعة
        val cy = top - bh + 19 * k; val tint = shown
        shapeDrop(cx, cy, (24 - 3 * lag) * k, tx, (23 - 16 * lag) * k, lag)
        drop.color = tint; c.drawPath(blob, drop)
        for (i in labels.indices) {
            val ix = centre(i); val iy = 48 * k + (cy - 48 * k) * rise[i]
            if (i == 0) {
                val o = 15 * k; owl.setBounds((ix - o).toInt(), (iy - o).toInt(), (ix + o).toInt(), (iy + o).toInt()); owl.alpha = (150 + 105 * rise[i]).toInt(); owl.draw(c)
            } else {
                // الرمز أبيض داخل القطرة ورمادي خارجها، فلا يختفي نصفه على الشريط الأبيض
                val o = 12 * k; val dr = icon[i]; dr.setBounds((ix - o).toInt(), (iy - o).toInt(), (ix + o).toInt(), (iy + o).toInt())
                c.save(); c.clipOutPath(blob); dr.setTint(grey); dr.draw(c); c.restore()
                c.save(); c.clipPath(blob); dr.setTint(Color.WHITE); dr.draw(c); c.restore()
            }
            txt.color = ColorUtils.blend(grey, tint, rise[i])
            c.drawText(labels[i], ix, h - 14 * k, txt)
        }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) { val i = ((1 - e.x / width) * labels.size).toInt().coerceIn(0, labels.size - 1); if (i != selected && !going) { going = true; select(i, accents?.getOrNull(i)); if (delay <= 0) { going = false; onTab(i) } else postDelayed({ going = false; onTab(i) }, delay) } }
        return true
    }
    private companion object {
        const val TAIL = 50f
        /** آخر حالة للقطرة، مشتركة بين كل الأشرطة (نسبةً إلى العرض). */
        var lastF = -1f; var lastTail = 0f; var lastV = 0f; var lastTv = 0f; var lastColor = 0; var lastRise = FloatArray(0)
    }
}

internal object ColorUtils { fun blend(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()) }
