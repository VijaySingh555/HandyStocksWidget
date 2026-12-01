package net.rathour.handystockswidget

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

data class WidgetConfig(
    val sym: String,
    val market: String,
    val range: String,
    val theme: String
)

object Store {
    const val DEFAULT_BRIDGE = "https://rathour.net/claude/handystocks/handystocks_quote.php"

    private fun prefs(c: Context): SharedPreferences =
        c.getSharedPreferences("handystocks", Context.MODE_PRIVATE)

    fun bridge(c: Context): String =
        prefs(c).getString("bridge", DEFAULT_BRIDGE) ?: DEFAULT_BRIDGE

    fun setBridge(c: Context, v: String) {
        prefs(c).edit().putString("bridge", v).apply()
    }

    fun key(c: Context): String = prefs(c).getString("key", "") ?: ""

    fun setKey(c: Context, v: String) {
        prefs(c).edit().putString("key", v).apply()
    }

    fun intervalMin(c: Context): Int = prefs(c).getInt("interval", 60)

    fun setIntervalMin(c: Context, v: Int) {
        prefs(c).edit().putInt("interval", v).apply()
    }

    fun skipClosed(c: Context): Boolean = prefs(c).getBoolean("skipClosed", true)

    fun setSkipClosed(c: Context, v: Boolean) {
        prefs(c).edit().putBoolean("skipClosed", v).apply()
    }

    fun config(c: Context, id: Int): WidgetConfig? {
        val s = prefs(c).getString("cfg_$id", null)
        if (s == null) {
            return null
        }
        return try {
            val o = JSONObject(s)
            WidgetConfig(
                o.optString("sym", ""),
                o.optString("market", "us"),
                o.optString("range", "1M"),
                o.optString("theme", "auto")
            )
        } catch (e: Exception) {
            null
        }
    }

    fun putConfig(c: Context, id: Int, cfg: WidgetConfig) {
        val o = JSONObject()
        o.put("sym", cfg.sym)
        o.put("market", cfg.market)
        o.put("range", cfg.range)
        o.put("theme", cfg.theme)
        prefs(c).edit().putString("cfg_$id", o.toString()).apply()
    }

    fun cache(c: Context, id: Int): JSONObject? {
        val s = prefs(c).getString("cache_$id", null)
        if (s == null) {
            return null
        }
        return try {
            JSONObject(s)
        } catch (e: Exception) {
            null
        }
    }

    fun putCache(c: Context, id: Int, o: JSONObject) {
        prefs(c).edit().putString("cache_$id", o.toString()).apply()
    }

    fun clearCache(c: Context, id: Int) {
        prefs(c).edit().remove("cache_$id").apply()
    }

    fun clear(c: Context, id: Int) {
        prefs(c).edit().remove("cache_$id").remove("cfg_$id").apply()
    }
}
