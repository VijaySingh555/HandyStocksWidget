package net.rathour.handystockswidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** Per-widget setup: symbol, market, chart range and theme. */
class ConfigActivity : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private val markets = listOf("us", "uk", "crypto")
    private val marketNames = listOf("US stock", "UK stock or fund", "Crypto")
    private val marketHints = listOf("e.g. NVDA", "e.g. VWRP (.L is added)", "e.g. SOL (SOL-USD is used)")
    private val ranges = listOf("1D", "1W", "1M", "6M", "1Y")
    private val rangeNames = listOf("1 day", "1 week", "1 month", "6 months", "1 year")
    private val themes = listOf("auto", "dark", "light", "transparent")
    private val themeNames = listOf("Auto (follows system)", "Dark", "Light", "Transparent")

    private lateinit var symbolField: android.widget.EditText
    private lateinit var marketGroup: RadioGroup
    private val marketButtons = ArrayList<RadioButton>()
    private lateinit var rangeSpinner: Spinner
    private lateinit var themeSpinner: Spinner
    private lateinit var previewView: TextView
    private lateinit var resultView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val existing = Store.config(this, widgetId)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 32), Ui.dp(this, 16), Ui.dp(this, 24))
        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        Ui.addTo(root, Ui.heading(this, "Widget setup"), 0)
        Ui.addTo(root, Ui.body(this, "One symbol per widget. Add the widget again for each one."), 4)

        val card = Ui.card(this, root)
        Ui.addTo(card, Ui.body(this, "Type"), 0)
        marketGroup = RadioGroup(this)
        marketGroup.orientation = RadioGroup.VERTICAL
        for (i in markets.indices) {
            val rb = RadioButton(this)
            rb.id = View.generateViewId()
            rb.text = marketNames[i]
            rb.setTextColor(Color.WHITE)
            marketGroup.addView(rb)
            marketButtons.add(rb)
        }
        Ui.addTo(card, marketGroup, 4)

        Ui.addTo(card, Ui.body(this, "Symbol"), 12)
        symbolField = Ui.field(this, marketHints[0], false)
        symbolField.filters = arrayOf(android.text.InputFilter.AllCaps(), android.text.InputFilter.LengthFilter(20))
        Ui.addTo(card, symbolField, 4)
        previewView = Ui.body(this, "")
        Ui.addTo(card, previewView, 4)

        Ui.addTo(card, Ui.body(this, "Chart range"), 12)
        rangeSpinner = Ui.spinner(this, rangeNames)
        Ui.addTo(card, rangeSpinner, 4)

        Ui.addTo(card, Ui.body(this, "Theme"), 12)
        themeSpinner = Ui.spinner(this, themeNames)
        Ui.addTo(card, themeSpinner, 4)

        val marketIndex = if (existing != null) markets.indexOf(existing.market) else 0
        marketButtons[if (marketIndex >= 0) marketIndex else 0].isChecked = true
        if (existing != null) {
            symbolField.setText(existing.sym)
            val ri = ranges.indexOf(existing.range)
            rangeSpinner.setSelection(if (ri >= 0) ri else 2)
            val ti = themes.indexOf(existing.theme)
            themeSpinner.setSelection(if (ti >= 0) ti else 0)
        } else {
            rangeSpinner.setSelection(2)
        }
        updateHintAndPreview()

        marketGroup.setOnCheckedChangeListener { _, _ -> updateHintAndPreview() }
        symbolField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            }

            override fun afterTextChanged(s: Editable?) {
                updateHintAndPreview()
            }
        })

        val test = Ui.pill(this, "Test this symbol", false)
        test.setOnClickListener { testSymbol() }
        Ui.addTo(root, test, 16)
        resultView = Ui.body(this, "")
        Ui.addTo(root, resultView, 6)

        val save = Ui.pill(this, "Save widget", true)
        save.setOnClickListener { save() }
        Ui.addTo(root, save, 16)
        val cancel = Ui.pill(this, "Cancel", false)
        cancel.setOnClickListener { finish() }
        Ui.addTo(root, cancel, 8)
    }

    private fun selectedMarket(): String {
        for (i in marketButtons.indices) {
            if (marketButtons[i].isChecked) {
                return markets[i]
            }
        }
        return "us"
    }

    private fun updateHintAndPreview() {
        val m = selectedMarket()
        symbolField.hint = marketHints[markets.indexOf(m)]
        val s = symbolField.text.toString().trim()
        previewView.text = if (s.isEmpty()) "" else "Will look up: " + Bridge.symbol(s, m)
    }

    private fun testSymbol() {
        val s = symbolField.text.toString().trim()
        if (s.isEmpty()) {
            Toast.makeText(this, "Type a symbol first", Toast.LENGTH_SHORT).show()
            return
        }
        val symbol = Bridge.symbol(s, selectedMarket())
        resultView.setTextColor(Ui.SUB)
        resultView.text = "Checking $symbol..."
        val ctx = applicationContext
        Thread {
            var msg: String
            var ok = true
            try {
                val q = Bridge.quote(ctx, symbol)
                msg = q.name + ": " + Fmt.price(q.price, q.cur) + "  [currency " + q.cur + "]"
            } catch (e: Exception) {
                ok = false
                msg = "Failed: " + e.message
            }
            DLog.add(ctx, "Test $symbol -> $msg")
            runOnUiThread {
                resultView.setTextColor(if (ok) Ui.GREEN else Color.parseColor("#FF6B6B"))
                resultView.text = msg
            }
        }.start()
    }

    private fun save() {
        val s = symbolField.text.toString().trim().uppercase()
        if (s.isEmpty()) {
            Toast.makeText(this, "Type a symbol first", Toast.LENGTH_SHORT).show()
            return
        }
        val cfg = WidgetConfig(
            s,
            selectedMarket(),
            ranges[rangeSpinner.selectedItemPosition],
            themes[themeSpinner.selectedItemPosition]
        )
        Store.putConfig(this, widgetId, cfg)
        Store.clearCache(this, widgetId)
        Updater.render(this, widgetId, "Loading...")
        Scheduler.refreshNow(this, widgetId)
        Scheduler.applyPeriodic(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
