package net.rathour.handystockswidget

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONObject

/** App screen: bridge address and key, refresh timing, diagnostics and version. */
class MainActivity : Activity() {
    private val intervals = listOf(15, 30, 60, 120, 0)
    private val intervalNames = listOf(
        "Every 15 minutes",
        "Every 30 minutes",
        "Hourly",
        "Every 2 hours",
        "Tap to refresh only"
    )

    private lateinit var bridgeField: EditText
    private lateinit var keyField: EditText
    private lateinit var intervalSpinner: Spinner
    private lateinit var skipBox: CheckBox
    private lateinit var statusView: TextView
    private lateinit var logView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 32), Ui.dp(this, 16), Ui.dp(this, 32))
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        Ui.addTo(root, Ui.heading(this, "HandyStocks Widget"), 0)
        Ui.addTo(root, Ui.body(this, "Version " + versionName()), 2)

        val how = Ui.card(this, root)
        Ui.addTo(how, Ui.heading(this, "Add a widget"), 0)
        Ui.addTo(
            how,
            Ui.body(
                this,
                "Long-press the home screen, choose Widgets, then HandyStocks Widget. " +
                    "Add one widget for each symbol (for example VWRP, NVDA and SOL)."
            ),
            6
        )

        val bridge = Ui.card(this, root)
        Ui.addTo(bridge, Ui.heading(this, "Price bridge"), 0)
        Ui.addTo(bridge, Ui.body(this, "Address"), 8)
        bridgeField = Ui.field(this, "Bridge address", false)
        bridgeField.setText(Store.bridge(this))
        Ui.addTo(bridge, bridgeField, 4)
        Ui.addTo(bridge, Ui.body(this, "Access key"), 10)
        val hasKey = Store.key(this).isNotEmpty()
        keyField = Ui.field(this, if (hasKey) "Key saved (leave blank to keep it)" else "Enter access key", true)
        Ui.addTo(bridge, keyField, 4)
        val importBtn = Ui.pill(this, "Import from a HandyLens export", false)
        importBtn.setOnClickListener { pickExport() }
        Ui.addTo(bridge, importBtn, 12)

        val refresh = Ui.card(this, root)
        Ui.addTo(refresh, Ui.heading(this, "Refresh"), 0)
        intervalSpinner = Ui.spinner(this, intervalNames)
        val ii = intervals.indexOf(Store.intervalMin(this))
        intervalSpinner.setSelection(if (ii >= 0) ii else 2)
        Ui.addTo(refresh, intervalSpinner, 8)
        skipBox = CheckBox(this)
        skipBox.text = "Skip scheduled refreshes while the market is closed"
        skipBox.setTextColor(Color.WHITE)
        skipBox.isChecked = Store.skipClosed(this)
        Ui.addTo(refresh, skipBox, 8)
        Ui.addTo(
            refresh,
            Ui.body(
                this,
                "Android limits background refresh to 15 minutes at best, and may delay it to save battery. " +
                    "Tap a widget to refresh it straight away."
            ),
            8
        )

        val save = Ui.pill(this, "Save", true)
        save.setOnClickListener { saveSettings(false) }
        Ui.addTo(root, save, 16)
        val test = Ui.pill(this, "Save and test the bridge", false)
        test.setOnClickListener { saveSettings(true) }
        Ui.addTo(root, test, 8)
        val all = Ui.pill(this, "Refresh all widgets now", false)
        all.setOnClickListener {
            val n = Updater.widgetIds(this).size
            Scheduler.refreshNow(this, -1)
            statusView.text = "Refreshing $n widget(s). Check Diagnostics in a moment."
        }
        Ui.addTo(root, all, 8)
        statusView = Ui.body(this, "")
        statusView.setTextColor(Ui.GREEN)
        Ui.addTo(root, statusView, 8)

        val diag = Ui.card(this, root)
        Ui.addTo(diag, Ui.heading(this, "Diagnostics"), 0)
        logView = TextView(this)
        logView.setTextColor(Ui.SUB)
        logView.textSize = 11f
        logView.typeface = Typeface.MONOSPACE
        logView.setTextIsSelectable(true)
        Ui.addTo(diag, logView, 8)
        val reload = Ui.pill(this, "Reload log", false)
        reload.setOnClickListener { showLog() }
        Ui.addTo(diag, reload, 10)
        val copy = Ui.pill(this, "Copy log", false)
        copy.setOnClickListener { copyLog() }
        Ui.addTo(diag, copy, 6)
        val clear = Ui.pill(this, "Clear log", false)
        clear.setOnClickListener {
            DLog.clear(this)
            showLog()
        }
        Ui.addTo(diag, clear, 6)

        val about = Ui.body(
            this,
            "Prices come from your own HandyStocks bridge on rathour.net. " +
                "Icons: Google Material Icons (Apache 2.0). Not financial advice."
        )
        Ui.addTo(root, about, 16)
    }

    override fun onResume() {
        super.onResume()
        showLog()
    }

    private fun versionName(): String {
        return try {
            val info = packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            "v" + (info.versionName ?: "?")
        } catch (e: Exception) {
            "v?"
        }
    }

    private fun showLog() {
        val t = DLog.read(this)
        logView.text = if (t.isEmpty()) "(nothing logged yet)" else t
    }

    private fun copyLog() {
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("HandyStocks log", DLog.read(this)))
        statusView.text = "Log copied."
    }

    private fun saveSettings(thenTest: Boolean) {
        var b = bridgeField.text.toString().trim()
        if (b.isEmpty()) {
            b = Store.DEFAULT_BRIDGE
            bridgeField.setText(b)
        }
        Store.setBridge(this, b)
        val k = keyField.text.toString().trim()
        if (k.isNotEmpty()) {
            Store.setKey(this, k)
            keyField.setText("")
            keyField.hint = "Key saved (leave blank to keep it)"
        }
        Store.setIntervalMin(this, intervals[intervalSpinner.selectedItemPosition])
        Store.setSkipClosed(this, skipBox.isChecked)
        Scheduler.applyPeriodic(this)
        statusView.text = "Saved."
        if (thenTest) {
            testBridge()
        }
    }

    private fun testBridge() {
        statusView.text = "Testing the bridge with NVDA..."
        val ctx = applicationContext
        Thread {
            var msg: String
            try {
                val q = Bridge.quote(ctx, "NVDA", false)
                msg = "Bridge works: " + q.name + " " + Fmt.price(q.price, q.cur)
            } catch (e: Exception) {
                msg = "Bridge test failed: " + e.message
            }
            DLog.add(ctx, msg)
            runOnUiThread {
                statusView.text = msg
                showLog()
            }
        }.start()
    }

    private fun pickExport() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        startActivityForResult(i, REQ_IMPORT)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || data == null) {
            return
        }
        val uri = data.data
        if (uri == null) {
            return
        }
        try {
            val stream = contentResolver.openInputStream(uri)
            if (stream == null) {
                statusView.text = "Could not open that file."
                return
            }
            val text = stream.bufferedReader().use { it.readText() }
            val settings = JSONObject(text).getJSONObject("settings")
            val newBridge = settingValue(settings, "stockBridge")
            val newKey = settingValue(settings, "stockKey")
            var got = ""
            if (newBridge != null) {
                Store.setBridge(this, newBridge)
                bridgeField.setText(newBridge)
                got += "address "
            }
            if (newKey != null) {
                Store.setKey(this, newKey)
                keyField.hint = "Key saved (leave blank to keep it)"
                got += "key "
            }
            statusView.text = if (got.isEmpty()) {
                "That export has no stock bridge settings."
            } else {
                "Imported: " + got.trim() + ". Tap Save and test the bridge."
            }
            DLog.add(this, "Import from export: " + if (got.isEmpty()) "nothing found" else got.trim())
        } catch (e: Exception) {
            statusView.text = "Import failed: " + e.message
        }
    }

    private fun settingValue(settings: JSONObject, name: String): String? {
        val e = settings.optJSONObject(name)
        if (e == null) {
            return null
        }
        val v = e.optString("v", "")
        return if (v.isEmpty()) null else v
    }

    companion object {
        private const val REQ_IMPORT = 41
    }
}
