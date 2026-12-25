package com.aivision.terminal.v5

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

class ChartOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var resistanceY: Float? = null
    var supportY: Float? = null
    var stopY: Float? = null
    var resistanceLabel: String = "مقاومة"
    var supportLabel: String = "دعم"
    var stopLabel: String = "وقف"
    var swingPoints: List<Pair<Float, Float>> = emptyList()

    private val dashEffect = DashPathEffect(floatArrayOf(16f, 10f), 0f)

    private val resPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EF4444")
        strokeWidth = 3f
        style = Paint.Style.STROKE
        pathEffect = dashEffect
    }

    private val supPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22C55E")
        strokeWidth = 3f
        style = Paint.Style.STROKE
        pathEffect = dashEffect
    }

    private val stopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F59E0B")
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
        pathEffect = dashEffect
    }

    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC0F172A")
        style = Paint.Style.FILL
    }

    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()

        resistanceY?.let { drawLevel(canvas, w, it, resistanceLabel, resPaint) }
        supportY?.let { drawLevel(canvas, w, it, supportLabel, supPaint) }
        stopY?.let { drawLevel(canvas, w, it, stopLabel, stopPaint) }

        for ((x, y) in swingPoints) {
            canvas.drawCircle(x, y, 7f, dotPaint)
        }
    }

    private fun drawLevel(canvas: Canvas, width: Float, y: Float, text: String, paint: Paint) {
        canvas.drawLine(0f, y, width, y, paint)
        val pad = 10f
        val tw = labelTextPaint.measureText(text)
        val rect = RectF(12f, y - 36f, 12f + tw + pad * 2, y - 4f)
        canvas.drawRoundRect(rect, 8f, 8f, labelBgPaint)
        canvas.drawText(text, rect.left + pad, rect.bottom - 8f, labelTextPaint)
    }
}
