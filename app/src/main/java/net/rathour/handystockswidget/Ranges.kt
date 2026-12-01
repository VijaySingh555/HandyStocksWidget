package net.rathour.handystockswidget

data class RangeDef(
    val id: String,
    val name: String,
    val tag: String,
    val caption: String,
    val windowSec: Long
)

/** The chart time windows, matching the example widget's list. */
object Ranges {
    const val DEFAULT_RANGE = "2d"

    val all: List<RangeDef> = listOf(
        RangeDef("15m", "15 minutes", "15m", "Last 15 min", 900L),
        RangeDef("30m", "30 minutes", "30m", "Last 30 min", 1800L),
        RangeDef("1h", "1 hour", "1h", "Last hour", 3600L),
        RangeDef("6h", "6 hours", "6h", "Last 6h", 21600L),
        RangeDef("12h", "12 hours", "12h", "Last 12h", 43200L),
        RangeDef("1d", "1 day", "1d", "Last 24h", 86400L),
        RangeDef("2d", "2 days", "2d", "Last 48h", 172800L),
        RangeDef("5d", "5 days", "5d", "Last 5 days", 432000L),
        RangeDef("1mo", "1 month", "1M", "Last month", 0L),
        RangeDef("3mo", "3 months", "3M", "Last 3 months", 0L),
        RangeDef("1y", "1 year", "1Y", "Last year", 0L)
    )

    val DEFAULT_CYCLE: List<String> = listOf("1d", "2d", "5d", "1mo", "1y")

    /** Maps the ids used by v0.1 to the new ones, and anything unknown to the default. */
    fun normalize(id: String): String {
        val mapped = when (id) {
            "1D" -> "1d"
            "1W" -> "5d"
            "1M" -> "1mo"
            "6M" -> "3mo"
            "1Y" -> "1y"
            else -> id
        }
        return if (all.any { it.id == mapped }) mapped else DEFAULT_RANGE
    }

    fun byId(id: String): RangeDef {
        val n = normalize(id)
        for (r in all) {
            if (r.id == n) {
                return r
            }
        }
        return all[6]
    }

    /** Interval and number of bars to ask the bridge for. Intraday windows are cut by time afterwards. */
    fun request(r: RangeDef, market: String): Pair<String, Int> {
        val crypto = market == "crypto"
        return when (r.id) {
            "15m", "30m" -> Pair("1min", 60)
            "1h" -> Pair("5min", 30)
            "6h" -> Pair("5min", 100)
            "12h" -> Pair("5min", 160)
            "1d" -> Pair("5min", 300)
            "2d" -> Pair("5min", 600)
            "5d" -> if (crypto) Pair("1h", 130) else Pair("5min", 600)
            "1mo" -> Pair("1day", if (crypto) 31 else 23)
            "3mo" -> Pair("1day", if (crypto) 92 else 65)
            else -> Pair("1day", if (crypto) 365 else 252)
        }
    }
}
