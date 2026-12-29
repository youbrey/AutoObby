package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.example.engine.DetectionConfig
import com.example.engine.DetectionResult
import com.example.engine.TileType
import kotlin.math.min

/**
 * Layer panduan AR transparan (non-touchable) yang digambar langsung di atas layar game.
 * Menampilkan trapesium deteksi, penanda kotak kuning (aman) & merah (bahaya),
 * garis jalur aman A*, serta posisi target joystick & tombol lompat.
 */
class ArGuideOverlayView(context: Context) : View(context) {

    private var config: DetectionConfig = DetectionConfig()
    private var detection: DetectionResult? = null

    private val roiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#B000D4FF")
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }

    private val safeTileStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#AA00E676")
    }

    private val safeTileFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2400E676")
    }

    private val dangerTileFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#35FF2E43")
    }

    private val dangerXPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.parseColor("#CCFF2E43")
        strokeCap = Paint.Cap.ROUND
    }

    private val pathGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 14f
        color = Color.parseColor("#5500E676")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val pathCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.parseColor("#FF00E676")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FFFFD600")
    }

    private val reticlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.parseColor("#CC00D4FF")
    }

    private val reticleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#2200D4FF")
    }

    private val jumpReticlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.parseColor("#CCFFD600")
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 24f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val reusablePath = Path()

    fun updateState(newConfig: DetectionConfig, newResult: DetectionResult?) {
        config = newConfig
        detection = newResult
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        val res = detection
        if (config.showArGuide) {
            // Draw ROI perspective trapezoid
            reusablePath.reset()
            reusablePath.moveTo(config.topLeftX * w, config.topY * h)
            reusablePath.lineTo(config.topRightX * w, config.topY * h)
            reusablePath.lineTo(config.bottomRightX * w, config.bottomY * h)
            reusablePath.lineTo(config.bottomLeftX * w, config.bottomY * h)
            reusablePath.close()
            canvas.drawPath(reusablePath, roiPaint)

            if (res != null) {
                for (row in res.grid) {
                    for (cell in row) {
                        reusablePath.reset()
                        reusablePath.moveTo(cell.topLeft.x * w, cell.topLeft.y * h)
                        reusablePath.lineTo(cell.topRight.x * w, cell.topRight.y * h)
                        reusablePath.lineTo(cell.bottomRight.x * w, cell.bottomRight.y * h)
                        reusablePath.lineTo(cell.bottomLeft.x * w, cell.bottomLeft.y * h)
                        reusablePath.close()

                        when (cell.type) {
                            TileType.SAFE_YELLOW -> {
                                canvas.drawPath(reusablePath, safeTileFillPaint)
                                canvas.drawPath(reusablePath, safeTileStrokePaint)
                            }
                            TileType.DANGER_RED -> {
                                canvas.drawPath(reusablePath, dangerTileFillPaint)
                                val cx = cell.center.x * w
                                val cy = cell.center.y * h
                                val s = 9f
                                canvas.drawLine(cx - s, cy - s, cx + s, cy + s, dangerXPaint)
                                canvas.drawLine(cx + s, cy - s, cx - s, cy + s, dangerXPaint)
                            }
                            TileType.UNKNOWN -> Unit
                        }
                    }
                }

                // Draw glowing safe path polyline
                if (res.safePath.size >= 2) {
                    reusablePath.reset()
                    val first = res.safePath.first().center
                    reusablePath.moveTo(first.x * w, first.y * h)
                    for (i in 1 until res.safePath.size) {
                        val pt = res.safePath[i].center
                        reusablePath.lineTo(pt.x * w, pt.y * h)
                    }
                    canvas.drawPath(reusablePath, pathGlowPaint)
                    canvas.drawPath(reusablePath, pathCorePaint)

                    for (step in res.safePath) {
                        canvas.drawCircle(step.center.x * w, step.center.y * h, 7f, nodePaint)
                    }
                }
            }
        }

        if (config.showControlTargets) {
            val minDim = min(w, h)
            val joyX = config.joystickCenterX * w
            val joyY = config.joystickCenterY * h
            val joyR = (config.joystickRadiusNorm * minDim * 0.9f).coerceAtLeast(32f)
            canvas.drawCircle(joyX, joyY, joyR, reticleFillPaint)
            canvas.drawCircle(joyX, joyY, joyR, reticlePaint)
            canvas.drawText("JOY", joyX, joyY + 8f, labelPaint)

            val jumpX = config.jumpButtonX * w
            val jumpY = config.jumpButtonY * h
            val jumpR = (minDim * 0.062f).coerceAtLeast(28f)
            canvas.drawCircle(jumpX, jumpY, jumpR, reticleFillPaint)
            canvas.drawCircle(jumpX, jumpY, jumpR, jumpReticlePaint)
            canvas.drawText("LOMPAT", jumpX, jumpY + 8f, labelPaint)
        }
    }
}
