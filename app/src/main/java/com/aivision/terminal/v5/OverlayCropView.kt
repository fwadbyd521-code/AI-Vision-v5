package com.aivision.terminal.v5
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
class OverlayCropView(c: Context, private val init: PlatformRoi, private val onOk: (PlatformRoi) -> Unit, private val onNo: () -> Unit) : View(c) {
    private val d = resources.displayMetrics.density
    private val r = RectF()
    private var inited = false
    private val dim = Paint().apply { color = 0xB4000000.toInt() }
    private val bdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * d; color = Color.parseColor("#3B82F6") }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B82F6") }
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f * d; color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val btnOk = RectF(); private val btnNo = RectF()
    private val hr = 20f * d; private val minS = 60f * d
    private var mode = 0; private var ox = 0f; private var oy = 0f; private var pBtn = 0
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return
        if (!inited) { r.set(init.l * w, init.t * h, init.r * w, init.b * h); inited = true }
        val m = 16f * d; val bh = 48f * d; val bw = 130f * d; val by = h - m - bh
        btnNo.set(m, by, m + bw, by + bh); btnOk.set(w - m - bw, by, w - m, by + bh)
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        c.drawRect(0f, 0f, w, r.top, dim); c.drawRect(0f, r.bottom, w, h, dim)
        c.drawRect(0f, r.top, r.left, r.bottom, dim); c.drawRect(r.right, r.top, w, r.bottom, dim)
        c.drawRect(r, bdr)
        c.drawCircle(r.left, r.top, 7f * d, dot); c.drawCircle(r.right, r.top, 7f * d, dot)
        c.drawCircle(r.left, r.bottom, 7f * d, dot); c.drawCircle(r.right, r.bottom, 7f * d, dot)
        bg.color = Color.parseColor("#EF4444"); c.drawRoundRect(btnNo, 12f * d, 12f * d, bg)
        c.drawText("إلغاء", btnNo.centerX(), btnNo.centerY() + 5f * d, txt)
        bg.color = Color.parseColor("#22C55E"); c.drawRoundRect(btnOk, 12f * d, 12f * d, bg)
        c.drawText("حفظ", btnOk.centerX(), btnOk.centerY() + 5f * d, txt)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val w = width.toFloat(); val h = height.toFloat()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pBtn = if (btnOk.contains(e.x, e.y)) 1 else if (btnNo.contains(e.x, e.y)) 2 else 0
                if (pBtn != 0) return true
                val nr = hr * 1.5f
                mode = when {
                    kotlin.math.abs(e.x - r.left) <= nr && kotlin.math.abs(e.y - r.top) <= nr -> 2
                    kotlin.math.abs(e.x - r.right) <= nr && kotlin.math.abs(e.y - r.top) <= nr -> 3
                    kotlin.math.abs(e.x - r.left) <= nr && kotlin.math.abs(e.y - r.bottom) <= nr -> 4
                    kotlin.math.abs(e.x - r.right) <= nr && kotlin.math.abs(e.y - r.bottom) <= nr -> 5
                    r.contains(e.x, e.y) -> 1; else -> 0
                }
                if (mode == 1) { ox = e.x - r.left; oy = e.y - r.top }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (pBtn != 0) return true
                when (mode) {
                    1 -> r.offsetTo((e.x - ox).coerceIn(0f, (w - r.width()).coerceAtLeast(0f)), (e.y - oy).coerceIn(0f, (h - r.height()).coerceAtLeast(0f)))
                    2 -> { r.left = e.x.coerceIn(0f, r.right - minS); r.top = e.y.coerceIn(0f, r.bottom - minS) }
                    3 -> { r.right = e.x.coerceIn(r.left + minS, w); r.top = e.y.coerceIn(0f, r.bottom - minS) }
                    4 -> { r.left = e.x.coerceIn(0f, r.right - minS); r.bottom = e.y.coerceIn(r.top + minS, h) }
                    5 -> { r.right = e.x.coerceIn(r.left + minS, w); r.bottom = e.y.coerceIn(r.top + minS, h) }
                }
                invalidate(); return true
            }
            MotionEvent.ACTION_UP -> {
                if (pBtn != 0) {
                    val b = if (pBtn == 1) btnOk else btnNo
                    if (b.contains(e.x, e.y)) { if (pBtn == 1) onOk(PlatformRoi(r.left / w, r.top / h, r.right / w, r.bottom / h).clamped()) else onNo() }
                    pBtn = 0; return true
                }
                mode = 0; return true
            }
        }
        return super.onTouchEvent(e)
    }
}
