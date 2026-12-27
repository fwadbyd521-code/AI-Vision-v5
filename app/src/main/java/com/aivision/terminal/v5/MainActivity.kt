package com.aivision.terminal.v5
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: OverlayPreferences
    private lateinit var tvPlatform: TextView
    private lateinit var tvResult: TextView
    private var cropView: OverlayCropView? = null
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? -> if (uri != null) analyzeUri(uri) }
    private val liveLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res -> if (res.resultCode == Activity.RESULT_OK && res.data != null) startLive(res.resultCode, res.data!!) }
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_main)
        prefs = OverlayPreferences(this)
        tvPlatform = findViewById(R.id.tvPlatform)
        tvResult = findViewById(R.id.tvResult)
        findViewById<Button>(R.id.btnSwitchPlatform).setOnClickListener {
            val n = TradingPlatforms.next(prefs.selectedPlatformId)
            prefs.selectedPlatformId = n.id
            refreshUi()
        }
        findViewById<Button>(R.id.btnCalibrate).setOnClickListener { startCrop() }
        findViewById<Button>(R.id.btnStartLive).setOnClickListener { startLiveFlow() }
        findViewById<Button>(R.id.btnPickImage).setOnClickListener { pickImage.launch("image/*") }
        refreshUi()
        if (intent?.getBooleanExtra("openCrop", false) == true) startCrop()
    }
    override fun onResume() { super.onResume(); if (::prefs.isInitialized) refreshUi() }
    private fun hasOverlay() = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
    private fun refreshUi() {
        val p = TradingPlatforms.byId(prefs.selectedPlatformId)
        val ok = if (hasOverlay()) "مفعّلة" else "غير مفعّلة"
        tvPlatform.text = "المنصة: ${p.name} | النافذة: $ok"
    }
    private fun startLiveFlow() {
        if (!hasOverlay()) {
            Toast.makeText(this, "فعّل صلاحية العرض فوق التطبيقات أولاً", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        liveLauncher.launch(mpm.createScreenCaptureIntent())
    }
    private fun startLive(code: Int, data: Intent) {
        val i = Intent(this, OverlayService::class.java).putExtra("code", code).putExtra("data", data)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        Toast.makeText(this, "بدأ المسح الحي", Toast.LENGTH_SHORT).show()
    }
    private fun startCrop() {
        if (!hasOverlay()) {
            Toast.makeText(this, "فعّل صلاحية العرض فوق التطبيقات", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (cropView != null) return
        val p = TradingPlatforms.byId(prefs.selectedPlatformId)
        val isLand = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val cur = p.roi(isLand, prefs)
        val v = OverlayCropView(this, cur, { roi ->
            prefs.saveRoi(p.id, isLand, roi)
            removeCrop()
            refreshUi()
            Toast.makeText(this, "تم حفظ منطقة المعايرة", Toast.LENGTH_SHORT).show()
        }, { removeCrop() })
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching { wm.addView(v, lp); cropView = v }
    }
    private fun removeCrop() {
        val v = cropView ?: return
        runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v) }
        cropView = null
    }
    override fun onDestroy() { removeCrop(); super.onDestroy() }
    private fun analyzeUri(uri: Uri) {
        try {
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            if (bmp == null) { tvResult.text = "تعذر قراءة الصورة"; return }
            val a = ChartAnalyzer.analyze(bmp)
            val s = SignalEngine.evaluate(a)
            tvResult.text = "الإشارة: ${s.textArabic()}\nالثقة: ${s.score}%\n" + (if (s.reason != null) "السبب: ${s.reason}\n\n" else "\n") + "الشموع: ${a.candleCount} (${a.bullishCandles}/${a.bearishCandles})\nشراء/بيع: ${a.buyPct}% / ${100 - a.buyPct}%\nالميل: ${a.slopePct}%\nموقع السعر: ${a.positionPct}%\nالنمط: ${a.pattern}\nالثيم: ${a.detectedTheme}"
        } catch (e: Exception) { tvResult.text = "خطأ: ${e.localizedMessage}" }
    }
}
