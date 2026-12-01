package net.rathour.handystockswidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

class StockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            Updater.render(context, id, null)
            if (Store.config(context, id) != null && Store.cache(context, id) == null) {
                Scheduler.refreshNow(context, id)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        Updater.render(context, appWidgetId, null)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            Store.clear(context, id)
        }
    }

    override fun onEnabled(context: Context) {
        Scheduler.applyPeriodic(context)
    }

    override fun onDisabled(context: Context) {
        Scheduler.cancelPeriodic(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action != Updater.ACTION_REFRESH && action != Updater.ACTION_CYCLE) {
            return
        }
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            return
        }
        if (action == Updater.ACTION_REFRESH) {
            Updater.render(context, id, "Refreshing...")
            Scheduler.refreshNow(context, id)
            return
        }
        cycleRange(context, id)
    }

    /** The calendar icon: move to the next range in this widget's list and fetch it. */
    private fun cycleRange(context: Context, id: Int) {
        val cfg = Store.config(context, id)
        if (cfg == null) {
            return
        }
        val list = cfg.cycleList()
        if (list.isEmpty()) {
            return
        }
        val i = list.indexOf(cfg.range)
        val next = list[(i + 1) % list.size]
        Store.putConfig(context, id, cfg.copy(range = next))
        Updater.render(context, id, "Loading " + Ranges.byId(next).tag + "...")
        Scheduler.refreshNow(context, id)
    }
}
