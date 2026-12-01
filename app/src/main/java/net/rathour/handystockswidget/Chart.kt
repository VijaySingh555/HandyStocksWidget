package net.rathour.handystockswidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface

/** Draws the price chart into a Bitmap, because widgets can only show images. */
object Chart {
    fun draw(
        values: List<Double>,
        w: Int,
        h: Int,
        density: Float,
        lineColor: Int,
        textColor: Int,
        caption: String
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (values.size < 2) {
            return bmp
        }
        val cv = Canvas(bmp)
        var lo = values.minOrNull() ?: 0.0
        var hi = values.maxOrNull() ?: 1.0
        if (hi - lo < 1e-9) {
            hi += 1.0
            lo -= 1.0
        }
        val pad = 3f * density
        val plotH = h - 2f * pad
        val wf = w.toFloat()
        val n = values.size

        val line = Paint(Paint.ANTI_ALIAS_FLAG)
        line.style = Paint.Style.STROKE
        line.strokeWidth = 1.8f * density
        line.strokeJoin = Paint.Join.ROUND
        line.strokeCap = Paint.Cap.ROUND
        line.color = lineColor

        val rgb = lineColor and 0x00FFFFFF
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.style = Paint.Style.FILL
        fill.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            rgb or (0x70 shl 24), rgb,
            Shader.TileMode.CLAMP
        )

        val dim = (textColor and 0x00FFFFFF) or (0x70 shl 24)
        val dash = Paint(Paint.ANTI_ALIAS_FLAG)
        dash.style = Paint.Style.STROKE
        dash.strokeWidth = 1f * density
        dash.color = dim
        dash.pathEffect = DashPathEffect(floatArrayOf(5f * density, 5f * density), 0f)

        val text = Paint(Paint.ANTI_ALIAS_FLAG)
        text.color = dim
        text.textSize = 10f * density
        text.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)

        val path = Path()
        for (i in 0 until n) {
            val x = wf * i / (n - 1).toFloat()
            val y = pad + ((hi - values[i]) / (hi - lo)).toFloat() * plotH
            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        val area = Path(path)
        area.lineTo(wf, h.toFloat())
        area.lineTo(0f, h.toFloat())
        area.close()
        cv.drawPath(area, fill)

        val top = Path()
        top.moveTo(0f, pad)
        top.lineTo(wf, pad)
        cv.drawPath(top, dash)
        val bottom = Path()
        bottom.moveTo(0f, h - pad)
        bottom.lineTo(wf, h - pad)
        cv.drawPath(bottom, dash)

        cv.drawPath(path, line)

        text.textAlign = Paint.Align.RIGHT
        cv.drawText(Fmt.num(hi), wf - 3f * density, pad + 12f * density, text)
        cv.drawText(Fmt.num(lo), wf - 3f * density, h - pad - 4f * density, text)
        text.textAlign = Paint.Align.LEFT
        cv.drawText(caption, 4f * density, h - pad - 4f * density, text)
        return bmp
    }
}
