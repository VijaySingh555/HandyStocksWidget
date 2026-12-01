package net.rathour.handystockswidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds the widget's RemoteViews from the stored config and cached quote. No network here. */
object Updater {
    const val ACTION_REFRESH = "net.rathour.handystockswidget.REFRESH"
    private const val ACTION_CONFIGURE = "net.rathour.handystockswidget.CONFIGURE"

    private class Palette(
        val bg: Int,
        val primary: Int,
        val secondary: Int,
        val up: Int,
        val down: Int
    )

    fun widgetIds(c: Context): IntArray {
        val mgr = AppWidgetManager.getInstance(c)
        return mgr.getAppWidgetIds(ComponentName(c, StockWidgetProvider::class.java))
    }

    fun renderAll(c: Context) {
        for (id in widgetIds(c)) {
            render(c, id, null)
        }
    }

    private fun palette(c: Context, theme: String): Palette {
        val mask = c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val night = mask == Configuration.UI_MODE_NIGHT_YES
        val dark = when (theme) {
            "dark", "transparent" -> true
            "light" -> false
            else -> night
        }
        val bg = when {
            theme == "transparent" -> R.drawable.bg_transparent
            dark -> R.drawable.bg_dark
            else -> R.drawable.bg_light
        }
        return if (dark) {
            Palette(bg, 0xFFFFFFFF.toInt(), 0xFF9AA39A.toInt(), 0xFF3BEA6B.toInt(), 0xFFFF6B6B.toInt())
        } else {
            Palette(bg, 0xFF111611.toInt(), 0xFF5B665B.toInt(), 0xFF1B7F3A.toInt(), 0xFFC62828.toInt())
        }
    }

