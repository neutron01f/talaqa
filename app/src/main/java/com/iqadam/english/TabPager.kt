package com.iqadam.english

import android.animation.ValueAnimator
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.roundToInt

/** صفحات التبويبات الخمس كشريط واحد أفقي: تُسحب بالإصبع أو تُختار من الشريط السفلي. اليمين = الصفحة 0. */
class TabPager(ctx: Context, private val count: Int, private val onSettle: (Int) -> Unit, private val onNear: (Int) -> Unit, private val onDrag: (Float) -> Unit = {}) : FrameLayout(ctx) {
    val holders = List(count) { FrameLayout(ctx).also { addView(it, LayoutParams(-1, -1)) } }
    var pos = 0f; private set
    private var anim: ValueAnimator? = null
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var downX = 0f; private var downY = 0f; private var dragging = false; private var startPos = 0f
    private var vt: VelocityTracker? = null
    private var near = 0
    /** الصفحة المقصودة أثناء الحركة، وسالبة أثناء السحب بالإصبع. */
    private var aim = -1
    /** قفزة بعيدة: تنزلق الصفحتان المعنيتان فقط (بلا مرور على الصفحات الوسطى). */
    private var farFrom = -1; private var farTo = -1; private var farT = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { apply() }

    private fun apply() {
        val w = width.toFloat()
        if (farFrom >= 0) {
            val sg = if (farTo > farFrom) 1f else -1f
            holders.forEachIndexed { k, h ->
                when (k) {
                    farFrom -> { h.translationX = sg * farT * w; h.visibility = VISIBLE }
                    farTo -> { h.translationX = sg * (farT - 1f) * w; h.visibility = VISIBLE }
                    else -> h.visibility = INVISIBLE
                }
            }
            return
        }
        holders.forEachIndexed { k, h ->
            h.translationX = (pos - k) * w
            h.visibility = if (abs(pos - k) < 1.02f) VISIBLE else INVISIBLE
        }
        turn(if (aim >= 0) aim else pos.roundToInt().coerceIn(0, count - 1))
    }
    private fun turn(i: Int) { if (i != near) { near = i; onNear(i) } }

    /** يقفز إلى الصفحة بلا حركة ولا استدعاء. */
    fun jump(i: Int) { anim?.cancel(); farFrom = -1; pos = i.toFloat(); near = i; aim = i; apply() }

    fun goTo(i: Int, animate: Boolean = true) {
        anim?.cancel(); farFrom = -1; aim = i; turn(i)
        if (animate && width > 0 && abs(pos - i) > 1.05f) {
            val from = pos.roundToInt().coerceIn(0, count - 1)
            if (from != i) {
                farFrom = from; farTo = i; farT = 0f; apply()
                anim = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 320; interpolator = DecelerateInterpolator(1.5f)
                    addUpdateListener { farT = it.animatedValue as Float; apply() }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        private var cancelled = false
                        override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
                        override fun onAnimationEnd(a: android.animation.Animator) { if (!cancelled) { farFrom = -1; pos = i.toFloat(); apply(); onSettle(i) } }
                    })
                    start()
                }
                return
            }
        }
        if (!animate || width == 0) { pos = i.toFloat(); apply(); onSettle(i); return }
        if (abs(pos - i) < .001f) { onSettle(i); return }
        anim = ValueAnimator.ofFloat(pos, i.toFloat()).apply {
            duration = (260 + 90 * abs(pos - i)).toLong().coerceAtMost(520); interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { pos = it.animatedValue as Float; apply() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
                override fun onAnimationEnd(a: android.animation.Animator) { if (!cancelled) { pos = i.toFloat(); apply(); onSettle(i) } }
            })
            start()
        }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; dragging = false; vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e) }
            MotionEvent.ACTION_MOVE -> {
                vt?.addMovement(e)
                val dx = e.x - downX; val dy = e.y - downY
                if (!dragging && abs(dx) > slop * 1.5f && abs(dx) > abs(dy) * 1.6f) {
                    dragging = true; anim?.cancel(); aim = -1; if (farFrom >= 0) { farFrom = -1; pos = farTo.toFloat(); apply() }; startPos = pos; downX = e.x
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
        }
        return dragging
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        vt?.addMovement(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (dragging && width > 0) {
                var p = startPos + (e.x - downX) / width
                if (p < 0f) p *= .35f else if (p > count - 1) p = (count - 1) + (p - (count - 1)) * .35f
                pos = p; apply(); onDrag(p.coerceIn(0f, count - 1f))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                vt?.computeCurrentVelocity(1000)
                val vx = vt?.xVelocity ?: 0f
                val target = (if (abs(vx) > 700f) (if (vx > 0) Math.ceil(pos.toDouble() - .001) else Math.floor(pos.toDouble() + .001)) else Math.round(pos).toDouble()).toInt().coerceIn(0, count - 1)
                onDrag(-1f)
                // الإصبع إلى اليمين يزيد الرقم (الصفحة التالية على اليسار)
                goTo(target, true)
            }
        }
        return true
    }
}
