package net.rathour.handystockswidget

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small rolling diagnostics log, shown in the app. Never write keys here. */
object DLog {
    private const val MAX_LINES = 200

    @Synchronized
    fun add(c: Context, msg: String) {
        Log.d("HandyStocks", msg)
        try {
            val f = File(c.filesDir, "diag.log")
            val lines = if (f.exists()) f.readLines().toMutableList() else mutableListOf()
            val stamp = SimpleDateFormat("dd MMM HH:mm:ss", Locale.UK).format(Date())
            lines.add("$stamp  $msg")
            while (lines.size > MAX_LINES) {
                lines.removeAt(0)
            }
            f.writeText(lines.joinToString("\n"))
        } catch (e: Exception) {
            Log.w("HandyStocks", "Log write failed: " + e.message)
        }
    }

    @Synchronized
    fun read(c: Context): String {
        return try {
            val f = File(c.filesDir, "diag.log")
            if (f.exists()) f.readText() else ""
        } catch (e: Exception) {
            ""
        }
    }

    @Synchronized
    fun clear(c: Context) {
        try {
            File(c.filesDir, "diag.log").delete()
        } catch (e: Exception) {
            Log.w("HandyStocks", "Log clear failed: " + e.message)
        }
    }
}
