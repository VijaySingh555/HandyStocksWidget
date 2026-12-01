package net.rathour.handystockswidget

import java.util.Locale

object Fmt {
    fun num(v: Double): String {
        val a = Math.abs(v)
        val d = if (a >= 1.0 || a == 0.0) 2 else 4
        return String.format(Locale.UK, "%." + d + "f", v)
    }

    private fun isPence(cur: String): Boolean =
        cur == "GBp" || cur == "GBX" || cur == "GBx"

    fun price(v: Double, cur: String): String {
        return when {
            isPence(cur) -> num(v) + "p"
            cur == "GBP" -> "£" + num(v)
            cur == "USD" -> "\$" + num(v)
            cur == "EUR" -> "€" + num(v)
            cur.isEmpty() -> num(v)
            else -> num(v) + " " + cur
        }
    }

    /** A change amount with a sign, in pence if the quote is in pence. */
    fun signed(v: Double, cur: String): String {
        val sign = if (v >= 0.0) "+" else ""
        val unit = if (isPence(cur)) "p" else ""
        return sign + num(v) + unit
    }

    fun pct(v: Double): String = String.format(Locale.UK, "%+.2f%%", v)

    fun rangeCaption(range: String, market: String): String {
        return when (range) {
            "1D" -> if (market == "crypto") "Last 24h" else "Last day"
            "1W" -> "Last week"
            "6M" -> "Last 6 months"
            "1Y" -> "Last year"
            else -> "Last month"
        }
    }
}
