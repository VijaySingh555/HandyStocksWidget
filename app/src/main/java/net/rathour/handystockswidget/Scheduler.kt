package net.rathour.handystockswidget

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object Scheduler {
    private const val PERIODIC = "hs_periodic"

    private fun online(): Constraints =
        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Refresh one widget now (id >= 0) or all of them (id = -1), ignoring the market-closed skip. */
    fun refreshNow(c: Context, id: Int) {
        val data = Data.Builder()
            .putInt(RefreshWorker.KEY_ID, id)
            .putBoolean(RefreshWorker.KEY_FORCE, true)
            .build()
        val req = OneTimeWorkRequest.Builder(RefreshWorker::class.java)
            .setInputData(data)
            .setConstraints(online())
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork("hs_now_$id", ExistingWorkPolicy.REPLACE, req)
    }

    /** Sets up (or cancels) the repeating refresh from the interval chosen in the app. */
    fun applyPeriodic(c: Context) {
        val wm = WorkManager.getInstance(c)
        val minutes = Store.intervalMin(c)
        if (minutes <= 0 || Updater.widgetIds(c).isEmpty()) {
            wm.cancelUniqueWork(PERIODIC)
            return
        }
        val data = Data.Builder()
            .putInt(RefreshWorker.KEY_ID, -1)
            .putBoolean(RefreshWorker.KEY_FORCE, false)
            .build()
        val req = PeriodicWorkRequest.Builder(RefreshWorker::class.java, minutes.toLong(), TimeUnit.MINUTES)
            .setInputData(data)
            .setConstraints(online())
            .build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancelPeriodic(c: Context) {
        WorkManager.getInstance(c).cancelUniqueWork(PERIODIC)
    }
}
