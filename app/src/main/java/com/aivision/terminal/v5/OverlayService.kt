package com.aivision.terminal.v5

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.*
import android.widget.Button
import android.widget.TextView
import androidx.core.app.NotificationCompat
class OverlayService : Service() {
    private lateinit var prefs: OverlayPreferences
    private lateinit var wm: WindowManager
    private var hud: View? = null
    private var tvSig: TextView? = null
    private var tvScr: TextView? = null
    private var tvDet: TextView? = null
    private var tvWrn: TextView? = null
    private var btnAut: Button? = null
    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var ir: ImageReader? = null
    private var sw = 0; private var sh = 0; private var sd = 0
    private val ui = Handler(Looper.getMainLooper())
    private var wt: HandlerThread? = null
    private var wh: Handler? = null
    private var auto = false; private var busy = false
    private val autoTask = object : Runnable { override fun run() { if (auto) { scan(); ui.postDelayed(this, 2500L) } } }
    private val cb = object : MediaProjection.Callback() { override fun stop() {} override fun onStop() { stopSelf() } }
    override fun onCreate() {
        super.onCreate()
        prefs = OverlayPreferences(this)
        wt = HandlerThread("v5worker").also { it.start() }
        wh = Handler(wt!!.looper)
        val ch = NotificationChannel("v5ch", "AI Vision v5", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, "v5ch").setContentTitle("AI Vision v5").setContentText("الخدمة العائمة نشطة").setSmallIcon(android.R.drawable.ic_menu_view).setContentIntent(pi).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(1001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(1001, n)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        setupHud()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val code = intent?.getIntExtra("code", 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra("data", Intent::class.java) else @Suppress("DEPRECATION") intent?.getParcelableExtra("data")
        if (code != 0 && data != null) setupProjection(code, data)
        return START_STICKY
    }
    private fun setupProjection(code: Int, data: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mp = mgr.getMediaProjection(code, data)
        mp?.registerCallback(cb, ui)
        val dm = resources.displayMetrics
        sw = dm.widthPixels; sh = dm.heightPixels; sd = dm.densityDpi
        ir = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 2)
        vd = mp?.createVirtualDisplay("v5vd", sw, sh, sd, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir?.surface, null, wh)
        scan()
    }
    private fun setupHud() {
        val inf = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        val v = inf.inflate(R.layout.overlay_hud, null)
        tvSig = v.findViewById(R.id.tvSignal)
        tvScr = v.findViewById(R.id.tvScore)
        tvDet = v.findViewById(R.id.tvDetails)
        tvWrn = v.findViewById(R.id.tvWarn)
        btnAut = v.findViewById(R.id.btnAuto)
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 20; y = 120 }
        wm.addView(v, lp); hud = v
        drag(tvSig!!, lp)
        v.findViewById<Button>(R.id.btnScan).setOnClickListener { scan() }
        btnAut?.setOnClickListener { auto = !auto; btnAut?.text = if (auto) "إيقاف" else "تلقائي"; if (auto) ui.post(autoTask) else ui.removeCallbacks(autoTask) }
        v.findViewById<Button>(R.id.btnClose).setOnClickListener { stopSelf() }
    }
    private fun drag(target: View, lp: WindowManager.LayoutParams) {
        var sx = 0; var sy = 0; var dx = 0f; var dy = 0f
        target.setOnTouchListener { _, e -> when (e.actionMasked) { MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; dx = e.rawX; dy = e.rawY; true }; MotionEvent.ACTION_MOVE -> { lp.x = sx + (dx - e.rawX).toInt(); lp.y = sy + (dy - e.rawY).toInt(); wm.updateViewLayout(target, lp); true }; else -> false } }
    }
    private fun scan() {
        if (busy || mp == null || ir == null) return
        busy = true; hud?.alpha = 0f
        ui.postDelayed({
            wh?.post {
                val bmp = grab()
                if (bmp != null) {
                    val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val p = TradingPlatforms.byId(prefs.selectedPlatformId)
                    val roi = p.roi(isLand, prefs).clamped()
                    val l = (bmp.width * roi.l).toInt().coerceIn(0, bmp.width - 1)
                    val t = (bmp.height * roi.t).toInt().coerceIn(0, bmp.height - 1)
                    val cw = (bmp.width * roi.r).toInt().coerceIn(l + 1, bmp.width) - l
                    val ch = (bmp.height * roi.b).toInt().coerceIn(t + 1, bmp.height) - t
                    val crop = Bitmap.createBitmap(bmp, l, t, cw, ch)
                    val a = ChartAnalyzer.analyze(crop)
                    val s = SignalEngine.evaluate(a)
                    crop.recycle()
                    ui.post { updateHud(a, s); finishScan() }
                } else { ui.post { finishScan() } }
                bmp?.recycle()
            }
        }, 150L)
    }
    private fun finishScan() { busy = false; hud?.alpha = 1f }
    private fun grab(): Bitmap? {
        val img = ir?.acquireLatestImage() ?: return null
        return try {
            val pl = img.planes[0]; val buf = pl.buffer; val ps = pl.pixelStride; val rs = pl.rowStride
            val pad = rs - ps * sw; val pw = sw + pad / ps
            val full = Bitmap.createBitmap(pw, sh, Bitmap.Config.ARGB_8888); full.copyPixelsFromBuffer(buf)
            if (pad == 0) full else { val clean = Bitmap.createBitmap(full, 0, 0, sw, sh); full.recycle(); clean }
        } catch (e: Exception) { null } finally { img.close() }
    }
    private fun updateHud(a: AnalysisResult, s: SignalEngine.Signal) {
        tvSig?.text = s.textArabic()
        tvScr?.text = "الثقة: ${s.score}% · الحالة: ${s.kind.name}"
        tvDet?.text = "شموع: ${a.candleCount} (${a.bullishCandles}/${a.bearishCandles})\nشراء/بيع: ${a.buyPct}% / ${100 - a.buyPct}%\nميل: ${a.slopePct}% · موقع: ${a.positionPct}%\nنمط: ${a.pattern}"
        tvWrn?.text = s.reason ?: ""
    }
    override fun onDestroy() {
        auto = false; ui.removeCallbacksAndMessages(null)
        vd?.release(); vd = null; ir?.close(); ir = null
        mp?.unregisterCallback(cb); mp?.stop(); mp = null
        wt?.quitSafely()
        if (::wm.isInitialized) hud?.let { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
