package com.iqadam.english

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** رسم الصوت أعمدةً، ويغمق ما سُمع منه أثناء التشغيل. */
class WaveView(ctx: Context, private val tint: Int) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var bars: FloatArray = FloatArray(COUNT); set(v) { field = v; invalidate() }
    /** ما سُمع من 0 إلى 1، وسالب حين لا يعمل شيء. */
    var heard = -1f; set(v) { field = v; invalidate() }

    override fun onDraw(c: Canvas) {
        val step = width / bars.size.toFloat(); val w = step * .55f
        bars.forEachIndexed { i, b ->
            val h = (height * b).coerceAtLeast(4 * d); val x = i * step + (step - w) / 2
            paint.color = tint; paint.alpha = if (heard < 0 || i <= heard * bars.size) 255 else 90
            c.drawRoundRect(x, (height - h) / 2, x + w, (height + h) / 2, w / 2, w / 2, paint)
        }
    }
    companion object { const val COUNT = 44 }
}
