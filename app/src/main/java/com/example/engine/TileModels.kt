package com.example.engine

/**
 * Klasifikasi ubin papan catur yang terdeteksi dari layar game.
 */
enum class TileType {
    SAFE_YELLOW,
    DANGER_RED,
    UNKNOWN
}

/**
 * Strategi pergerakan yang didukung untuk melewati papan catur merah-kuning.
 */
enum class NavigationMode(val label: String, val shortLabel: String, val description: String) {
    HYBRID_A_STAR(
        label = "A* Hibrida",
        shortLabel = "A*",
        description = "Memilih jalur teraman otomatis: melangkah diagonal kuning atau melompati 1 kotak merah."
    ),
    ZIG_ZAG_DIAGONAL(
        label = "Zig-Zag Diagonal",
        shortLabel = "Zig-Zag",
        description = "Menghindari kotak merah sepenuhnya dengan melangkah menyilang ke ubin kuning terdekat."
    ),
    JUMP_OVER_RED(
        label = "Lompat Lurus",
        shortLabel = "Lompat",
        description = "Melaju ke depan dan melompati kotak merah satu petak untuk mendarat di kuning."
    )
}

/**
 * Preset sudut kamera sesuai orientasi umum Roblox Obby.
 */
enum class CameraPreset(val label: String) {
    CLOSE_VIEW("Sudut Dekat"),
    HIGH_VIEW("Sudut Tinggi"),
    CUSTOM("Kustom")
}

/**
 * Aksi navigasi konkret yang diterjemahkan ke gestur joystick + tombol lompat.
 */
enum class MoveAction(
    val shortLabel: String,
    val arrowGlyph: String,
    val dx: Float,
    val dy: Float,
    val requiresJump: Boolean
) {
    HOLD_SAFE("Tahan", "•", 0f, 0f, false),
    STEP_FORWARD("Maju", "↑", 0f, -1f, false),
    STEP_DIAG_LEFT("Serong Kiri", "↖", -0.72f, -0.72f, false),
    STEP_DIAG_RIGHT("Serong Kanan", "↗", 0.72f, -0.72f, false),
    STEP_LEFT("Kiri", "←", -1f, 0f, false),
    STEP_RIGHT("Kanan", "→", 1f, 0f, false),
    JUMP_FORWARD("Lompat Maju", "⤊", 0f, -1f, true),
    JUMP_DIAG_LEFT("Lompat Kiri", "⇖", -0.68f, -0.80f, true),
    JUMP_DIAG_RIGHT("Lompat Kanan", "⇗", 0.68f, -0.80f, true),
    EMERGENCY_STOP("Berhenti!", "✕", 0f, 0f, false)
}

/**
 * Konfigurasi lengkap deteksi HSV, perspektif trapesium, target tombol, dan otomasi.
 * Semua koordinat menggunakan rasio ternormalisasi (0f..1f) agar independen dari resolusi.
 */
data class DetectionConfig(
    val preset: CameraPreset = CameraPreset.CLOSE_VIEW,
    val mode: NavigationMode = NavigationMode.HYBRID_A_STAR,

    // Grid sampling resolution
    val gridRows: Int = 6,
    val gridCols: Int = 7,

    // Perspective trapezoid ROI (normalized screen coordinates 0..1)
    val topY: Float = 0.08f,
    val bottomY: Float = 0.56f,
    val topLeftX: Float = 0.25f,
    val topRightX: Float = 0.68f,
    val bottomLeftX: Float = 0.08f,
    val bottomRightX: Float = 0.78f,

    // Player relative anchor column (0..1 within ROI width)
    val playerAnchorX: Float = 0.52f,

    // HSV thresholds for Safe Yellow tiles
    val yellowHueMin: Float = 36f,
    val yellowHueMax: Float = 72f,
    val yellowSatMin: Float = 0.34f,
    val yellowValMin: Float = 0.45f,

    // HSV thresholds for Danger Red tiles (wraps around 360/0)
    val redHueLowMax: Float = 22f,
    val redHueHighMin: Float = 335f,
    val redSatMin: Float = 0.46f,
    val redValMin: Float = 0.38f,

    // Safety ratio threshold: if red ratio in cell exceeds this, treat cell strictly as DANGER_RED
    val redDangerSensitivity: Float = 0.28f,

    // Control targets on screen (normalized 0..1, tuned for landscape Roblox mobile)
    val joystickCenterX: Float = 0.14f,
    val joystickCenterY: Float = 0.79f,
    val joystickRadiusNorm: Float = 0.075f,
    val jumpButtonX: Float = 0.895f,
    val jumpButtonY: Float = 0.845f,

    // Automation timing parameters
    val jumpCooldownMs: Int = 520,
    val stepDurationMs: Int = 260,
    val scanIntervalMs: Int = 140,
    val minSafeRatioGuard: Float = 0.15f,
    val autoStopOnDanger: Boolean = true,

    // Floating HUD appearance
    val overlayOpacity: Float = 0.88f,
    val showArGuide: Boolean = true,
    val showControlTargets: Boolean = true,
    val autoJumpOnOverlayStart: Boolean = false
) {
    companion object {
        fun forPreset(preset: CameraPreset, current: DetectionConfig = DetectionConfig()): DetectionConfig {
            return when (preset) {
                CameraPreset.CLOSE_VIEW -> current.copy(
                    preset = CameraPreset.CLOSE_VIEW,
                    gridRows = 6,
                    gridCols = 7,
                    topY = 0.08f,
                    bottomY = 0.56f,
                    topLeftX = 0.25f,
                    topRightX = 0.68f,
                    bottomLeftX = 0.08f,
                    bottomRightX = 0.78f,
                    playerAnchorX = 0.52f
                )
                CameraPreset.HIGH_VIEW -> current.copy(
                    preset = CameraPreset.HIGH_VIEW,
                    gridRows = 9,
                    gridCols = 7,
                    topY = 0.15f,
                    bottomY = 0.53f,
                    topLeftX = 0.41f,
                    topRightX = 0.59f,
                    bottomLeftX = 0.36f,
                    bottomRightX = 0.66f,
                    playerAnchorX = 0.50f
                )
                CameraPreset.CUSTOM -> current.copy(preset = CameraPreset.CUSTOM)
            }
        }
    }
}

data class NormalizedPoint(val x: Float, val y: Float)

data class TileCell(
    val row: Int,
    val col: Int,
    val type: TileType,
    val yellowRatio: Float,
    val redRatio: Float,
    val center: NormalizedPoint,
    val topLeft: NormalizedPoint,
    val topRight: NormalizedPoint,
    val bottomRight: NormalizedPoint,
    val bottomLeft: NormalizedPoint
)

data class PathStep(
    val row: Int,
    val col: Int,
    val center: NormalizedPoint,
    val actionFromPrev: MoveAction
)

data class DetectionResult(
    val grid: List<List<TileCell>>,
    val rows: Int,
    val cols: Int,
    val safePath: List<PathStep>,
    val nextAction: MoveAction,
    val startCell: Pair<Int, Int>,
    val safeRatio: Float,
    val redRatio: Float,
    val unknownRatio: Float,
    val processingTimeMs: Long,
    val statusMessage: String,
    val isHazardAlert: Boolean
)
