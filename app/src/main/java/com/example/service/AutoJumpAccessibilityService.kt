package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.example.engine.DetectionConfig
import com.example.engine.MoveAction
import com.example.engine.OverlayControllerState
import kotlin.math.min

/**
 * Layanan Aksesibilitas untuk menjalankan ketukan tombol lompat dan geseran joystick
 * virtual menggunakan AccessibilityService.dispatchGesture secara real-time di atas game.
 */
class AutoJumpAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var isDispatching = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        OverlayControllerState.updateStatus {
            it.copy(
                isAccessibilityConnected = true,
                statusBanner = "Aksesibilitas siap — auto lompat tersedia"
            )
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Tidak membaca isi jendela game (hemat baterai & privasi terjaga).
    }

    override fun onInterrupt() {
        stopActiveGestures()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        clearInstance()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearInstance()
        super.onDestroy()
    }

    private fun clearInstance() {
        if (instance === this) instance = null
        isDispatching = false
        OverlayControllerState.updateStatus {
            it.copy(
                isAccessibilityConnected = false,
                isAutoJumpActive = false
            )
        }
    }

    fun stopActiveGestures() {
        isDispatching = false
    }

    /**
     * Menjalankan gestur kombinasi: geser joystick ke arah langkah aman + ketuk tombol lompat
     * bila strategi mengharuskan melompati ubin merah.
     */
    fun executeAction(
        action: MoveAction,
        config: DetectionConfig,
        screenWidth: Int,
        screenHeight: Int
    ): Boolean {
        if (action == MoveAction.HOLD_SAFE || action == MoveAction.EMERGENCY_STOP) return false
        if (isDispatching) return false

        val minDim = min(screenWidth, screenHeight).toFloat()
        val joyX = (config.joystickCenterX * screenWidth).coerceIn(16f, screenWidth - 16f)
        val joyY = (config.joystickCenterY * screenHeight).coerceIn(16f, screenHeight - 16f)
        val joyRadius = (config.joystickRadiusNorm * minDim * 1.45f).coerceIn(40f, minDim * 0.25f)
        val targetX = (joyX + action.dx * joyRadius).coerceIn(16f, screenWidth - 16f)
        val targetY = (joyY + action.dy * joyRadius).coerceIn(16f, screenHeight - 16f)

        val stepDuration = config.stepDurationMs.toLong().coerceIn(80L, 900L)
        val gestureBuilder = GestureDescription.Builder()

        val movePath = Path().apply {
            moveTo(joyX, joyY)
            if (action.dx != 0f || action.dy != 0f) {
                lineTo(targetX, targetY)
            } else {
                lineTo(joyX, joyY - joyRadius * 0.6f)
            }
        }
        gestureBuilder.addStroke(
            GestureDescription.StrokeDescription(movePath, 0L, stepDuration)
        )

        if (action.requiresJump) {
            val jumpX = (config.jumpButtonX * screenWidth).coerceIn(16f, screenWidth - 16f)
            val jumpY = (config.jumpButtonY * screenHeight).coerceIn(16f, screenHeight - 16f)
            val jumpPath = Path().apply {
                moveTo(jumpX, jumpY)
                lineTo(jumpX + 1f, jumpY + 1f)
            }
            val startDelay = 35L.coerceAtMost(stepDuration / 2)
            gestureBuilder.addStroke(
                GestureDescription.StrokeDescription(jumpPath, startDelay, 70L)
            )
        }

        return dispatchSafe(gestureBuilder.build(), action)
    }

    /**
     * Mengetuk tombol lompat sekali untuk memastikan posisi reticle kalibrasi akurat.
     */
    fun performTestJump(config: DetectionConfig, screenWidth: Int, screenHeight: Int): Boolean {
        val jumpX = (config.jumpButtonX * screenWidth).coerceIn(16f, screenWidth - 16f)
        val jumpY = (config.jumpButtonY * screenHeight).coerceIn(16f, screenHeight - 16f)
        val path = Path().apply {
            moveTo(jumpX, jumpY)
            lineTo(jumpX + 1f, jumpY + 1f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 85L))
            .build()
        return dispatchSafe(gesture, MoveAction.JUMP_FORWARD)
    }

    private fun dispatchSafe(gesture: GestureDescription, action: MoveAction): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
        isDispatching = true
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    isDispatching = false
                    OverlayControllerState.recordExecutedAction(action)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    isDispatching = false
                }
            },
            mainHandler
        )
        if (!dispatched) {
            isDispatching = false
        }
        return dispatched
    }

    companion object {
        @Volatile
        var instance: AutoJumpAccessibilityService? = null
            private set
    }
}
