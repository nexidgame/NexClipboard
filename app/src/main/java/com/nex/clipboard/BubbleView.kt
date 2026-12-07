package com.nex.clipboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.View

/** Bubble bulat; isSend = tombol Kirim (ungu, ikon pesawat kertas). */
class BubbleView(c: Context, private val color: Int, private val label: String, private val isSend: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val cx = w / 2f
        val r = w / 2f - Ui.dp(context, 4)
        p.style = Paint.Style.FILL
        p.color = color
        p.setShadowLayer(Ui.dp(context, 3).toFloat(), 0f, Ui.dp(context, 1).toFloat(), 0x66000000)
        cv.drawCircle(cx, cx, r, p)
        p.clearShadowLayer()
        p.color = 0xFFFFFFFF.toInt()
        if (isSend) {
            val u = r / 22f
            path.reset()
            path.moveTo(cx - 10 * u, cx - 9 * u)
            path.lineTo(cx + 11 * u, cx)
            path.lineTo(cx - 10 * u, cx + 9 * u)
            path.lineTo(cx - 6 * u, cx)
            path.close()
            cv.drawPath(path, p)
        } else {
            p.textAlign = Paint.Align.CENTER
            p.typeface = Typeface.DEFAULT_BOLD
            p.textSize = r * 0.9f
            cv.drawText(label, cx, cx - (p.ascent() + p.descent()) / 2f, p)
        }
    }
}
