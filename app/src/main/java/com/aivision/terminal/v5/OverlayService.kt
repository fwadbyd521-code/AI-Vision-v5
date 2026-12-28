package com.aivision.terminal.v5
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.util.Locale
class OverlayService : Service() {
    private lateinit var prefs: OverlayPreferences
    private lateinit var wm: WindowManager
    private var root: View? = null
    private var panel: View? = null
    private var bubble: View? = null
    private var tvSig: TextView? = null
    private var tvPlt: TextView? = null
    private var tvScr: TextView? = null
    private var tvEts: TextView? = null
    private var tvDet: TextView? = null
    private var tvWrn: TextView? = null
    private var pbScr: ProgressBar? = null
    private var btnAut: TextView? = null
    private var btnTts: TextView? = null
    private var ov: ChartOverlayView? = null
    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var ir: ImageReader? = null
    private var sw = 0
    private var sh = 0
    private var sd = 0
    private val ui = Handler(Looper.getMainLooper())
    private var wt: HandlerThread? = null
    private var wh: Handler? = null
    private var auto = false
    private var busy = false
    private var minimized = false
    private var opacity = 1f
    private var lp: WindowManager.LayoutParams? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastSpoken = ""
    private val autoTask = object : Runnable { override fun run() { if (auto) { scan(); ui.postDelayed(this, prefs.autoIntervalMs) } } }
    private val cb = object : MediaProjection.Callback() { override fun onStop() { stopSelf() } }
    override fun onCreate() {
        super.onCreate()
        prefs = OverlayPreferences(this)
        opacity = prefs.hudOpacity
        wt = HandlerThread("v5w").also { it.start() }
        wh = Handler(wt!!.looper)
        val ch = NotificationChannel("v5ch", "AI Vision v5", NotificationManager.IMPORTANCE_LOW)
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, "v5ch").setContentTitle("AI Vision v5").setContentText("الخدمة العائمة نشطة").setSmallIcon(android.R.drawable.ic_menu_view).setContentIntent(pi).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(1001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(1001, n)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        setupHud()
        tts = TextToSpeech(this) { st -> if (st == TextToSpeech.SUCCESS) { tts?.language = Locale("ar"); ttsReady = true } }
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
    private fun addOverlayLayer() {
        val v = ChartOverlayView(this)
        val wlp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching { wm.addView(v, wlp); ov = v }
    }
    private fun setupHud() {
        val inf = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater
        val v = inf.inflate(R.layout.overlay_hud, null)
        root = v
        panel = v.findViewById(R.id.hudPanel)
        bubble = v.findViewById(R.id.hudBubble)
        tvSig = v.findViewById(R.id.tvSignal)
        tvPlt = v.findViewById(R.id.tvPlatform)
        tvScr = v.findViewById(R.id.tvScore)
        tvEts = v.findViewById(R.id.tvEts)
        tvDet = v.findViewById(R.id.tvDetails)
        tvWrn = v.findViewById(R.id.tvWarn)
        pbScr = v.findViewById(R.id.pbScore)
        btnAut = v.findViewById(R.id.btnAuto)
        btnTts = v.findViewById(R.id.btnTts)
        val wlp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 120 }
        lp = wlp
        addOverlayLayer()
        wm.addView(v, wlp)
        v.alpha = opacity
        drag(tvSig!!)
        drag(tvPlt!!)
        drag(v.findViewById(R.id.btnMin)) { toggleMin(true) }
        drag(bubble!!) { toggleMin(false) }
        v.findViewById<TextView>(R.id.btnClose).setOnClickListener { stopSelf() }
        v.findViewById<TextView>(R.id.btnScan).setOnClickListener { scan() }
        btnAut?.setOnClickListener { auto = !auto; btnAut?.text = if (auto) "إيقاف" else "تلقائي"; if (auto) ui.post(autoTask) else ui.removeCallbacks(autoTask) }
        v.findViewById<TextView>(R.id.btnPlatform).setOnClickListener { val n = TradingPlatforms.next(prefs.selectedPlatformId); prefs.selectedPlatformId = n.id; tvPlt?.text = "AI Vision · ${n.name}" }
        btnTts?.setOnClickListener { prefs.ttsEnabled = !prefs.ttsEnabled; btnTts?.text = if (prefs.ttsEnabled) "صوت: ON" else "صوت: OFF" }
        v.findViewById<TextView>(R.id.btnOpacity).setOnClickListener { opacity = when { opacity > 0.85f -> 0.7f; opacity > 0.55f -> 0.5f; else -> 1f }; prefs.hudOpacity = opacity; root?.alpha = opacity }
        v.findViewById<TextView>(R.id.btnCrop).setOnClickListener { startActivity(Intent(this, MainActivity::class.java).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); putExtra("openCrop", true) }) }
        tvPlt?.text = "AI Vision · ${TradingPlatforms.byId(prefs.selectedPlatformId).name}"
        btnTts?.text = if (prefs.ttsEnabled) "صوت: ON" else "صوت: OFF"
    }
    private fun toggleMin(min: Boolean) {
        minimized = min
        panel?.visibility = if (min) View.GONE else View.VISIBLE
        bubble?.visibility = if (min) View.VISIBLE else View.GONE
    }
    private fun drag(target: View, onTap: (() -> Unit)? = null) {
        var sx = 0
        var sy = 0
        var dx = 0f
        var dy = 0f
        var moved = false
        target.setOnTouchListener { _, e ->
            val wlp = lp ?: return@setOnTouchListener false
            val r = root ?: return@setOnTouchListener false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = wlp.x; sy = wlp.y; dx = e.rawX; dy = e.rawY; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val mx = (resources.displayMetrics.widthPixels - r.width).coerceAtLeast(0)
                    val my = (resources.displayMetrics.heightPixels - r.height).coerceAtLeast(0)
                    val nx = (sx + (e.rawX - dx).toInt()).coerceIn(0, mx)
                    val ny = (sy + (e.rawY - dy).toInt()).coerceIn(0, my)
                    if (nx != wlp.x || ny != wlp.y) { wlp.x = nx; wlp.y = ny; wm.updateViewLayout(r, wlp); moved = true }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) onTap?.invoke(); true }
                else -> false
            }
        }
    }
    private fun scan() {
        if (busy || mp == null || ir == null) return
        busy = true
        root?.alpha = 0f
        ov?.alpha = 0f
        ui.postDelayed({
            wh?.post {
                val bmp = grab()
                if (bmp != null) {
                    val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val p = TradingPlatforms.byId(prefs.selectedPlatformId)
                    val roi = p.roi(isLand, prefs).clamped()
                    val l = (bmp.width * roi.l).toInt().coerceIn(0, bmp.width - 1)
                    val t = (bmp.height * roi.t).toInt().coerceIn(0, bmp.height - 1)
                    val rr = (bmp.width * roi.r).toInt().coerceIn(l + 1, bmp.width)
                    val bb = (bmp.height * roi.b).toInt().coerceIn(t + 1, bmp.height)
                    val crop = Bitmap.createBitmap(bmp, l, t, rr - l, bb - t)
                    val a = ChartAnalyzer.analyze(crop)
                    val s = SignalEngine.evaluate(a)
                    crop.recycle()
                    ui.post { updateHud(a, s); finishScan() }
                } else {
                    ui.post { finishScan() }
                }
                bmp?.recycle()
            }
        }, 150L)
    }
    private fun finishScan() { busy = false; root?.alpha = opacity; ov?.alpha = opacity }
    private fun grab(): Bitmap? {
        val img = ir?.acquireLatestImage() ?: return null
        return try {
            val pl = img.planes[0]; val buf = pl.buffer; val ps = pl.pixelStride; val rs = pl.rowStride
            val pad = rs - ps * sw; val pw = sw + pad / ps
            val full = Bitmap.createBitmap(pw, sh, Bitmap.Config.ARGB_8888); full.copyPixelsFromBuffer(buf)
            if (pad == 0) full else { val c = Bitmap.createBitmap(full, 0, 0, sw, sh); full.recycle(); c }
        } catch (e: Exception) { null } finally { img.close() }
    }
    private fun updateHud(a: AnalysisResult, s: SignalEngine.Signal) {
        tvSig?.text = s.textArabic()
        when (s.kind) {
            SignalEngine.Kind.BUY, SignalEngine.Kind.STRONG_BUY -> tvSig?.setBackgroundColor(0xFF16A34A.toInt())
            SignalEngine.Kind.SELL, SignalEngine.Kind.STRONG_SELL -> tvSig?.setBackgroundColor(0xFFDC2626.toInt())
            else -> tvSig?.setBackgroundColor(0xFF475569.toInt())
        }
        tvScr?.text = "الثقة: ${s.score}% · الحالة: ${s.kind.name}"
        pbScr?.progress = s.score
        tvDet?.text = "شموع: ${a.candleCount} (${a.bullishCandles}/${a.bearishCandles})\nشراء/بيع: ${a.buyPct}% / ${100 - a.buyPct}%\nميل: ${a.slopePct}% · موقع: ${a.positionPct}%\nنمط: ${a.pattern}"
        tvWrn?.text = s.reason ?: ""
tvEts?.text = run {
            val supPct = a.supportNormY?.let { (it * 100f).toInt() }
            val resPct = a.resistanceNormY?.let { (it * 100f).toInt() }
            val entryStr = "الآن"
            val tpStr = when (s.kind) {
                SignalEngine.Kind.BUY, SignalEngine.Kind.STRONG_BUY ->
                    resPct?.let { "R:$it%" } ?: "+1m"
                SignalEngine.Kind.SELL, SignalEngine.Kind.STRONG_SELL ->
                    supPct?.let { "S:$it%" } ?: "+1m"
                else -> "-"
            }
            val slStr = when (s.kind) {
                SignalEngine.Kind.BUY, SignalEngine.Kind.STRONG_BUY ->
                    supPct?.let { "S:$it%" } ?: "-"
                SignalEngine.Kind.SELL, SignalEngine.Kind.STRONG_SELL ->
                    resPct?.let { "R:$it%" } ?: "-"
                else -> "-"
            }
            if (s.kind == SignalEngine.Kind.BUY || s.kind == SignalEngine.Kind.STRONG_BUY ||
                s.kind == SignalEngine.Kind.SELL || s.kind == SignalEngine.Kind.STRONG_SELL) {
                "دخول: $entryStr | هدف: $tpStr | إيقاف: $slStr"
            } else {
                "دخول: - | هدف: - | إيقاف: -"
            }
        }
        val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val roiNow = TradingPlatforms.byId(prefs.selectedPlatformId).roi(isLand, prefs)
        ov?.update(roiNow, a.supportNormY, a.resistanceNormY, a.peaks, a.troughs, s.kind.name, s.score.toFloat())
        val sp = s.spokenText()
        if (prefs.ttsEnabled && ttsReady && sp.isNotEmpty() && sp != lastSpoken) { tts?.speak(sp, TextToSpeech.QUEUE_FLUSH, null, "v5"); lastSpoken = sp }
    }
    override fun onDestroy() {
        auto = false
        ui.removeCallbacksAndMessages(null)
        vd?.release(); vd = null
        ir?.close(); ir = null
        mp?.unregisterCallback(cb); mp?.stop(); mp = null
        wt?.quitSafely()
        if (::wm.isInitialized) { root?.let { runCatching { wm.removeView(it) } }; ov?.let { runCatching { wm.removeView(it) } } }
        tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }
}
