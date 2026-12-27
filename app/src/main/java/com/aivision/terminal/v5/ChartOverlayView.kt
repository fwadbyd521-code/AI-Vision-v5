package com.aivision.terminal.v5

import android.content.Context
import android.graphics.*
import android.view.View

class ChartOverlayView(context: Context) : View(context) {
    enum class ArrowDir { NONE, UP, DOWN }
    private var roiObj: Any? = null
    private var supportY: Float? = null
    private var resistanceY: Float? = null
    private var peaksPts: List<NormPoint> = emptyList()
    private var troughsPts: List<NormPoint> = emptyList()
    private var arrowDir: ArrowDir = ArrowDir.NONE
    private var confidenceNorm: Float = 0f

    private val roiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#38BDF8"); pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f) }
    private val entryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#FACC15"); pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f) }
    private val tpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.parseColor("#22C55E"); pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f) }
    private val slPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.parseColor("#EF4444"); pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f) }
    private val peakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#F87171") }
    private val troughPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.parseColor("#4ADE80") }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.WHITE }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 26f; color = Color.WHITE; setShadowLayer(4f, 0f, 0f, Color.BLACK) }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun update(roi: Any?, supportNormY: Float?, resistanceNormY: Float?, peaks: List<NormPoint> = emptyList(), troughs: List<NormPoint> = emptyList(), signalKindName: String = "WAIT", confidence: Float = 0f) {
        roiObj = roi; supportY = supportNormY; resistanceY = resistanceNormY
        peaksPts = peaks; troughsPts = troughs
        confidenceNorm = if (confidence > 1f) confidence / 100f else confidence
        val dir = when { signalKindName.contains("BUY", true) -> ArrowDir.UP; signalKindName.contains("SELL", true) -> ArrowDir.DOWN; else -> ArrowDir.NONE }
        arrowDir = if (confidenceNorm >= 0.65f) dir else ArrowDir.NONE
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
        val roiW = (right - left).coerceAtLeast(1f)
        val roiH = (bottom - top).coerceAtLeast(1f)
        canvas.drawRect(left, top, right, bottom, roiPaint)

        resistanceY?.let { ny -> val y = top + ny.coerceIn(0f, 1f) * roiH; canvas.drawLine(left, y, right, y, slPaint); canvas.drawText("SL", right - 54f, (y - 8f).coerceAtLeast(top + 26f), labelPaint) }
        if (supportY != null && resistanceY != null) { val y = top + ((supportY!! + resistanceY!!) * 0.5f).coerceIn(0f, 1f) * roiH; canvas.drawLine(left, y, right, y, entryPaint); canvas.drawText("ENTRY", right - 96f, (y - 8f).coerceAtLeast(top + 26f), labelPaint) }
        supportY?.let { ny -> val y = top + ny.coerceIn(0f, 1f) * roiH; canvas.drawLine(left, y, right, y, tpPaint); canvas.drawText("TP", right - 54f, (y + 28f).coerceAtMost(bottom - 8f), labelPaint) }

        for (pt in peaksPts) { val px = left + pt.x.coerceIn(0f, 1f) * roiW; val py = top + pt.y.coerceIn(0f, 1f) * roiH; canvas.drawCircle(px, py, 8f, peakPaint); canvas.drawCircle(px, py, 8f, ringPaint) }
        for (pt in troughsPts) { val px = left + pt.x.coerceIn(0f, 1f) * roiW; val py = top + pt.y.coerceIn(0f, 1f) * roiH; canvas.drawCircle(px, py, 8f, troughPaint); canvas.drawCircle(px, py, 8f, ringPaint) }

     
        if (arrowDir != ArrowDir.NONE) {
            val cx = right - 48f; val cy = top + roiH * 0.5f; val pth = Path()
            if (arrowDir == ArrowDir.DOWN) { arrowPaint.color = Color.parseColor("#EF4444"); pth.moveTo(cx, cy + 42f); pth.lineTo(cx - 24f, cy - 10f); pth.lineTo(cx + 24f, cy - 10f) }
            else { arrowPaint.color = Color.parseColor("#22C55E"); pth.moveTo(cx, cy - 42f); pth.lineTo(cx - 24f, cy + 10f); pth.lineTo(cx + 24f, cy + 10f) }
            pth.close(); canvas.drawPath(pth, arrowPaint)
        }
    }
}
