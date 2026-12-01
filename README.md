# HandyStocks Widget

Android home-screen widget: one stock, fund or crypto coin per widget, with price, change and a chart.
Prices come from the HandyStocks bridge on rathour.net. Package `net.rathour.handystockswidget`.

## Build
Push to `main`. GitHub Actions builds a signed release APK and uploads it as the `HandyStocksWidget-apk`
artifact. It needs four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Never put their values in this repository.

## First run
1. Install the APK and open the app.
2. Enter the bridge access key (or import it from a HandyLens export), then tap "Save and test the bridge".
3. Long-press the home screen, choose Widgets, add HandyStocks Widget, and set a symbol.

## Time windows
15 minutes, 30 minutes, 1 hour, 6 hours, 12 hours, 1 day, 2 days, 5 days, 1 month, 3 months, 1 year. The calendar
icon on a widget steps through the windows ticked in that widget's setup. The 15 and 30 minute windows, and "Show in
pounds", need bridge v0.6 or later.

## Symbols
- US stock: `NVDA`
- UK stock or fund: `VWRP` (the app adds `.L`)
- Crypto: `SOL` (the app uses `SOL-USD`; type `SOL-GBP` to use sterling)

See the version page for the change history.
