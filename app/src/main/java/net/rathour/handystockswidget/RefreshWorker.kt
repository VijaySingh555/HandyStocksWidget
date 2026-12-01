package net.rathour.handystockswidget

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject

/** Fetches quotes and history for the widgets, off the main thread, then redraws them. */
class RefreshWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {

    override fun doWork(): Result {
        val c = applicationContext
        val only = inputData.getInt(KEY_ID, -1)
        val force = inputData.getBoolean(KEY_FORCE, false)
        val ids = if (only >= 0) intArrayOf(only) else Updater.widgetIds(c)
        for (id in ids) {
            try {
                refreshOne(c, id, force)
            } catch (e: Exception) {
                DLog.add(c, "Refresh crashed for widget $id: " + e.message)
            }
            Updater.render(c, id, null)
        }
        return Result.success()
    }

    private fun shouldSkip(c: Context, cfg: WidgetConfig, old: JSONObject?): Boolean {
        if (!Store.skipClosed(c) || cfg.market == "crypto" || old == null) {
            return false
        }
        if (!old.has("price") || old.optBoolean("open", true)) {
            return false
        }
        if (old.optString("error", "").isNotEmpty()) {
            return false
        }
        if (Ranges.normalize(old.optString("range", "")) != cfg.range) {
            return false
        }
        val age = System.currentTimeMillis() - old.optLong("at", 0L)
        return age < SKIP_WINDOW_MS
    }

    private fun refreshOne(c: Context, id: Int, force: Boolean) {
        val cfg = Store.config(c, id)
        if (cfg == null) {
            return
        }
        val old = Store.cache(c, id)
        if (!force && shouldSkip(c, cfg, old)) {
            DLog.add(c, "Skipped " + cfg.sym + " (market closed)")
            return
        }
        val symbol = Bridge.symbol(cfg.sym, cfg.market)
        val out = old ?: JSONObject()
        try {
            val q = Bridge.quote(c, symbol, cfg.gbp)
            out.put("name", q.name)
            out.put("exchange", q.exchange)
            out.put("price", q.price)
            if (q.prev != null) {
                out.put("prev", q.prev)
            } else {
                out.remove("prev")
            }
            if (q.pct != null) {
                out.put("pct", q.pct)
            } else {
                out.remove("pct")
            }
            out.put("cur", q.cur)
            out.put("open", q.isOpen)
            out.put("asof", q.asOf)
            out.put("at", System.currentTimeMillis())
            out.put("error", "")
            try {
                val def = Ranges.byId(cfg.range)
                val vals = Bridge.series(c, symbol, def, cfg.market, cfg.gbp)
                val arr = JSONArray()
                for (v in vals) {
                    arr.put(v)
                }
                out.put("series", arr)
                out.put("range", def.id)
                out.put("base", vals[0])
                DLog.add(c, "OK $symbol " + q.price + " " + q.cur + ", " + def.id + ": " + vals.size + " points")
            } catch (e: Exception) {
                out.put("error", "Chart failed: " + (e.message ?: "unknown error"))
                DLog.add(c, "History failed for $symbol (" + cfg.range + "): " + e.message)
            }
        } catch (e: Exception) {
            out.put("error", "Refresh failed: " + (e.message ?: "unknown error"))
            DLog.add(c, "FAILED $symbol: " + e.message)
        }
        Store.putCache(c, id, out)
    }

    companion object {
        const val KEY_ID = "id"
        const val KEY_FORCE = "force"
        private const val SKIP_WINDOW_MS = 6L * 60L * 60L * 1000L
    }
}
