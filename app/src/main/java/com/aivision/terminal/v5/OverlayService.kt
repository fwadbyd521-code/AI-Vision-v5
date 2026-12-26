package com.aivision.terminal.v5

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import java.util.Locale
import kotlin.math.abs

class OverlayService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_STOP = "com.aivision.terminal.v5.ACTION_STOP"
        const val ACTION_HIDE_HUD = "com.aivision.terminal.v5.ACTION_HIDE_HUD"
        const val ACTION_SHOW_BUBBLE = "com.aivision.terminal.v5.ACTION_SHOW_BUBBLE"
        private const val CHANNEL_ID = "ai_vision_overlay_v5"
        private const val NOTIF_ID = 502
        private const val AUTO_SCAN_MS = 2500L
        private const val TTS_COOLDOWN_MS = 12_000L
    }

    private lateinit var windowManager: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var hudView: View? = null
    private var hudParams: WindowManager.LayoutParams? = null
    private var bubbleView: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var chartOverlayView: ChartOverlayView? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var audioEnabled = true
    private var touchLocked = false
    private var autoScanEnabled = false
    private var isMinimized = false

    private var lastSpokenKey = ""
    private var lastSpokenAtMs = 0L

    private val autoScanRunnable = object : Runnable {
        override fun run() {
            if (!autoScanEnabled) return
            runScanCycle()
            mainHandler.postDelayed(this, AUTO_SCAN_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        runCatching { startForegroundServiceNotification() }
        runCatching { tts = TextToSpeech(this, this) }
        if (Settings.canDrawOverlays(this)) {
            runCatching { showBubble() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
            if (intent?.action == ACTION_HIDE_HUD) {
                removeHud()
                showBubble()
                return START_STICKY
            }
            if (intent?.action == ACTION_SHOW_BUBBLE) {
                removeHud()
                showBubble()
                return START_STICKY
            }
        if (hudView == null && bubbleView == null) {
            // showHud()
            showBubble()
        }
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("ar"))
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    private fun startForegroundServiceNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AI Vision HUD",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("AI Vision Terminal v5.2")
            .setContentText("اللوحة العائمة قيد التشغيل")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        startForeground(NOTIF_ID, notification)
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun buildLayoutParams(
        width: Int,
        height: Int,
        x: Int,
        y: Int,
        locked: Boolean
    ): WindowManager.LayoutParams {
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val flags = if (locked) {
            baseFlags
        } else {
            baseFlags
        }
        return WindowManager.LayoutParams(width, height, overlayType(), flags, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }
    }

    private fun showHud() {
        // removeBubble()
        if (hudView != null) return

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_hud, null)
        val params = buildLayoutParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            x = 24,
            y = 180,
            locked = touchLocked
        )
        hudParams = params

        val tvSignal = view.findViewById<TextView>(R.id.tvSignal)
        val tvScore = view.findViewById<TextView>(R.id.tvScore)
        val btnScan = view.findViewById<Button>(R.id.btnScan)
        val btnAuto = view.findViewById<Button>(R.id.btnAuto)
        val btnClose = view.findViewById<Button>(R.id.btnClose)

        attachDragListener(tvSignal, params) {
            hudView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
        }

        tvScore.setOnLongClickListener {
            isMinimized = true
            // showBubble()
            true
        }

        btnScan.setOnClickListener { runScanCycle() }

        btnAuto.setOnClickListener {
            autoScanEnabled = !autoScanEnabled
            btnAuto.alpha = if (autoScanEnabled) 1.0f else 0.7f
            mainHandler.removeCallbacks(autoScanRunnable)
            if (autoScanEnabled) {
                mainHandler.post(autoScanRunnable)
            }
        }

        btnClose.setOnClickListener { stopSelf() }

        renderSignalState(
            signalText = "WAIT",
                    scoreText = "الثقة: 30% · الحالة: WAIT",
                    detailsText = "E: -- | T: -- | S: --",
                    warnText = "انتظار · WAIT",
            colorHex = "#475569",
            speakKey = ""
        )

        windowManager.addView(view, params)
        hudView = view
    }

    private fun showBubble() {
        // removeHud()
        if (bubbleView != null) return

        val sizePx = (54 * resources.displayMetrics.density).toInt()
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#0F172A"))
            setStroke((2 * resources.displayMetrics.density).toInt(), Color.parseColor("#38BDF8"))
        }

        val bubble = TextView(this).apply {
            text = "AI"
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            background = bg
        }

        val params = buildLayoutParams(sizePx, sizePx, 20, 280, locked = false)
        bubbleParams = params

        attachDragListener(bubble, params) {
            bubbleView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
        }
        bubble.setOnClickListener {
            isMinimized = false
            showHud()
        }

        windowManager.addView(bubble, params)
        bubbleView = bubble
    }

    fun setTouchLocked(locked: Boolean) {
        touchLocked = locked
        val view = hudView ?: return
        val params = hudParams ?: return
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        params.flags = if (locked) baseFlags else baseFlags
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    fun setAudioEnabled(enabled: Boolean) {
        audioEnabled = enabled
    }

    private fun runScanCycle() {
        val result = SignalEngine.evaluate(AnalysisResult.empty("WAIT"))
        val label = result.textArabic()
        val normalizedAction = when {
                    label.contains("شراء", ignoreCase = true) || label.contains("BUY", ignoreCase = true) -> "BUY"
                    label.contains("بيع", ignoreCase = true) || label.contains("SELL", ignoreCase = true) -> "SELL"
            else -> "WAIT"
        }

        val colorHex = when (normalizedAction) {
            "BUY" -> "#16A34A"
            "SELL" -> "#DC2626"
            else -> "#475569"
        }

        renderSignalState(
            signalText = label,
                    scoreText = "الثقة: ${result.score}% · الحالة: $normalizedAction",
                    detailsText = "E: -- | T: -- | S: --",
            warnText = result.reason.orEmpty(),
            colorHex = colorHex,
            speakKey = if (normalizedAction == "WAIT") "" else normalizedAction
        )
    }

    private fun renderSignalState(
        signalText: String,
        scoreText: String,
        detailsText: String,
        warnText: String,
        colorHex: String,
        speakKey: String
    ) {
        val view = hudView ?: return
        view.findViewById<TextView>(R.id.tvSignal).apply {
            text = signalText
            setBackgroundColor(Color.parseColor(colorHex))
        }
        view.findViewById<TextView>(R.id.tvScore).text = scoreText
        view.findViewById<TextView>(R.id.tvDetails).text = detailsText
        view.findViewById<TextView>(R.id.tvWarn).text = warnText

        if (speakKey.isNotEmpty()) {
            speakWithCooldown(
                key = speakKey,
                phrase = if (speakKey.startsWith("BUY")) "إشارة شراء" else "إشارة بيع"
            )
        }
    }

    private fun speakWithCooldown(key: String, phrase: String) {
        if (!audioEnabled || !ttsReady) return
        val now = SystemClock.elapsedRealtime()
        if (key == lastSpokenKey && (now - lastSpokenAtMs) < TTS_COOLDOWN_MS) return
        lastSpokenKey = key
        lastSpokenAtMs = now
        tts?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "hud_${now}")
    }

    private fun attachDragListener(
        target: View,
        params: WindowManager.LayoutParams,
        onMove: () -> Unit
    ) {
        var initialX = 0
        var initialY = 0
        var downX = 0f
        var downY = 0f
        var moved = false

        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downX = event.rawX
                    downY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    params.x = (initialX + dx).coerceAtLeast(0)
                    params.y = (initialY + dy).coerceAtLeast(0)
                    onMove()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) target.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun removeHud() {
        hudView?.let { runCatching { windowManager.removeView(it) } }
        hudView = null
        hudParams = null
    }

    private fun removeBubble() {
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
    }

    override fun onDestroy() {
        autoScanEnabled = false
        mainHandler.removeCallbacks(autoScanRunnable)
        removeHud()
        removeBubble()
        chartOverlayView?.let { runCatching { windowManager.removeView(it) } }
        chartOverlayView = null
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
