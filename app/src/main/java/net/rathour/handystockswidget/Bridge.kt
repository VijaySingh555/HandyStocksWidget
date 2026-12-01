package net.rathour.handystockswidget

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class Quote(
    val name: String,
    val exchange: String,
    val price: Double,
    val prev: Double?,
    val pct: Double?,
    val cur: String,
    val isOpen: Boolean
)

/** Client for the HandyStocks price bridge on rathour.net. Call only from a background thread. */
object Bridge {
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

    fun quote(c: Context, symbol: String): Quote {
        val o = get(c, mapOf("kind" to "quote", "provider" to "yahoo", "symbol" to symbol))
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
        return Quote(
            if (name.isNotEmpty()) name else symbol,
            str(o, "exchange"),
            price,
            prev,
            pct,
            str(o, "currency"),
            open
        )
    }

    private fun seriesParams(range: String, market: String): Pair<String, Int> {
        return when (range) {
            "1D" -> if (market == "crypto") Pair("1h", 24) else Pair("5min", 100)
            "1W" -> Pair("1h", 45)
            "6M" -> Pair("1day", 130)
            "1Y" -> Pair("1day", 252)
            else -> Pair("1day", 23)
        }
    }

    fun series(c: Context, symbol: String, range: String, market: String): List<Double> {
        val p = seriesParams(range, market)
        val o = get(
            c,
            mapOf(
                "kind" to "series",
                "provider" to "yahoo",
                "interval" to p.first,
                "n" to p.second.toString(),
                "symbol" to symbol
            )
        )
        val arr = o.optJSONArray("values") ?: throw Exception("No history in the reply")
        val rows = ArrayList<Pair<String, Double>>()
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            val cl = num(r.opt("close")) ?: continue
            rows.add(Pair(str(r, "datetime"), cl))
        }
        rows.sortBy { it.first }
        if (rows.size < 2) {
            throw Exception("Not enough history points")
        }
        return rows.map { it.second }
    }
}
