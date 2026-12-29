package com.example.service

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
import android.os.HandlerThread
import android.view.Display
import android.view.WindowManager
import com.example.engine.MoveAction
import com.example.engine.OverlayControllerState
import com.example.engine.TilePathDetector
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Mengelola tangkapan layar MediaProjection berkecepatan ringan (~6-10 FPS)
 * untuk dianalisis oleh TilePathDetector dan meneruskan perintah gerak ke
 * AutoJumpAccessibilityService saat mode Auto Lompat aktif.
 */
class ScreenCaptureManager(
    private val context: Context,
    private val onProjectionStopped: () -> Unit
) {
    private val detector = TilePathDetector()
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val displayManager = context.getSystemService(DisplayManager::class.java)

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handlerThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private var lastFrameProcessMs = 0L
    private var lastActionDispatchMs = 0L
    private var smoothedFps = 0f

    private var captureWidth = 480
    private var captureHeight = 270

    fun isRunning(): Boolean = mediaProjection != null && virtualDisplay != null

    fun start(resultCode: Int, data: Intent): Boolean {
        stop()
        val projectionManager = context.getSystemService(MediaProjectionManager::class.java)
        val projection = projectionManager?.getMediaProjection(resultCode, data) ?: return false

        val thread = HandlerThread("ObbyCaptureThread").also { it.start() }
        val handler = Handler(thread.looper)
        handlerThread = thread
        captureHandler = handler

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                handler.post {
                    stopInternal()
                    onProjectionStopped()
                }
            }
        }, handler)

        val (screenW, screenH, densityDpi) = getScreenSpec()
        val maxEdge = 480f
        val scale = (maxEdge / max(screenW, screenH).toFloat()).coerceAtMost(1f)
        captureWidth = max(160, (screenW * scale).roundToInt())
        captureHeight = max(160, (screenH * scale).roundToInt())

        val reader = ImageReader.newInstance(
            captureWidth,
            captureHeight,
            PixelFormat.RGBA_8888,
            2
        )
        reader.setOnImageAvailableListener({ ir ->
            processNextFrame(ir)
        }, handler)

        val vd = projection.createVirtualDisplay(
            "ObbyPilotCapture",
            captureWidth,
            captureHeight,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )

        mediaProjection = projection
        imageReader = reader
        virtualDisplay = vd

        OverlayControllerState.updateStatus {
            it.copy(
                isProjectionActive = true,
                isScanningActive = true,
                statusBanner = "Pemindaian layar aktif"
            )
        }
        return true
    }

    private fun processNextFrame(reader: ImageReader) {
        val image = try {
            reader.acquireLatestImage()
        } catch (_: Throwable) {
            null
        } ?: return

        try {
            val status = OverlayControllerState.status.value
            val config = OverlayControllerState.config.value

            if (!status.isScanningActive && !status.isAutoJumpActive) {
                return
            }

            val now = System.currentTimeMillis()
            val minInterval = config.scanIntervalMs.toLong().coerceIn(70L, 600L)
            if (now - lastFrameProcessMs < minInterval) {
                return
            }

            val deltaMs = (now - lastFrameProcessMs).coerceAtLeast(1L)
            val instFps = (1000f / deltaMs).coerceIn(0f, 30f)
            smoothedFps = if (smoothedFps == 0f) instFps else smoothedFps * 0.7f + instFps * 0.3f
            lastFrameProcessMs = now

            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width

            val paddedWidth = image.width + rowPadding / max(1, pixelStride)
            val tempBitmap = Bitmap.createBitmap(
                paddedWidth,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            tempBitmap.copyPixelsFromBuffer(buffer)

            val bitmap = if (paddedWidth != image.width) {
                Bitmap.createBitmap(tempBitmap, 0, 0, image.width, image.height).also {
                    tempBitmap.recycle()
                }
            } else {
                tempBitmap
            }

            val result = detector.analyzeBitmap(bitmap, config)
            bitmap.recycle()

            OverlayControllerState.recordDetection(result, smoothedFps)

            if (status.isAutoJumpActive) {
                val cooldown = config.jumpCooldownMs.toLong().coerceIn(180L, 1600L)
                if (now - lastActionDispatchMs >= cooldown) {
                    val acc = AutoJumpAccessibilityService.instance
                    if (acc != null) {
                        val (screenW, screenH, _) = getScreenSpec()
                        if (result.nextAction == MoveAction.EMERGENCY_STOP && config.autoStopOnDanger) {
                            acc.stopActiveGestures()
                        } else if (result.nextAction != MoveAction.HOLD_SAFE) {
                            val ok = acc.executeAction(result.nextAction, config, screenW, screenH)
                            if (ok) lastActionDispatchMs = now
                        }
                    }
                }
            }
        } finally {
            image.close()
        }
    }

    fun getScreenSpec(): Triple<Int, Int, Int> {
        val dpi = context.resources.displayMetrics.densityDpi
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            Triple(bounds.width().coerceAtLeast(1), bounds.height().coerceAtLeast(1), dpi)
        } else {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.getRealMetrics(dm)
            Triple(
                dm.widthPixels.coerceAtLeast(context.resources.displayMetrics.widthPixels),
                dm.heightPixels.coerceAtLeast(context.resources.displayMetrics.heightPixels),
                dpi
            )
        }
    }

    fun stop() {
        val handler = captureHandler
        if (handler != null && Thread.currentThread() != handlerThread) {
            handler.post { stopInternal() }
        } else {
            stopInternal()
        }
    }

    private fun stopInternal() {
        try {
            virtualDisplay?.release()
        } catch (_: Throwable) { }
        virtualDisplay = null

        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Throwable) { }
        imageReader = null

        try {
            mediaProjection?.stop()
        } catch (_: Throwable) { }
        mediaProjection = null

        try {
            handlerThread?.quitSafely()
        } catch (_: Throwable) { }
        handlerThread = null
        captureHandler = null

        smoothedFps = 0f
        OverlayControllerState.updateStatus {
            it.copy(
                isProjectionActive = false,
                isScanningActive = false,
                isAutoJumpActive = false,
                currentFps = 0f
            )
        }
    }
}
