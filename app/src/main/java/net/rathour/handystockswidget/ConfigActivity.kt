package net.rathour.handystockswidget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** Per-widget setup: symbol, market, currency, chart windows and theme. */
class ConfigActivity : Activity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private val markets = listOf("us", "uk", "crypto")
    private val marketNames = listOf("US stock", "UK stock or fund", "Crypto")
    private val marketHints = listOf("e.g. NVDA", "e.g. VWRP (.L is added)", "e.g. SOL (SOL-USD is used)")
    private val themes = listOf("auto", "dark", "light", "transparent")
    private val themeNames = listOf("Auto (follows system)", "Dark", "Light", "Transparent")

    private lateinit var symbolField: EditText
    private lateinit var marketGroup: RadioGroup
    private val marketButtons = ArrayList<RadioButton>()
    private lateinit var gbpBox: CheckBox
    private lateinit var rangeSpinner: Spinner
    private val cycleBoxes = ArrayList<CheckBox>()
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
        symbolField.filters = arrayOf(InputFilter.AllCaps(), InputFilter.LengthFilter(20))
        Ui.addTo(card, symbolField, 4)
        previewView = Ui.body(this, "")
        Ui.addTo(card, previewView, 4)

        gbpBox = CheckBox(this)
        gbpBox.text = "Show in pounds (needs bridge v0.6)"
        gbpBox.setTextColor(Color.WHITE)
        Ui.addTo(card, gbpBox, 8)

        val rangeCard = Ui.card(this, root)
        Ui.addTo(rangeCard, Ui.body(this, "Time window when the widget is added"), 0)
        val names = ArrayList<String>()
        for (r in Ranges.all) {
            names.add(r.name)
        }
        rangeSpinner = Ui.spinner(this, names)
        Ui.addTo(rangeCard, rangeSpinner, 4)
        Ui.addTo(rangeCard, Ui.body(this, "The calendar icon on the widget steps through these"), 14)
        for (r in Ranges.all) {
            val cb = CheckBox(this)
            cb.text = r.name
            cb.setTextColor(Color.WHITE)
            cycleBoxes.add(cb)
            Ui.addTo(rangeCard, cb, 0)
        }

        val themeCard = Ui.card(this, root)
        Ui.addTo(themeCard, Ui.body(this, "Theme"), 0)
        themeSpinner = Ui.spinner(this, themeNames)
        Ui.addTo(themeCard, themeSpinner, 4)

        val marketIndex = if (existing != null) markets.indexOf(existing.market) else 0
        marketButtons[if (marketIndex >= 0) marketIndex else 0].isChecked = true
        var startRange = Ranges.DEFAULT_RANGE
        var ticked: List<String> = Ranges.DEFAULT_CYCLE
        if (existing != null) {
            symbolField.setText(existing.sym)
            gbpBox.isChecked = existing.gbp
            startRange = existing.range
            ticked = existing.cycleList()
            val ti = themes.indexOf(existing.theme)
            themeSpinner.setSelection(if (ti >= 0) ti else 0)
        }
        for (i in Ranges.all.indices) {
            if (Ranges.all[i].id == startRange) {
                rangeSpinner.setSelection(i)
            }
            cycleBoxes[i].isChecked = ticked.contains(Ranges.all[i].id)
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

        val test = Ui.pill(this, "Test this symbol and window", false)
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
        val market = selectedMarket()
        val symbol = Bridge.symbol(s, market)
        val gbp = gbpBox.isChecked
        val def = Ranges.all[rangeSpinner.selectedItemPosition]
        resultView.setTextColor(Ui.SUB)
        resultView.text = "Checking $symbol..."
        val ctx = applicationContext
        Thread {
            var ok = true
            val sb = StringBuilder()
            try {
                val q = Bridge.quote(ctx, symbol, gbp)
                sb.append(q.name).append(": ").append(Fmt.price(q.price, q.cur))
                sb.append("  [currency ").append(q.cur).append("]")
            } catch (e: Exception) {
                ok = false
                sb.append("Price failed: ").append(e.message)
            }
            try {
                val v = Bridge.series(ctx, symbol, def, market, gbp)
                sb.append("\nChart (").append(def.name).append("): ").append(v.size).append(" points")
            } catch (e: Exception) {
                ok = false
                sb.append("\nChart (").append(def.name).append(") failed: ").append(e.message)
            }
            val msg = sb.toString()
            DLog.add(ctx, "Test $symbol -> " + msg.replace("\n", " | "))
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
        val chosen = Ranges.all[rangeSpinner.selectedItemPosition].id
        val ids = ArrayList<String>()
        for (i in cycleBoxes.indices) {
            if (cycleBoxes[i].isChecked) {
                ids.add(Ranges.all[i].id)
            }
        }
        if (ids.isEmpty()) {
            ids.add(chosen)
        }
        val cfg = WidgetConfig(
            s,
            selectedMarket(),
            chosen,
            themes[themeSpinner.selectedItemPosition],
            gbpBox.isChecked,
            ids.joinToString(",")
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
