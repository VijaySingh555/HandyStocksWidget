package net.rathour.handystockswidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds the widget's RemoteViews from the stored config and cached quote. No network here. */
object Updater {
    const val ACTION_REFRESH = "net.rathour.handystockswidget.REFRESH"
    const val ACTION_CYCLE = "net.rathour.handystockswidget.CYCLE"
    private const val ACTION_CONFIGURE = "net.rathour.handystockswidget.CONFIGURE"

    // Heights of the fixed parts of the layout in dp: padding, header, price row, chart margins, footer.
    private const val FIXED_HEIGHT_DP = 100
    private const val FIXED_WIDTH_DP = 16
    private const val MIN_CHART_HEIGHT_DP = 48

    private class Palette(
        val bg: Int,
        val primary: Int,
        val secondary: Int,
        val up: Int,
        val down: Int,
        val panel: Int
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
        val panel = when {
            theme == "transparent" -> 0x33000000
            dark -> 0xFF0F120F.toInt()
            else -> 0xFFE3E9E3.toInt()
        }
        return if (dark) {
            Palette(bg, 0xFFFFFFFF.toInt(), 0xFF9AA39A.toInt(), 0xFF3BEA6B.toInt(), 0xFFFF6B6B.toInt(), panel)
        } else {
            Palette(bg, 0xFF111611.toInt(), 0xFF5B665B.toInt(), 0xFF1B7F3A.toInt(), 0xFFC62828.toInt(), panel)
        }
    }

    private fun broadcastIntent(c: Context, id: Int, action: String, slot: Int): PendingIntent {
        val i = Intent(c, StockWidgetProvider::class.java)
        i.action = action
        i.data = Uri.parse("handystocks://" + slot + "/" + id)
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        return PendingIntent.getBroadcast(
            c,
            id * 10 + slot,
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
            id * 10 + 5,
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
        val chartWDp = wDp - FIXED_WIDTH_DP
        val chartHDp = hDp - FIXED_HEIGHT_DP
        if (chartWDp < 60 || chartHDp < MIN_CHART_HEIGHT_DP) {
            return null
        }
        val d = c.resources.displayMetrics.density
        val wPx = Math.min((chartWDp * d).toInt(), 900)
        val hPx = Math.min((chartHDp * d).toInt(), 500)
        return Pair(wPx, hPx)
    }

    private fun clock(seconds: Long): String {
        if (seconds <= 0L) {
            return "--"
        }
        return SimpleDateFormat("HH:mm z", Locale.UK).format(Date(seconds * 1000L))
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
        rv.setTextColor(R.id.updated, pal.secondary)
        rv.setInt(R.id.btn_range, "setColorFilter", pal.secondary)
        rv.setInt(R.id.btn_config, "setColorFilter", pal.secondary)
        rv.setInt(R.id.btn_refresh, "setColorFilter", pal.secondary)
        rv.setOnClickPendingIntent(R.id.root, broadcastIntent(c, id, ACTION_REFRESH, 1))
        rv.setOnClickPendingIntent(R.id.btn_refresh, broadcastIntent(c, id, ACTION_REFRESH, 2))
        rv.setOnClickPendingIntent(R.id.btn_range, broadcastIntent(c, id, ACTION_CYCLE, 3))
        rv.setOnClickPendingIntent(R.id.btn_config, configIntent(c, id))

        if (cfg == null) {
            rv.setTextViewText(R.id.name, "HandyStocks")
            rv.setTextViewText(R.id.price, "--")
            rv.setTextViewText(R.id.change, "")
            rv.setTextViewText(R.id.status, "Tap the gear to choose a symbol")
            rv.setTextViewText(R.id.updated, "")
            rv.setViewVisibility(R.id.chart, View.GONE)
            mgr.updateAppWidget(id, rv)
            return
        }

        val cache = Store.cache(c, id)
        if (cache == null || !cache.has("price")) {
            rv.setTextViewText(R.id.name, cfg.sym)
            rv.setTextViewText(R.id.price, "--")
            rv.setTextViewText(R.id.change, "")
            rv.setTextViewText(R.id.updated, "")
            val err = cache?.optString("error", "") ?: ""
            if (status == null && err.isNotEmpty()) {
                rv.setTextColor(R.id.status, pal.down)
                rv.setTextViewText(R.id.status, err)
            } else {
                rv.setTextViewText(R.id.status, status ?: "Loading...")
            }
            rv.setViewVisibility(R.id.chart, View.GONE)
            mgr.updateAppWidget(id, rv)
            return
        }

        val price = cache.optDouble("price", Double.NaN)
        val cur = cache.optString("cur", "")
        val rangeId = cache.optString("range", "")
        val shown: RangeDef? = if (rangeId.isNotEmpty()) Ranges.byId(rangeId) else null
        val base: Double? = if (cache.has("base")) cache.optDouble("base") else null

        // The change is measured over the window being shown, as in the example widget.
        // Without history it falls back to the change since the previous close.
        var chg: Double? = null
        var pctVal: Double? = null
        var tag = ""
        if (base != null && base != 0.0 && shown != null) {
            chg = price - base
            pctVal = chg / base * 100.0
            tag = shown.tag
        } else {
            val prev: Double? = if (cache.has("prev")) cache.optDouble("prev") else null
            if (prev != null && prev != 0.0) {
                chg = price - prev
                pctVal = chg / prev * 100.0
                tag = "today"
            }
        }
        val direction = pctVal ?: chg ?: 0.0
        val moveColor = if (direction >= 0.0) pal.up else pal.down

        val sp = SpannableStringBuilder()
        if (chg != null) {
            sp.append(Fmt.signed(chg, cur))
        }
        if (pctVal != null) {
            if (sp.isNotEmpty()) {
                sp.append(' ')
            }
            sp.append('(').append(Fmt.pct(pctVal)).append(')')
        }
        if (tag.isNotEmpty()) {
            if (sp.isNotEmpty()) {
                sp.append(' ')
            }
            val from = sp.length
            sp.append(tag)
            sp.setSpan(StyleSpan(Typeface.ITALIC), from, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sp.setSpan(RelativeSizeSpan(0.85f), from, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sp.setSpan(ForegroundColorSpan(pal.secondary), from, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val shownName = cache.optString("name", "")
        rv.setTextViewText(R.id.name, if (shownName.isNotEmpty()) shownName else cfg.sym)
        rv.setTextViewText(R.id.price, Fmt.price(price, cur))
        rv.setTextViewText(R.id.change, sp)
        rv.setTextColor(R.id.change, moveColor)

        val at = cache.optLong("at", 0L)
        val time = if (at > 0L) SimpleDateFormat("HH:mm", Locale.UK).format(Date(at)) else "--"
        rv.setTextViewText(R.id.updated, "last update: $time")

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
            rv.setTextViewText(R.id.status, err)
        } else {
            rv.setTextViewText(R.id.status, "As of " + clock(cache.optLong("asof", 0L)) + ". " + marketText + ".")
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
            val caption = if (shown != null) shown.caption else ""
            val bmp = Chart.draw(
                vals,
                size.first,
                size.second,
                c.resources.displayMetrics.density,
                moveColor,
                pal.primary,
                pal.panel,
                caption
            )
            rv.setImageViewBitmap(R.id.chart, bmp)
            rv.setViewVisibility(R.id.chart, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.chart, View.GONE)
        }
        mgr.updateAppWidget(id, rv)
    }
}