    private fun refreshIntent(c: Context, id: Int): PendingIntent {
        val i = Intent(c, StockWidgetProvider::class.java)
        i.action = ACTION_REFRESH
        i.data = Uri.parse("handystocks://refresh/$id")
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        return PendingIntent.getBroadcast(
            c,
            id * 10 + 1,
            i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun configIntent(c: Context, id: Int): PendingIntent {
        val i = Intent(c, ConfigActivity::class.java)
        i.action = ACTION_CONFIGURE
        i.data = Uri.parse("handystocks://configure/$id")
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        return PendingIntent.getActivity(
            c,
            id * 10 + 2,
            i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /** Chart size in pixels for this widget's current size, or null if it is too small to fit one. */
    private fun chartSize(c: Context, mgr: AppWidgetManager, id: Int): Pair<Int, Int>? {
        val o = mgr.getAppWidgetOptions(id)
        val portrait = c.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val wDp = if (portrait) {
            o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        } else {
            o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250)
        }
        val hDp = if (portrait) {
            o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
        } else {
            o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        }
        val chartWDp = wDp - 24
        val chartHDp = hDp - 112
        if (chartWDp < 60 || chartHDp < 30) {
            return null
        }
        val d = c.resources.displayMetrics.density
        val wPx = Math.min((chartWDp * d).toInt(), 900)
        val hPx = Math.min((chartHDp * d).toInt(), 500)
        return Pair(wPx, hPx)
    }

    fun render(c: Context, id: Int, status: String?) {
        val mgr = AppWidgetManager.getInstance(c)
        val cfg = Store.config(c, id)
        val pal = palette(c, cfg?.theme ?: "auto")
        val rv = RemoteViews(c.packageName, R.layout.widget_stock)

        rv.setInt(R.id.root, "setBackgroundResource", pal.bg)
        rv.setTextColor(R.id.name, pal.primary)
        rv.setTextColor(R.id.price, pal.primary)
        rv.setTextColor(R.id.status, pal.secondary)
        rv.setInt(R.id.btn_refresh, "setColorFilter", pal.secondary)
        rv.setInt(R.id.btn_config, "setColorFilter", pal.secondary)
        rv.setOnClickPendingIntent(R.id.root, refreshIntent(c, id))
        rv.setOnClickPendingIntent(R.id.btn_refresh, refreshIntent(c, id))
        rv.setOnClickPendingIntent(R.id.btn_config, configIntent(c, id))

        if (cfg == null) {
            rv.setTextViewText(R.id.name, "HandyStocks")
            rv.setTextViewText(R.id.price, "--")
            rv.setTextViewText(R.id.change, "")
            rv.setTextViewText(R.id.status, "Tap the gear to choose a symbol")
            rv.setViewVisibility(R.id.chart, View.GONE)
            mgr.updateAppWidget(id, rv)
            return
        }

        val cache = Store.cache(c, id)
        if (cache == null || !cache.has("price")) {
            rv.setTextViewText(R.id.name, cfg.sym)
            rv.setTextViewText(R.id.price, "--")
            rv.setTextViewText(R.id.change, "")
            val err = cache?.optString("error", "") ?: ""
            if (status == null && err.isNotEmpty()) {
                rv.setTextColor(R.id.status, pal.down)
                rv.setTextViewText(R.id.status, "Refresh failed: $err")
            } else {
                rv.setTextViewText(R.id.status, status ?: "Loading...")
            }
            rv.setViewVisibility(R.id.chart, View.GONE)
            mgr.updateAppWidget(id, rv)
            return
        }

        val price = cache.optDouble("price", Double.NaN)
        val cur = cache.optString("cur", "")
        val prev: Double? = if (cache.has("prev")) cache.optDouble("prev") else null
        val pct: Double? = if (cache.has("pct")) cache.optDouble("pct") else null
        val abs: Double? = if (prev != null) {
            price - prev
        } else if (pct != null) {
            price - price / (1.0 + pct / 100.0)
        } else {
            null
        }
        val pctVal: Double? = if (pct != null) {
            pct
        } else if (prev != null && prev != 0.0) {
            (price - prev) / prev * 100.0
        } else {
            null
        }
        val direction = pctVal ?: abs ?: 0.0
        val moveColor = if (direction >= 0.0) pal.up else pal.down

        val sb = StringBuilder()
        if (abs != null) {
            sb.append(Fmt.signed(abs, cur))
        }
        if (pctVal != null) {
            if (sb.isNotEmpty()) {
                sb.append(' ')
            }
            sb.append('(').append(Fmt.pct(pctVal)).append(')')
        }

        val shownName = cache.optString("name", "")
        rv.setTextViewText(R.id.name, if (shownName.isNotEmpty()) shownName else cfg.sym)
        rv.setTextViewText(R.id.price, Fmt.price(price, cur))
        rv.setTextViewText(R.id.change, sb.toString())
        rv.setTextColor(R.id.change, moveColor)

        val at = cache.optLong("at", 0L)
        val time = if (at > 0L) SimpleDateFormat("HH:mm", Locale.UK).format(Date(at)) else "--"
        val err = cache.optString("error", "")
        val marketText = if (cfg.market == "crypto") {
            "Trading 24/7"
        } else if (cache.optBoolean("open", false)) {
            "Market open"
        } else {
            "Market closed"
        }
        if (status != null) {
            rv.setTextViewText(R.id.status, status)
        } else if (err.isNotEmpty()) {
            rv.setTextColor(R.id.status, pal.down)
            rv.setTextViewText(R.id.status, "Refresh failed: $err (last $time)")
        } else {
            rv.setTextViewText(R.id.status, "$marketText · updated $time")
        }

        val arr = cache.optJSONArray("series")
        val size = chartSize(c, mgr, id)
        if (arr != null && arr.length() >= 2 && size != null) {
            val vals = ArrayList<Double>()
            for (i in 0 until arr.length()) {
                val v = arr.optDouble(i, Double.NaN)
                if (!v.isNaN()) {
                    vals.add(v)
                }
            }
            val rangeKey = cache.optString("range", cfg.range)
            val bmp = Chart.draw(
                vals,
                size.first,
                size.second,
                c.resources.displayMetrics.density,
                moveColor,
                pal.primary,
                Fmt.rangeCaption(rangeKey, cfg.market)
            )
            rv.setImageViewBitmap(R.id.chart, bmp)
            rv.setViewVisibility(R.id.chart, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.chart, View.GONE)
        }
        mgr.updateAppWidget(id, rv)
    }
}
