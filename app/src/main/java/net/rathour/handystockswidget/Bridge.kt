package net.rathour.handystockswidget

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class Quote(
    val name: String,
    val exchange: String,
    val price: Double,
    val prev: Double?,
    val pct: Double?,
    val cur: String,
    val isOpen: Boolean,
    val asOf: Long
)

private data class Point(val t: Long, val v: Double)

/** Client for the HandyStocks price bridge on rathour.net. Call only from a background thread. */
object Bridge {
    private const val MAX_POINTS = 240

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    /** Turns what Vijay typed plus the market into the symbol the bridge expects. */
    fun symbol(sym: String, market: String): String {
        val s = sym.trim().uppercase(Locale.ROOT)
        return when (market) {
            "uk" -> if (s.endsWith(".L")) s else "$s.L"
            "crypto" -> if (s.contains("-")) s else "$s-USD"
            else -> s
        }
    }

    fun num(v: Any?): Double? {
        val d: Double? = when (v) {
            is Number -> v.toDouble()
            is String -> v.trim().replace("%", "").replace(",", "").toDoubleOrNull()
            else -> null
        }
        return if (d != null && d.isFinite()) d else null
    }

    private fun str(o: JSONObject, k: String): String {
        val v = o.opt(k)
        return if (v == null || v == JSONObject.NULL) "" else v.toString()
    }

    private fun get(c: Context, params: Map<String, String>): JSONObject {
        val base = Store.bridge(c).toHttpUrlOrNull()
            ?: throw Exception("Bridge address is not valid")
        val key = Store.key(c)
        if (key.isEmpty()) {
            throw Exception("No access key set. Open the app and add it.")
        }
        val b = base.newBuilder()
        for ((k, v) in params) {
            b.addQueryParameter(k, v)
        }
        b.addQueryParameter("key", key)
        val req = Request.Builder().url(b.build()).header("Accept", "application/json").build()
        return http.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: ""
            val o = try {
                JSONObject(text)
            } catch (e: Exception) {
                throw Exception("Reply was not JSON (HTTP " + resp.code + ")")
            }
            val status = str(o, "status")
            val code = num(o.opt("code")) ?: 0.0
            if (status == "error" || code >= 400.0 || !resp.isSuccessful) {
                val m = str(o, "message")
                throw Exception(if (m.isNotEmpty()) m else "Bridge error (HTTP " + resp.code + ")")
            }
            o
        }
    }

    /** The latest price. With gbp set, asks the bridge (v0.6 or later) to convert to pounds. */
    fun quote(c: Context, symbol: String, gbp: Boolean): Quote {
        val params = mutableMapOf("kind" to "quote", "provider" to "yahoo", "symbol" to symbol)
        if (gbp) {
            params["convert"] = "GBP"
        }
        val o = get(c, params)
        val price = num(o.opt("close")) ?: num(o.opt("price"))
            ?: throw Exception("No price in the reply for $symbol")
        val prev = num(o.opt("previous_close"))
        var pct = num(o.opt("percent_change"))
        if (pct == null && prev != null && prev != 0.0) {
            pct = (price - prev) / prev * 100.0
        }
        val io = o.opt("is_market_open")
        val open = io == true || io.toString().equals("true", true) || io.toString() == "1"
        val name = str(o, "name")
        val stamp = num(o.opt("timestamp")) ?: 0.0
        return Quote(
            if (name.isNotEmpty()) name else symbol,
            str(o, "exchange"),
            price,
            prev,
            pct,
            str(o, "currency"),
            open,
            stamp.toLong()
        )
    }

    private fun parseTime(s: String): Long {
        for (f in arrayOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")) {
            try {
                val sdf = SimpleDateFormat(f, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val d = sdf.parse(s)
                if (d != null) {
                    return d.time
                }
            } catch (e: Exception) {
                continue
            }
        }
        return 0L
    }

    private fun decimate(v: List<Double>): List<Double> {
        if (v.size <= MAX_POINTS) {
            return v
        }
        val step = Math.ceil(v.size.toDouble() / MAX_POINTS).toInt()
        val out = ArrayList<Double>()
        var i = 0
        while (i < v.size) {
            out.add(v[i])
            i += step
        }
        if ((v.size - 1) % step != 0) {
            out.add(v[v.size - 1])
        }
        return out
    }

    /** Closing prices for the window, oldest first, cut to the window by time and thinned to a drawable size. */
    fun series(c: Context, symbol: String, r: RangeDef, market: String, gbp: Boolean): List<Double> {
        val p = Ranges.request(r, market)
        val params = mutableMapOf(
            "kind" to "series",
            "provider" to "yahoo",
            "interval" to p.first,
            "n" to p.second.toString(),
            "symbol" to symbol
        )
        if (gbp) {
            params["convert"] = "GBP"
        }
        val o = get(c, params)
        val arr = o.optJSONArray("values") ?: throw Exception("No history in the reply")
        val rows = ArrayList<Point>()
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val cl = num(row.opt("close")) ?: continue
            val ts = num(row.opt("ts"))
            val t = if (ts != null) (ts * 1000.0).toLong() else parseTime(str(row, "datetime"))
            rows.add(Point(t, cl))
        }
        rows.sortBy { it.t }
        if (rows.size < 2) {
            throw Exception("Not enough history points")
        }
        var cut: List<Point> = rows
        if (r.windowSec > 0L) {
            val from = rows[rows.size - 1].t - r.windowSec * 1000L
            val inWindow = rows.filter { it.t >= from }
            cut = if (inWindow.size >= 2) inWindow else rows.takeLast(2)
        }
        return decimate(cut.map { it.v })
    }
}
