package com.aivision.terminal.v5
import android.content.Context
import android.graphics.*
import android.view.View
class ChartOverlayView(c: Context) : View(c) {
    private val d = resources.displayMetrics.density
    private val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f * d; pathEffect = DashPathEffect(floatArrayOf(12f*d,8f*d), 0f) }
    private val dt = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var sup: Float? = null
    private var res: Float? = null
    private var pk: List<NormPoint> = emptyList()
    private var tr: List<NormPoint> = emptyList()
    private var roi: PlatformRoi? = null
    fun update(r: PlatformRoi, s: Float?, re: Float?, p: List<NormPoint>, t: List<NormPoint>) { roi = r; sup = s; res = re; pk = p; tr = t; invalidate() }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val r = roi ?: return
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val l = r.l * w; val rr = r.r * w; val tp = r.t * h; val bt = r.b * h
        val rw = rr - l; val rh = bt - tp
        res?.let { y -> val yy = tp + y * rh; ln.color = Color.parseColor("#EF4444"); c.drawLine(l, yy, rr, yy, ln) }
        sup?.let { y -> val yy = tp + y * rh; ln.color = Color.parseColor("#22C55E"); c.drawLine(l, yy, rr, yy, ln) }
        dt.color = Color.parseColor("#EF4444"); pk.takeLast(8).forEach { c.drawCircle(l + it.x * rw, tp + it.y * rh, 4f * d, dt) }
        dt.color = Color.parseColor("#22C55E"); tr.takeLast(8).forEach { c.drawCircle(l + it.x * rw, tp + it.y * rh, 4f * d, dt) }
    }
}
