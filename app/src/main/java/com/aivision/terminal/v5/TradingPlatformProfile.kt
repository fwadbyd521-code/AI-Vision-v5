package com.aivision.terminal.v5
data class PlatformRoi(val l: Float, val t: Float, val r: Float, val b: Float) {
    fun clamped() = PlatformRoi(l.coerceIn(0f,0.95f), t.coerceIn(0f,0.95f), r.coerceIn(0.02f,1f), b.coerceIn(0.02f,1f))
}
data class TradingPlatformProfile(val id: String, val name: String, val p: PlatformRoi, val ln: PlatformRoi) {
    fun roi(isLand: Boolean, prefs: OverlayPreferences): PlatformRoi =
        prefs.getRoi(id, isLand) ?: if (isLand) ln else p
}
object TradingPlatforms {
    private val p = PlatformRoi(0.05f, 0.15f, 0.95f, 0.78f)
    private val l = PlatformRoi(0.15f, 0.10f, 0.95f, 0.85f)
    val ALL = listOf(
        TradingPlatformProfile("universal", "شامل", p, l),
        TradingPlatformProfile("pocket_option", "Pocket Option", p, l),
        TradingPlatformProfile("quotex", "Quotex", p, l),
        TradingPlatformProfile("olymp_trade", "Olymp Trade", p, l),
        TradingPlatformProfile("tradingview", "TradingView", p, l),
        TradingPlatformProfile("binance", "Binance", p, l),
        TradingPlatformProfile("bybit", "Bybit", p, l),
        TradingPlatformProfile("okx", "OKX", p, l),
        TradingPlatformProfile("mt5", "MT5", p, l),
        TradingPlatformProfile("mt4", "MT4", p, l),
        TradingPlatformProfile("exness", "Exness", p, l)
    )
    fun byId(id: String) = ALL.firstOrNull { it.id == id } ?: ALL.first()
    fun next(id: String) = ALL[(ALL.indexOfFirst { it.id == id } + 1) % ALL.size]
}
