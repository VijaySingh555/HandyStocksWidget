package net.rathour.handystockswidget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

/** Small helpers so the two screens can be built in code in the HandyStocks look. */
object Ui {
    val CARD: Int = Color.parseColor("#161A16")
    val FIELD: Int = Color.parseColor("#232923")
    val GREEN: Int = Color.parseColor("#3BEA6B")
    val DIM: Int = Color.parseColor("#196E32")
    val SUB: Int = Color.parseColor("#9AA39A")

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density + 0.5f).toInt()

    private fun rounded(c: Context, color: Int, radiusDp: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = dp(c, radiusDp).toFloat()
        return d
    }

    fun addTo(parent: LinearLayout, v: View, topDp: Int) {
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(parent.context, topDp)
        parent.addView(v, lp)
    }

    fun card(c: Context, parent: LinearLayout): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        l.background = rounded(c, CARD, 16)
        l.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 16))
        addTo(parent, l, 12)
        return l
    }

    fun heading(c: Context, text: String): TextView {
        val t = TextView(c)
        t.text = text
        t.setTextColor(Color.WHITE)
        t.textSize = 17f
        t.typeface = Typeface.DEFAULT_BOLD
        return t
    }

    fun body(c: Context, text: String): TextView {
        val t = TextView(c)
        t.text = text
        t.setTextColor(SUB)
        t.textSize = 13f
        return t
    }

    fun field(c: Context, hint: String, secret: Boolean): EditText {
        val e = EditText(c)
        e.hint = hint
        e.setHintTextColor(SUB)
        e.setTextColor(Color.WHITE)
        e.textSize = 15f
        e.isSingleLine = true
        e.background = rounded(c, FIELD, 12)
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
        if (secret) {
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        } else {
            e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        return e
    }

    fun pill(c: Context, text: String, primary: Boolean): Button {
        val b = Button(c)
        b.text = text
        b.isAllCaps = false
        b.textSize = 14f
        b.stateListAnimator = null
        if (primary) {
            b.background = rounded(c, GREEN, 100)
            b.setTextColor(Color.BLACK)
        } else {
            b.background = rounded(c, FIELD, 100)
            b.setTextColor(GREEN)
        }
        return b
    }

    fun spinner(c: Context, items: List<String>): Spinner {
        val s = Spinner(c)
        val a = ArrayAdapter(c, android.R.layout.simple_spinner_item, items)
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        s.adapter = a
        s.background = rounded(c, FIELD, 12)
        s.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8))
        return s
    }
}
