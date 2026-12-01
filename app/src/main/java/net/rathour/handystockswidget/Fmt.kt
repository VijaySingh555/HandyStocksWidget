package net.rathour.handystockswidget

import java.util.Locale

object Fmt {
    private fun fixed(v: Double, decimals: Int): String =
        String.format(Locale.UK, "%." + decimals + "f", v)

    /** A price or chart label: 2 decimals, or 4 for values under 1. */
    fun num(v: Double): String {
        val a = Math.abs(v)
        return fixed(v, if (a >= 1.0 || a == 0.0) 2 else 4)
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

    /** A change amount with a sign: 2 decimals, or 4 when it is under 0.01. In pence if the quote is. */
    fun signed(v: Double, cur: String): String {
        val sign = if (v >= 0.0) "+" else ""
        val unit = if (isPence(cur)) "p" else ""
        val a = Math.abs(v)
        return sign + fixed(v, if (a >= 0.01 || a == 0.0) 2 else 4) + unit
    }

    fun pct(v: Double): String = String.format(Locale.UK, "%+.2f%%", v)
}
