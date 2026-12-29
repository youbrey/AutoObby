package com.example.data

import android.content.Context
import com.example.engine.CameraPreset
import com.example.engine.DetectionConfig
import com.example.engine.NavigationMode

/**
 * Menyimpan konfigurasi deteksi HSV, perspektif grid, dan koordinat tombol
 * menggunakan SharedPreferences agar ringan dan aman lintas Activity & Service.
 */
class ConfigRepository(context: Context) {

    private val prefs = context.getSharedPreferences("obbypilot_config", Context.MODE_PRIVATE)

    fun load(): DetectionConfig {
        val presetName = prefs.getString("preset", CameraPreset.CLOSE_VIEW.name)
        val modeName = prefs.getString("mode", NavigationMode.HYBRID_A_STAR.name)

        return DetectionConfig(
            preset = runCatching { CameraPreset.valueOf(presetName ?: "") }
                .getOrDefault(CameraPreset.CLOSE_VIEW),
            mode = runCatching { NavigationMode.valueOf(modeName ?: "") }
                .getOrDefault(NavigationMode.HYBRID_A_STAR),
            gridRows = prefs.getInt("gridRows", 6),
            gridCols = prefs.getInt("gridCols", 7),
            topY = prefs.getFloat("topY", 0.08f),
            bottomY = prefs.getFloat("bottomY", 0.56f),
            topLeftX = prefs.getFloat("topLeftX", 0.25f),
            topRightX = prefs.getFloat("topRightX", 0.68f),
            bottomLeftX = prefs.getFloat("bottomLeftX", 0.08f),
            bottomRightX = prefs.getFloat("bottomRightX", 0.78f),
            playerAnchorX = prefs.getFloat("playerAnchorX", 0.52f),
            yellowHueMin = prefs.getFloat("yellowHueMin", 36f),
            yellowHueMax = prefs.getFloat("yellowHueMax", 72f),
            yellowSatMin = prefs.getFloat("yellowSatMin", 0.34f),
            yellowValMin = prefs.getFloat("yellowValMin", 0.45f),
            redHueLowMax = prefs.getFloat("redHueLowMax", 22f),
            redHueHighMin = prefs.getFloat("redHueHighMin", 335f),
            redSatMin = prefs.getFloat("redSatMin", 0.46f),
            redValMin = prefs.getFloat("redValMin", 0.38f),
            redDangerSensitivity = prefs.getFloat("redDangerSensitivity", 0.28f),
            joystickCenterX = prefs.getFloat("joystickCenterX", 0.14f),
            joystickCenterY = prefs.getFloat("joystickCenterY", 0.79f),
            joystickRadiusNorm = prefs.getFloat("joystickRadiusNorm", 0.075f),
            jumpButtonX = prefs.getFloat("jumpButtonX", 0.895f),
            jumpButtonY = prefs.getFloat("jumpButtonY", 0.845f),
            jumpCooldownMs = prefs.getInt("jumpCooldownMs", 520),
            stepDurationMs = prefs.getInt("stepDurationMs", 260),
            scanIntervalMs = prefs.getInt("scanIntervalMs", 140),
            minSafeRatioGuard = prefs.getFloat("minSafeRatioGuard", 0.15f),
            autoStopOnDanger = prefs.getBoolean("autoStopOnDanger", true),
            overlayOpacity = prefs.getFloat("overlayOpacity", 0.88f),
            showArGuide = prefs.getBoolean("showArGuide", true),
            showControlTargets = prefs.getBoolean("showControlTargets", true),
            autoJumpOnOverlayStart = prefs.getBoolean("autoJumpOnOverlayStart", false)
        )
    }

    fun save(config: DetectionConfig) {
        prefs.edit()
            .putString("preset", config.preset.name)
            .putString("mode", config.mode.name)
            .putInt("gridRows", config.gridRows)
            .putInt("gridCols", config.gridCols)
            .putFloat("topY", config.topY)
            .putFloat("bottomY", config.bottomY)
            .putFloat("topLeftX", config.topLeftX)
            .putFloat("topRightX", config.topRightX)
            .putFloat("bottomLeftX", config.bottomLeftX)
            .putFloat("bottomRightX", config.bottomRightX)
            .putFloat("playerAnchorX", config.playerAnchorX)
            .putFloat("yellowHueMin", config.yellowHueMin)
            .putFloat("yellowHueMax", config.yellowHueMax)
            .putFloat("yellowSatMin", config.yellowSatMin)
            .putFloat("yellowValMin", config.yellowValMin)
            .putFloat("redHueLowMax", config.redHueLowMax)
            .putFloat("redHueHighMin", config.redHueHighMin)
            .putFloat("redSatMin", config.redSatMin)
            .putFloat("redValMin", config.redValMin)
            .putFloat("redDangerSensitivity", config.redDangerSensitivity)
            .putFloat("joystickCenterX", config.joystickCenterX)
            .putFloat("joystickCenterY", config.joystickCenterY)
            .putFloat("joystickRadiusNorm", config.joystickRadiusNorm)
            .putFloat("jumpButtonX", config.jumpButtonX)
            .putFloat("jumpButtonY", config.jumpButtonY)
            .putInt("jumpCooldownMs", config.jumpCooldownMs)
            .putInt("stepDurationMs", config.stepDurationMs)
            .putInt("scanIntervalMs", config.scanIntervalMs)
            .putFloat("minSafeRatioGuard", config.minSafeRatioGuard)
            .putBoolean("autoStopOnDanger", config.autoStopOnDanger)
            .putFloat("overlayOpacity", config.overlayOpacity)
            .putBoolean("showArGuide", config.showArGuide)
            .putBoolean("showControlTargets", config.showControlTargets)
            .putBoolean("autoJumpOnOverlayStart", config.autoJumpOnOverlayStart)
            .apply()
    }

    fun reset(): DetectionConfig {
        val default = DetectionConfig()
        prefs.edit().clear().apply()
        save(default)
        return default
    }
}
