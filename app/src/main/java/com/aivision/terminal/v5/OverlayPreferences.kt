package com.aivision.terminal.v5
import android.content.Context
class OverlayPreferences(c: Context) {
    private val p = c.applicationContext.getSharedPreferences("aiv5", Context.MODE_PRIVATE)
    var selectedPlatformId: String
        get() = p.getString("plat", TradingPlatforms.ALL.first().id) ?: TradingPlatforms.ALL.first().id
        set(v) = p.edit().putString("plat", v).apply()
    var ttsEnabled: Boolean
        get() = p.getBoolean("tts", true)
        set(v) = p.edit().putBoolean("tts", v).apply()
    var hudOpacity: Float
        get() = p.getFloat("op", 1f)
        set(v) = p.edit().putFloat("op", v).apply()
    var autoIntervalMs: Long
        get() = p.getLong("iv", 2500L)
        set(v) = p.edit().putLong("iv", v).apply()
    fun getRoi(id: String, isL: Boolean): PlatformRoi? {
        val s = if (isL) "l" else "p"
        val k = "${id}_${s}_l"
        if (!p.contains(k)) return null
        return PlatformRoi(p.getFloat(k,0f), p.getFloat("${id}_${s}_t",0f), p.getFloat("${id}_${s}_r",1f), p.getFloat("${id}_${s}_b",1f)).clamped()
    }
    fun saveRoi(id: String, isL: Boolean, r: PlatformRoi) {
        val s = if (isL) "l" else "p"; val x = r.clamped()
        p.edit().putFloat("${id}_${s}_l",x.l).putFloat("${id}_${s}_t",x.t).putFloat("${id}_${s}_r",x.r).putFloat("${id}_${s}_b",x.b).apply()
    }
}
