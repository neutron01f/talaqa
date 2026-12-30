package com.iqadam.english

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Choreographer
import android.view.View
import android.view.ViewOutlineProvider
import kotlin.math.*

/**
 * دائرة بيضاء بداخلها نقاط زرقاء تتنفّس وتدور ببطء؛ تظهر وتختفي بنعومة مع تشغيل الصوت.
 * الحركة تعمل فقط أثناء الظهور، وتتوقف تمامًا بعد الاختفاء.
 */
class SpeakOrb(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accent = Color.parseColor(Tokens.ACCENT)
    var docked = false
    private var target = 0f
    private var level = 0f
    private var t = 0f
    private var last = 0L
    private var running = false
    private var frames = 0
    private val reduce = android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    init {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        outlineProvider = ViewOutlineProvider.BACKGROUND
        elevation = 10 * d
        visibility = INVISIBLE
    }

    fun setActive(on: Boolean) {
        target = if (on) 1f else if (docked) .0f else 0f
        if (on || docked) visibility = VISIBLE
        start()
    }

    override fun onDetachedFromWindow() { Choreographer.getInstance().removeFrameCallback(frame); running = false; super.onDetachedFromWindow() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (docked || target > 0f) start() }

    private fun start() { if (!running) { running = true; last = 0L; Choreographer.getInstance().postFrameCallback(frame) } }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(now: Long) {
            val dt = if (last == 0L) .016f else min(.05f, (now - last) / 1e9f); last = now
            t += dt * (if (docked) .35f + .65f * level else 1f)
            level += (target - level) * min(1f, dt * 4.2f)
            if (docked) { scaleX = 1f + .05f * level; scaleY = scaleX; frames++; if (target == 0f && frames % 3 != 0) { Choreographer.getInstance().postFrameCallback(this); return } }
            else { scaleX = .82f + .18f * level; scaleY = scaleX; alpha = level }
            invalidate()
            if (!docked && target == 0f && level < .01f) { level = 0f; visibility = INVISIBLE; running = false; return }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** كرة النقاط كما في التصميم المرجعي (ترتيب لولبي منتظم، النقاط تكبر نحو أسفل اليمين)، ومسح رادار يدور بسرعة ثابتة تضيء النقاط خلفه. */
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val big = min(width, height) / 2f * .80f
        val n = 110; val twoPi = (2 * Math.PI).toFloat()
        val beam = if (reduce) 0f else (t * 2.1f) % twoPi
        // نبض مثل الكلام: ضربتان قصيرتان ثم هدوء، يكبّران الكرة ويفتحان توزيع النقاط قليلًا
        val a1 = max(0f, sin(t * 6.4f)); val a2 = max(0f, sin(t * 6.4f + 1.25f))
        val pulse = if (reduce) 0f else (a1.pow(5) * .7f + a2.pow(8) * .3f)
        val spread = 1f + .05f * pulse
        dot.color = Color.parseColor("#3D5AF1")
        for (i in 1..n) {
            val rn = sqrt(i.toFloat() / n)
            val ang = i * 2.39996f
            val x = cx + cos(ang) * rn * big * spread; val y = cy + sin(ang) * rn * big * spread
            val lean = .5f + .5f * cos(ang - .85f)
            val base = d * (.7f + 3.0f * (.3f + .7f * lean) * rn.pow(.7f))
            var delta = (beam - ang) % twoPi; if (delta < 0) delta += twoPi
            // النقطة تظهر لحظة مرور الرادار ثم تخفت تدريجيًا حتى يعود فيضيئها
            val glowAmt = if (reduce) .6f else exp(-delta * .85f)
            dot.alpha = (255 * (.04f + .96f * glowAmt)).toInt().coerceIn(0, 255)
            c.drawCircle(x, y, base * (.7f + .5f * glowAmt) * (1f + .28f * pulse), dot)
        }
    }
}

/** خلفية شريط الصوت: سطح زجاجي متدرج تمتزج فيه هالات الدوائر الثلاث بدل بطاقة بيضاء جامدة. */
class GlowBarDrawable : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    override fun draw(c: Canvas) {
        val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat()
        clip.reset(); clip.addRoundRect(0f, 0f, w, h, h / 2f, h / 2f, Path.Direction.CW)
        c.save(); c.clipPath(clip)
        p.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf(0xFFF7F8FF.toInt(), 0xFFE3E2FF.toInt(), 0xFFCFE3FF.toInt()), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        fun halo(x: Float, r: Float, col: Int) { p.shader = RadialGradient(x, h / 2f, r, intArrayOf(col, col and 0x00FFFFFF), null, Shader.TileMode.CLAMP); c.drawCircle(x, h / 2f, r, p) }
        halo(w * .5f, h * 1.0f, 0xCCFFFFFF.toInt())
        halo(w * .86f, h * .9f, 0x663D5AF1)
        halo(w * .14f, h * .7f, 0x88FFFFFF.toInt())
        p.shader = null; c.restore()
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
