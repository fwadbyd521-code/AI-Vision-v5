package com.aivision.terminal.v5

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager

object ScreenCaptureManager {
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var resultCode: Int = Activity.RESULT_CANCELED
    private var resultData: Intent? = null

    @Volatile
    private var latestBitmap: Bitmap? = null

    fun setProjectionResult(code: Int, data: Intent?) {
        resultCode = code
        resultData = data?.clone() as? Intent
        stop()
    }

    fun hasProjectionResult(): Boolean =
        resultCode == Activity.RESULT_OK && resultData != null

    fun start(context: Context) {
        if (mediaProjection != null) return
        val data = resultData ?: return
        if (resultCode != Activity.RESULT_OK) return

        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mgr.getMediaProjection(resultCode, data) ?: return

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)

        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        val handler = Handler(Looper.getMainLooper())

        reader.setOnImageAvailableListener({ ir ->
            val image = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * width

                val fullBmp = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888
                )
                fullBmp.copyPixelsFromBuffer(buffer)
                val cleanBmp = Bitmap.createBitmap(fullBmp, 0, 0, width, height)
                if (cleanBmp != fullBmp) fullBmp.recycle()

                latestBitmap?.recycle()
                latestBitmap = cleanBmp
            } catch (_: Throwable) {
            } finally {
                image.close()
            }
        }, handler)

        val vd = runCatching {
            projection.createVirtualDisplay(
                "AIVisionCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )
        }.getOrNull()

        mediaProjection = projection
        imageReader = reader
        virtualDisplay = vd
    }

    fun getCroppedChartBitmap(context: Context): Bitmap? {
        start(context)
        val src = latestBitmap ?: return null
        val prefs = OverlayPreferences(context)
        val roi = prefs.getRoi(prefs.selectedPlatformId, true)
            ?: prefs.getRoi(prefs.selectedPlatformId, false)
            ?: return Bitmap.createBitmap(src)

        val left = (roi.l * src.width).toInt().coerceIn(0, (src.width - 1).coerceAtLeast(0))
        val top = (roi.t * src.height).toInt().coerceIn(0, (src.height - 1).coerceAtLeast(0))
        val right = (roi.r * src.width).toInt().coerceIn(left + 1, src.width)
        val bottom = (roi.b * src.height).toInt().coerceIn(top + 1, src.height)

        val w = (right - left).coerceAtLeast(1)
        val h = (bottom - top).coerceAtLeast(1)
        return runCatching { Bitmap.createBitmap(src, left, top, w, h) }.getOrNull()
    }

    fun stop() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.stop()
        mediaProjection = null
    }
}
