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
        if (intent.action == Updater.ACTION_REFRESH) {
            val id = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                Updater.render(context, id, "Refreshing...")
                Scheduler.refreshNow(context, id)
            }
        }
    }
}
