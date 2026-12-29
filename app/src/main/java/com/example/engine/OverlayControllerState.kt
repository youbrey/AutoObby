package com.example.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Status runtime real-time yang menghubungkan Dashboard UI, FloatingOverlayService,
 * ScreenCaptureManager, dan AutoJumpAccessibilityService.
 */
data class RuntimeStatus(
    val isOverlayRunning: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val isProjectionActive: Boolean = false,
    val isScanningActive: Boolean = false,
    val isAutoJumpActive: Boolean = false,
    val isCalibrationDragMode: Boolean = false,
    val latestDetection: DetectionResult? = null,
    val totalJumpsExecuted: Int = 0,
    val totalSafeSteps: Int = 0,
    val currentFps: Float = 0f,
    val lastAction: MoveAction = MoveAction.HOLD_SAFE,
    val statusBanner: String = "Siaga — aktifkan layanan untuk mulai"
)

object OverlayControllerState {
    private val _config = MutableStateFlow(DetectionConfig())
    val config: StateFlow<DetectionConfig> = _config.asStateFlow()

    private val _status = MutableStateFlow(RuntimeStatus())
    val status: StateFlow<RuntimeStatus> = _status.asStateFlow()

    fun updateConfig(transform: (DetectionConfig) -> DetectionConfig) {
        _config.update(transform)
    }

    fun setConfig(newConfig: DetectionConfig) {
        _config.value = newConfig
    }

    fun updateStatus(transform: (RuntimeStatus) -> RuntimeStatus) {
        _status.update(transform)
    }

    fun recordDetection(result: DetectionResult, fps: Float) {
        _status.update {
            it.copy(
                latestDetection = result,
                currentFps = fps,
                lastAction = result.nextAction,
                statusBanner = result.statusMessage
            )
        }
    }

    fun recordExecutedAction(action: MoveAction) {
        _status.update {
            it.copy(
                lastAction = action,
                totalJumpsExecuted = if (action.requiresJump) it.totalJumpsExecuted + 1 else it.totalJumpsExecuted,
                totalSafeSteps = if (action != MoveAction.HOLD_SAFE && action != MoveAction.EMERGENCY_STOP) {
                    it.totalSafeSteps + 1
                } else {
                    it.totalSafeSteps
                }
            )
        }
    }

    fun resetCounters() {
        _status.update {
            it.copy(
                totalJumpsExecuted = 0,
                totalSafeSteps = 0,
                lastAction = MoveAction.HOLD_SAFE
            )
        }
    }
}
