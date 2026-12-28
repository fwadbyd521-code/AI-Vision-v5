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
    private var signalLabel: String = "WAIT"

    private val roiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#38BDF8")
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }
    private val entryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#F0B90B")
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    private val tpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#0ECB81")
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }
    private val slPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#F6465D")
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }
    private val peakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F6465D")
    }
    private val troughPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0ECB81")
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.WHITE
    }
    private val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#CC1E2329")
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 24f
        color = Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun update(
        roi: Any?,
        supportNormY: Float?,
        resistanceNormY: Float?,
        peaks: List<NormPoint> = emptyList(),
        troughs: List<NormPoint> = emptyList(),
        signalKindName: String = "WAIT",
        confidence: Float = 0f
    ) {
        roiObj = roi
        supportY = supportNormY
        resistanceY = resistanceNormY
        peaksPts = peaks
        troughsPts = troughs
        signalLabel = signalKindName
        confidenceNorm = if (confidence > 1f) confidence / 100f else confidence
        val dir = when {
            signalKindName.contains("BUY", true) -> ArrowDir.UP
            signalKindName.contains("SELL", true) -> ArrowDir.DOWN
            else -> ArrowDir.NONE
        }
        arrowDir = if (confidenceNorm >= 0.65f) dir else ArrowDir.NONE
        invalidate()
    }

    private fun prop(obj: Any, vararg names: String): Float? {
        for (n in names) {
            try {
                val getter = "get" + n.replaceFirstChar { c -> c.uppercase() }
                val m = obj.javaClass.methods.firstOrNull { it.name.equals(getter, true) && it.parameterCount == 0 }
                val v = m?.invoke(obj) ?: obj.javaClass.getDeclaredField(n).apply { isAccessible = true }.get(obj)
                if (v is Number) return v.toFloat()
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 28, 16, 28)
        style = Paint.Style.FILL
    }
    private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 239, 68, 68)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val cardTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        textAlign = Paint.Align.CENTER
    }
    private val markerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 248, 250, 252)
        textSize = 21f
        textAlign = Paint.Align.CENTER
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(244, 63, 94)
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }

    private fun drawTag(canvas: Canvas, text: String, xRight: Float, yBaseline: Float) {
        val tagW = labelPaint.measureText(text)
        val pad = 10f
        canvas.drawRoundRect(xRight - tagW - pad * 2, yBaseline - 26f, xRight, yBaseline + 8f, 8f, 8f, badgeBg)
        canvas.drawText(text, xRight - tagW - pad, yBaseline, labelPaint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = roiObj ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val left = (prop(r, "left", "l") ?: 0f) * w
        val top = (prop(r, "top", "t") ?: 0f) * h
        val right = (prop(r, "right", "r") ?: 1f) * w
        val bottom = (prop(r, "bottom", "b") ?: 1f) * h
        val roiW = (right - left).coerceAtLeast(1f)
        val roiH = (bottom - top).coerceAtLeast(1f)
        canvas.drawRect(left, top, right, bottom, roiPaint)

        val pct = (confidenceNorm * 100f).toInt()
        val hudY = (top + 32f).coerceAtMost(bottom - 12f)
        drawTag(canvas, "BINANCE HUD • $signalLabel $pct%", (right - 74f).coerceAtLeast(left + 120f), hudY)

        val res = resistanceY
        if (res != null) {
            val y = top + res.coerceIn(0f, 1f) * roiH
            canvas.drawLine(left, y, right, y, slPaint)
            drawTag(canvas, "SL", (right - 74f).coerceAtLeast(left + 120f), (y - 10f).coerceAtLeast(top + 68f))
        }

        val sup = supportY
        if (sup != null && res != null) {
            val midNorm = ((sup + res) * 0.5f).coerceIn(0f, 1f)
            val y = top + midNorm * roiH
            canvas.drawLine(left, y, right, y, entryPaint)
            drawTag(canvas, "ENTRY", (right - 74f).coerceAtLeast(left + 120f), (y - 10f).coerceAtLeast(top + 68f))
        }

        if (sup != null) {
            val y = top + sup.coerceIn(0f, 1f) * roiH
            canvas.drawLine(left, y, right, y, tpPaint)
            drawTag(canvas, "TP", (right - 74f).coerceAtLeast(left + 120f), (y - 10f).coerceAtMost(bottom - 18f))
        }

        for (pt in peaksPts) {
            val px = left + pt.x.coerceIn(0f, 1f) * roiW
            val py = top + pt.y.coerceIn(0f, 1f) * roiH
            canvas.drawCircle(px, py, 8f, peakPaint)
            canvas.drawCircle(px, py, 8f, ringPaint)
        }
        for (i, pt) in peaksPts.withIndex()) {
            val px = left + pt.x.coerceIn(0f, 1f) * roiW
            val py = top + pt.y.coerceIn(0f, 1f) * roiH
            val tag = if (i == peaksPts.lastIndex) "قمة" else "ق"
            canvas.drawText(tag, px, (py - 14f).coerceAtLeast(top + 24f), markerLabelPaint)
        }
        for (i, pt) in troughsPts.withIndex()) {
            val px = left + pt.x.coerceIn(0f, 1f) * roiW
            val py = top + pt.y.coerceIn(0f, 1f) * roiH
            val tag = if (i == troughsPts.lastIndex) "قاع" else "قع"
            canvas.drawText(tag, px, (py + 26f).coerceAtMost(bottom - 10f), markerLabelPaint)
        }

        val isBuy = signalLabel.contains("BUY", true)
        val isSell = signalLabel.contains("SELL", true) || signalLabel.contains("PUT", true)
        if (isBuy || isSell) {
            val isBullDir = isBuy
            val cardW = (roiW * 0.54f).coerceIn(240f, 520f)
            val cardH = 84f
            val cx = left + roiW * 0.46f
            val cy = top + roiH * 0.30f
            val rectL = cx - cardW / 2f
            val rectT = cy - cardH / 2f
            val rectR = cx + cardW / 2f
            val rectB = cy + cardH / 2f

            val accentColor: Int = if (isBullDir) Color.rgb(34, 197, 94) else Color.rgb(239, 68, 68)
            cardPaint.color = if (isBullDir) Color.argb(185, 16, 42, 32) else Color.argb(185, 48, 18, 28)
            cardBorderPaint.color = accentColor
            arrowPaint.color = accentColor

            canvas.drawRoundRect(rectL, rectT, rectR, rectB, 14f, 14f, cardPaint)
            canvas.drawRoundRect(rectL, rectT, rectR, rectB, 14f, 14f, cardBorderPaint)

            val title = if (isBullDir) "CALL $pct%" else "PUT $pct%"
            val subtitle = if (isBullDir) "استمرار صاعد نحو منطقة العرض" else "استمرار هابط نحو منطقة الطلب"
            canvas.drawText(title, cx, rectT + 32f, cardTextPaint)
            canvas.drawText(subtitle, cx, rectT + 66f, markerLabelPaint)

            val targetY = if (isBullDir) (top + 38f) else (bottom - 38f)
            val startY = if (isBullDir) rectT else rectB
            val ax = (right - 135f).coerceAtLeast(left + 90f)
            canvas.drawLine(ax, startY, ax, targetY, arrowPaint)
            val dirSign = if (isBullDir) 1f else -1f
            canvas.drawLine(ax, targetY, ax - 14f, targetY + dirSign * 16f, arrowPaint)
            canvas.drawLine(ax, targetY, ax + 14f, targetY + dirSign * 16f, arrowPaint)
        }

        for (pt in troughsPts) {
            val px = left + pt.x.coerceIn(0f, 1f) * roiW
            val py = top + pt.y.coerceIn(0f, 1f) * roiH
            canvas.drawCircle(px, py, 8f, troughPaint)
            canvas.drawCircle(px, py, 8f, ringPaint)
        }

        if (arrowDir != ArrowDir.NONE) {
            val cx = right - 48f
            val cy = top + roiH * 0.5f
            val pth = Path()
            if (arrowDir == ArrowDir.DOWN) {
                arrowPaint.color = Color.parseColor("#F6465D")
                pth.moveTo(cx, cy + 42f)
                pth.lineTo(cx - 24f, cy - 10f)
                pth.lineTo(cx + 24f, cy - 10f)
            } else {
                arrowPaint.color = Color.parseColor("#0ECB81")
                pth.moveTo(cx, cy - 42f)
                pth.lineTo(cx - 24f, cy + 10f)
                pth.lineTo(cx + 24f, cy + 10f)
            }
            pth.close()
            canvas.drawPath(pth, arrowPaint)
        }
    }
}
