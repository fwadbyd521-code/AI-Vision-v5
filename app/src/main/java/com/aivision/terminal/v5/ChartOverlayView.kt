package com.aivision.terminal.v5

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.View

class ChartOverlayView(context: Context) : View(context) {

    enum class ArrowDir { NONE, UP, DOWN }

    private var roi: NormalizedRoi? = null
    private var supportY: Float? = null
    private var resistanceY: Float? = null
    private var entryY: Float? = null
    private var arrowDir: ArrowDir = ArrowDir.NONE

    private val roiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#38BDF8")
        pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }

    private val entryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#FACC15")
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }

    private val tpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#22C55E")
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val slPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#EF4444")
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 28f
        color = Color.WHITE
        setShadowLayer(4f, 0f, 0f, Color.BLACK)
    }

    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun update(
        roi: NormalizedRoi,
        supportNormY: Float?,
        resistanceNormY: Float?,
        peaks: List<Pair<Float, Float>> = emptyList(),
        troughs: List<Pair<Float, Float>> = emptyList(),
        signalKindName: String = "WAIT"
    ) {
        this.roi = roi
        this.supportY = supportNormY
        this.resistanceY = resistanceNormY
        this.entryY = when {
            supportNormY != null && resistanceNormY != null -> (supportNormY + resistanceNormY) * 0.5f
            else -> supportNormY ?: resistanceNormY
        }
        this.arrowDir = when {
            signalKindName.contains("BUY", ignoreCase = true) -> ArrowDir.UP
            signalKindName.contains("SELL", ignoreCase = true) -> ArrowDir.DOWN
            else -> ArrowDir.NONE
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = roi ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val left = r.l * w
        val top = r.t * h
        val right = r.r * w
        val bottom = r.b * h

        canvas.drawRect(left, top, right, bottom, roiPaint)

        resistanceY?.let { ny ->
            val y = top + ny.coerceIn(0f, 1f) * (bottom - top)
            canvas.drawLine(left, y, right, y, slPaint)
            canvas.drawText("SL / مقاومة", left + 12f, (y - 8f).coerceAtLeast(top + 28f), labelPaint)
        }

        entryY?.let { ny ->
            val y = top + ny.coerceIn(0f, 1f) * (bottom - top)
            canvas.drawLine(left, y, right, y, entryPaint)
            canvas.drawText("ENTRY", left + 12f, (y - 8f).coerceAtLeast(top + 28f), labelPaint)
        }

        supportY?.let { ny ->
            val y = top + ny.coerceIn(0f, 1f) * (bottom - top)
            canvas.drawLine(left, y, right, y, tpPaint)
            canvas.drawText("TP / دعم", left + 12f, (y + 30f).coerceAtMost(bottom - 8f), labelPaint)
        }

        if (arrowDir != ArrowDir.NONE) {
            val cx = right - 48f
            val cy = (top + bottom) * 0.5f
            val path = Path()
            if (arrowDir == ArrowDir.DOWN) {
                arrowPaint.color = Color.parseColor("#EF4444")
                path.moveTo(cx, cy + 42f)
                path.lineTo(cx - 24f, cy - 10f)
                path.lineTo(cx + 24f, cy - 10f)
            } else {
                arrowPaint.color = Color.parseColor("#22C55E")
                path.moveTo(cx, cy - 42f)
                path.lineTo(cx - 24f, cy + 10f)
                path.lineTo(cx + 24f, cy + 10f)
            }
            path.close()
            canvas.drawPath(path, arrowPaint)
        }
    }
}
