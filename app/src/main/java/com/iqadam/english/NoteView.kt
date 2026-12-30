package com.iqadam.english

import android.content.Context
import android.graphics.*
import android.view.View

/** نوطة تمتلئ لونًا من الأسفل بقدر ما قُرئ من الكلمة أو الجملة. */
class NoteView(ctx: Context) : View(ctx) {
    var fill = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val note = Path().apply {
        val cw = Path.Direction.CW
        addOval(3.4f, 15f, 9.8f, 20.4f, cw); addOval(12.8f, 12.6f, 19.2f, 18f, cw)
        addRect(8f, 5f, 9.8f, 17.7f, cw); addRect(17.4f, 3f, 19.2f, 15.3f, cw)
        moveTo(8f, 5f); lineTo(19.2f, 2.4f); lineTo(19.2f, 6.4f); lineTo(8f, 9f); close()
    }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) / 24f
        c.translate((width - 24 * s) / 2, (height - 24 * s) / 2); c.scale(s, s)
        paint.color = Color.parseColor("#C3CAD8"); c.drawPath(note, paint)
        if (fill > 0f) {
            c.clipRect(0f, 20.4f - 18f * fill, 24f, 21f)
            paint.color = Color.parseColor("#3D5AF1"); c.drawPath(note, paint)
        }
    }
}
