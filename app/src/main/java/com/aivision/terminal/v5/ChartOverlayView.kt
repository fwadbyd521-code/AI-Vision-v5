package com.aivision.terminal.v5

import android.content.Context
import android.graphics.*
import android.view.View

class ChartOverlayView(context: Context) : View(context) {
    enum class ArrowDir { NONE, UP, DOWN }
    private var roiObj: Any? = null
    private var supportY: Float? = null
    private var resistanceY: Float? = null
    private var arrowDir: ArrowDir = ArrowDir.NONE

    private val roiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#38BDF8"); pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f) }
    private val entryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#FACC15"); pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f) }
    private val tpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.parseColor("#22C55E"); pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f) }
    private val slPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.parseColor("#EF4444"); pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f) }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 28f; color = Color.WHITE; setShadowLayer(4f, 0f, 0f, Color.BLACK) }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun update(roi: Any?, supportNormY: Float?, resistanceNormY: Float?, peaks: List<NormPoint> = emptyList(), troughs: List<NormPoint> = emptyList(), signalKindName: String = "WAIT") {
        roiObj = roi; supportY = supportNormY; resistanceY = resistanceNormY
        arrowDir = when { signalKindName.contains("BUY", true) -> ArrowDir.UP; signalKindName.contains("SELL", true) -> ArrowDir.DOWN; else -> ArrowDir.NONE }
        invalidate()
    }

    private fun prop(obj: Any, vararg names: String): Float? {
        for (n in names) {
            try {
                val m = obj.javaClass.methods.firstOrNull { it.name.equals("get" + n.replaceFirstChar { c -> c.uppercase() }, true) && it.parameterCount == 0 }
                val v = m?.invoke(obj) ?: obj.javaClass.getDeclaredField(n).apply { isAccessible = true }.get(obj)
                if (v is Number) return v.toFloat()
            } catch (_: Throwable) {}
        }
        return null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = roiObj ?: return
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val left = (prop(r, "left", "l") ?: 0f) * w
        val top = (prop(r, "top", "t") ?: 0f) * h
        val right = (prop(r, "right", "r") ?: 1f) * w
        val bottom = (prop(r, "bottom", "b") ?: 1f) * h
        canvas.drawRect(left, top, right, bottom, roiPaint)
        resistanceY?.let { ny -> val y = top + ny.coerceIn(0f, 1f) * (bottom - top); canvas.drawLine(left, y, right, y, slPaint); canvas.drawText("SL / مقاومة", left + 12f, (y - 8f).coerceAtLeast(top + 28f), labelPaint) }
        if (supportY != null && resistanceY != null) { val y = top + ((supportY!! + resistanceY!!) * 0.5f).coerceIn(0f, 1f) * (bottom - top); canvas.drawLine(left, y, right, y, entryPaint); canvas.drawText("ENTRY", left + 12f, (y - 8f).coerceAtLeast(top + 28f), labelPaint) }
        supportY?.let { ny -> val y = top + ny.coerceIn(0f, 1f) * (bottom - top); canvas.drawLine(left, y, right, y, tpPaint); canvas.drawText("TP / دعم", left + 12f, (y + 30f).coerceAtMost(bottom - 8f), labelPaint) }
        if (arrowDir != ArrowDir.NONE) {
            val cx = right - 48f; val cy = (top + bottom) * 0.5f; val pth = Path()
            if (arrowDir == ArrowDir.DOWN) { arrowPaint.color = Color.parseColor("#EF4444"); pth.moveTo(cx, cy + 42f); pth.lineTo(cx - 24f, cy - 10f); pth.lineTo(cx + 24f, cy - 10f) }
            else { arrowPaint.color = Color.parseColor("#22C55E"); pth.moveTo(cx, cy - 42f); pth.lineTo(cx - 24f, cy + 10f); pth.lineTo(cx + 24f, cy + 10f) }
            pth.close(); canvas.drawPath(pth, arrowPaint)
        }
    }
}
