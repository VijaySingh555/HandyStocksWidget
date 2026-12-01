package net.rathour.handystockswidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
        panelColor: Int,
        caption: String
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val radius = 8f * density
        val rect = RectF(0f, 0f, wf, hf)

        val panel = Paint(Paint.ANTI_ALIAS_FLAG)
        panel.style = Paint.Style.FILL
        panel.color = panelColor
        cv.drawRoundRect(rect, radius, radius, panel)
        if (values.size < 2) {
            return bmp
        }

        var lo = values.minOrNull() ?: 0.0
        var hi = values.maxOrNull() ?: 1.0
        if (hi - lo < 1e-9) {
            hi += 1.0
            lo -= 1.0
        }
        // The dashed high and low lines sit inside a band at the top and bottom, so labels never meet the line.
        val band = 13f * density
        val yTop = band
        val yBottom = hf - band
        val plotH = yBottom - yTop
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
            0f, yTop, 0f, hf,
            rgb or (0x80 shl 24), rgb or (0x10 shl 24),
            Shader.TileMode.CLAMP
        )

        val dim = (textColor and 0x00FFFFFF) or (0x80 shl 24)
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
            val y = yTop + ((hi - values[i]) / (hi - lo)).toFloat() * plotH
            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        val area = Path(path)
        area.lineTo(wf, hf)
        area.lineTo(0f, hf)
        area.close()

        val clip = Path()
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        cv.save()
        cv.clipPath(clip)
        cv.drawPath(area, fill)
        cv.restore()

        val top = Path()
        top.moveTo(0f, yTop)
        top.lineTo(wf, yTop)
        cv.drawPath(top, dash)
        val bottom = Path()
        bottom.moveTo(0f, yBottom)
        bottom.lineTo(wf, yBottom)
        cv.drawPath(bottom, dash)

        cv.drawPath(path, line)

        text.textAlign = Paint.Align.RIGHT
        cv.drawText(Fmt.num(hi), wf - 6f * density, yTop - 3f * density, text)
        cv.drawText(Fmt.num(lo), wf - 6f * density, yBottom + 10f * density, text)
        text.textAlign = Paint.Align.LEFT
        cv.drawText(caption, 6f * density, yBottom + 10f * density, text)
        return bmp
    }
}
