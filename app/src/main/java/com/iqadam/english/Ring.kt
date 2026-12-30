package com.iqadam.english

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** حلقة تقدّم اليوم: عدد الخطوات المنجزة في وسطها. */
class Ring(context: Context, private val done: Int, private val total: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    override fun onDraw(canvas: Canvas) {
        val stroke = width * 0.11f
        box.set(stroke, stroke, width - stroke, height - stroke)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = stroke; paint.strokeCap = Paint.Cap.ROUND
        paint.color = 0x40FFFFFF; canvas.drawArc(box, 0f, 360f, false, paint)
        paint.color = Color.WHITE; canvas.drawArc(box, -90f, 360f * done / total.coerceAtLeast(1), false, paint)
        paint.style = Paint.Style.FILL; paint.textAlign = Paint.Align.CENTER; paint.textSize = width * 0.26f; paint.isFakeBoldText = true
        canvas.drawText("$done/$total", width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2, paint)
    }
}
