package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.DetectionConfig
import com.example.engine.TileType
import com.example.ui.CalibrationUiState
import com.example.ui.SampleSource
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HazardRed
import com.example.ui.theme.PathEmerald
import com.example.ui.theme.SafeYellow
import com.example.ui.theme.TelemetryCyan
import kotlin.math.min

@Composable
fun CalibrationScreen(
    config: DetectionConfig,
    calibration: CalibrationUiState,
    onSelectSample: (SampleSource) -> Unit,
    onCustomPhotoSelected: (Uri) -> Unit,
    onToggleOverlay: (grid: Boolean?, path: Boolean?, targets: Boolean?) -> Unit,
    onUpdateConfig: ((DetectionConfig) -> DetectionConfig) -> Unit,
    onSaveConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onCustomPhotoSelected(uri) }
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "LAB KALIBRASI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SafeYellow
                    )
                    Text(
                        text = "Uji deteksi papan catur merah-kuning secara langsung pada screenshot game.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Sample selector row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SampleChip(
                        label = SampleSource.CLOSE_OBBY.label,
                        selected = calibration.sampleSource == SampleSource.CLOSE_OBBY,
                        onClick = { onSelectSample(SampleSource.CLOSE_OBBY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sample_close_chip")
                    )
                    SampleChip(
                        label = SampleSource.HIGH_OBBY.label,
                        selected = calibration.sampleSource == SampleSource.HIGH_OBBY,
                        onClick = { onSelectSample(SampleSource.HIGH_OBBY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sample_high_chip")
                    )
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("pick_screenshot_button"),
                        color = if (calibration.sampleSource == SampleSource.CUSTOM_PHOTO) {
                            TelemetryCyan.copy(alpha = 0.2f)
                        } else CarbonElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (calibration.sampleSource == SampleSource.CUSTOM_PHOTO) TelemetryCyan else CarbonOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.action_pick_screenshot),
                                tint = TelemetryCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Foto",
                                style = MaterialTheme.typography.labelLarge,
                                color = TelemetryCyan
                            )
                        }
                    }
                }
            }

            // Live Detection Canvas Viewer
            item {
                LiveDetectionCanvasCard(
                    config = config,
                    calibration = calibration,
                    onToggleOverlay = onToggleOverlay
                )
            }

            // Result summary readout strip
            item {
                val res = calibration.previewResult
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
                    border = BorderStroke(
                        1.dp,
                        if (res?.isHazardAlert == true) HazardRed.copy(alpha = 0.6f)
                        else PathEmerald.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res?.nextAction?.let { "${it.arrowGlyph}  ${it.shortLabel.uppercase()}" }
                                    ?: "MENGANALISIS…",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (res?.isHazardAlert == true) HazardRed else PathEmerald
                            )
                            Text(
                                text = res?.statusMessage ?: "Memproses piksel HSV & A*…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (res != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Aman ${(res.safeRatio * 100).toInt()}% • Merah ${(res.redRatio * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SafeYellow
                                )
                                Text(
                                    text = "${res.processingTimeMs} ms • ${res.safePath.size - 1} langkah",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TelemetryCyan
                                )
                            }
                        }
                    }
                }
            }

            // Perspective ROI sliders
            item {
                CalibrationSectionCard(
                    title = "Area Perspektif Grid (ROI)",
                    icon = Icons.Filled.GridOn
                ) {
                    LabeledSlider(
                        label = "Baris Grid",
                        value = config.gridRows.toFloat(),
                        valueText = "${config.gridRows}",
                        range = 4f..12f,
                        onValueChange = { v -> onUpdateConfig { it.copy(gridRows = v.toInt()) } }
                    )
                    LabeledSlider(
                        label = "Kolom Grid",
                        value = config.gridCols.toFloat(),
                        valueText = "${config.gridCols}",
                        range = 4f..10f,
                        onValueChange = { v -> onUpdateConfig { it.copy(gridCols = v.toInt()) } }
                    )
                    LabeledSlider(
                        label = "Batas Atas (Y)",
                        value = config.topY,
                        valueText = "${(config.topY * 100).toInt()}%",
                        range = 0.02f..0.42f,
                        onValueChange = { v -> onUpdateConfig { it.copy(topY = v, preset = com.example.engine.CameraPreset.CUSTOM) } }
                    )
                    LabeledSlider(
                        label = "Batas Bawah (Y)",
                        value = config.bottomY,
                        valueText = "${(config.bottomY * 100).toInt()}%",
                        range = 0.40f..0.85f,
                        onValueChange = { v -> onUpdateConfig { it.copy(bottomY = v, preset = com.example.engine.CameraPreset.CUSTOM) } }
                    )
                    LabeledSlider(
                        label = "Lebar Ujung Atas",
                        value = config.topRightX - config.topLeftX,
                        valueText = "${((config.topRightX - config.topLeftX) * 100).toInt()}%",
                        range = 0.10f..0.75f,
                        onValueChange = { w ->
                            onUpdateConfig {
                                val mid = (it.topLeftX + it.topRightX) * 0.5f
                                it.copy(
                                    topLeftX = (mid - w / 2f).coerceIn(0.02f, 0.85f),
                                    topRightX = (mid + w / 2f).coerceIn(0.15f, 0.98f),
                                    preset = com.example.engine.CameraPreset.CUSTOM
                                )
                            }
                        }
                    )
                    LabeledSlider(
                        label = "Lebar Bawah",
                        value = config.bottomRightX - config.bottomLeftX,
                        valueText = "${((config.bottomRightX - config.bottomLeftX) * 100).toInt()}%",
                        range = 0.18f..0.96f,
                        onValueChange = { w ->
                            onUpdateConfig {
                                val mid = (it.bottomLeftX + it.bottomRightX) * 0.5f
                                it.copy(
                                    bottomLeftX = (mid - w / 2f).coerceIn(0.0f, 0.8f),
                                    bottomRightX = (mid + w / 2f).coerceIn(0.2f, 1.0f),
                                    preset = com.example.engine.CameraPreset.CUSTOM
                                )
                            }
                        }
                    )
                }
            }

            // HSV Color threshold tuning
            item {
                CalibrationSectionCard(
                    title = "Sensitivitas Warna HSV",
                    icon = Icons.Filled.Tune
                ) {
                    LabeledSlider(
                        label = "Sensitivitas Bahaya Merah",
                        value = config.redDangerSensitivity,
                        valueText = "${(config.redDangerSensitivity * 100).toInt()}%",
                        range = 0.12f..0.55f,
                        accent = HazardRed,
                        onValueChange = { v -> onUpdateConfig { it.copy(redDangerSensitivity = v) } }
                    )
                    LabeledSlider(
                        label = "Saturasi Minimum Kuning",
                        value = config.yellowSatMin,
                        valueText = "${(config.yellowSatMin * 100).toInt()}%",
                        range = 0.15f..0.75f,
                        accent = SafeYellow,
                        onValueChange = { v -> onUpdateConfig { it.copy(yellowSatMin = v) } }
                    )
                    LabeledSlider(
                        label = "Saturasi Minimum Merah",
                        value = config.redSatMin,
                        valueText = "${(config.redSatMin * 100).toInt()}%",
                        range = 0.25f..0.85f,
                        accent = HazardRed,
                        onValueChange = { v -> onUpdateConfig { it.copy(redSatMin = v) } }
                    )
                    LabeledSlider(
                        label = "Posisi Pemain (Kolom)",
                        value = config.playerAnchorX,
                        valueText = "${(config.playerAnchorX * 100).toInt()}%",
                        range = 0.1f..0.9f,
                        accent = PathEmerald,
                        onValueChange = { v -> onUpdateConfig { it.copy(playerAnchorX = v) } }
                    )
                }
            }

            // Touch target placement
            item {
                CalibrationSectionCard(
                    title = "Target Tombol Kontrol Roblox",
                    icon = Icons.Filled.MyLocation
                ) {
                    LabeledSlider(
                        label = "Joystick X",
                        value = config.joystickCenterX,
                        valueText = "${(config.joystickCenterX * 100).toInt()}%",
                        range = 0.04f..0.38f,
                        accent = TelemetryCyan,
                        onValueChange = { v -> onUpdateConfig { it.copy(joystickCenterX = v) } }
                    )
                    LabeledSlider(
                        label = "Joystick Y",
                        value = config.joystickCenterY,
                        valueText = "${(config.joystickCenterY * 100).toInt()}%",
                        range = 0.55f..0.94f,
                        accent = TelemetryCyan,
                        onValueChange = { v -> onUpdateConfig { it.copy(joystickCenterY = v) } }
                    )
                    LabeledSlider(
                        label = "Tombol Lompat X",
                        value = config.jumpButtonX,
                        valueText = "${(config.jumpButtonX * 100).toInt()}%",
                        range = 0.68f..0.96f,
                        accent = SafeYellow,
                        onValueChange = { v -> onUpdateConfig { it.copy(jumpButtonX = v) } }
                    )
                    LabeledSlider(
                        label = "Tombol Lompat Y",
                        value = config.jumpButtonY,
                        valueText = "${(config.jumpButtonY * 100).toInt()}%",
                        range = 0.55f..0.95f,
                        accent = SafeYellow,
                        onValueChange = { v -> onUpdateConfig { it.copy(jumpButtonY = v) } }
                    )
                }
            }

            item {
                Button(
                    onClick = onSaveConfig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_calibration_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SafeYellow,
                        contentColor = CarbonBase
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_save_calibration),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LiveDetectionCanvasCard(
    config: DetectionConfig,
    calibration: CalibrationUiState,
    onToggleOverlay: (grid: Boolean?, path: Boolean?, targets: Boolean?) -> Unit
) {
    val bmp = calibration.previewBitmap
    val imageBitmap = remember(bmp) { bmp?.asImageBitmap() }
    val aspect = remember(bmp) {
        if (bmp != null && bmp.height > 0) (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(1.2f, 2.3f)
        else 2.1f
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, CarbonOutline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .background(CarbonBase),
                contentAlignment = Alignment.Center
            ) {
                if (imageBitmap != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        drawImage(
                            image = imageBitmap,
                            dstSize = IntSize(w.toInt(), h.toInt())
                        )

                        val res = calibration.previewResult
                        if (calibration.showGrid) {
                            val roiPath = Path().apply {
                                moveTo(config.topLeftX * w, config.topY * h)
                                lineTo(config.topRightX * w, config.topY * h)
                                lineTo(config.bottomRightX * w, config.bottomY * h)
                                lineTo(config.bottomLeftX * w, config.bottomY * h)
                                close()
                            }
                            drawPath(
                                path = roiPath,
                                color = TelemetryCyan,
                                style = Stroke(
                                    width = 3f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                )
                            )

                            res?.grid?.forEach { row ->
                                row.forEach { cell ->
                                    val cellPath = Path().apply {
                                        moveTo(cell.topLeft.x * w, cell.topLeft.y * h)
                                        lineTo(cell.topRight.x * w, cell.topRight.y * h)
                                        lineTo(cell.bottomRight.x * w, cell.bottomRight.y * h)
                                        lineTo(cell.bottomLeft.x * w, cell.bottomLeft.y * h)
                                        close()
                                    }
                                    when (cell.type) {
                                        TileType.SAFE_YELLOW -> {
                                            drawPath(cellPath, PathEmerald.copy(alpha = 0.22f))
                                            drawPath(cellPath, PathEmerald.copy(alpha = 0.85f), style = Stroke(1.8f))
                                        }
                                        TileType.DANGER_RED -> {
                                            drawPath(cellPath, HazardRed.copy(alpha = 0.30f))
                                            val cx = cell.center.x * w
                                            val cy = cell.center.y * h
                                            val r = 6.dp.toPx().coerceAtMost(min(w, h) * 0.025f)
                                            drawLine(HazardRed, Offset(cx - r, cy - r), Offset(cx + r, cy + r), strokeWidth = 2.6f)
                                            drawLine(HazardRed, Offset(cx + r, cy - r), Offset(cx - r, cy + r), strokeWidth = 2.6f)
                                        }
                                        TileType.UNKNOWN -> {
                                            drawPath(cellPath, Color.White.copy(alpha = 0.22f), style = Stroke(1f))
                                        }
                                    }
                                }
                            }
                        }

                        if (calibration.showPath && res != null && res.safePath.size >= 2) {
                            val pathLine = Path().apply {
                                val first = res.safePath.first().center
                                moveTo(first.x * w, first.y * h)
                                for (i in 1 until res.safePath.size) {
                                    val p = res.safePath[i].center
                                    lineTo(p.x * w, p.y * h)
                                }
                            }
                            drawPath(
                                path = pathLine,
                                color = PathEmerald.copy(alpha = 0.4f),
                                style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = pathLine,
                                color = PathEmerald,
                                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            res.safePath.forEachIndexed { idx, step ->
                                drawCircle(
                                    color = if (idx == 0) TelemetryCyan else SafeYellow,
                                    radius = if (idx == 0) 7f else 5f,
                                    center = Offset(step.center.x * w, step.center.y * h)
                                )
                            }
                        }

                        if (calibration.showTargets) {
                            val minDim = min(w, h)
                            val joyCenter = Offset(config.joystickCenterX * w, config.joystickCenterY * h)
                            val joyR = (config.joystickRadiusNorm * minDim * 0.9f).coerceAtLeast(18f)
                            drawCircle(TelemetryCyan.copy(alpha = 0.18f), radius = joyR, center = joyCenter)
                            drawCircle(TelemetryCyan, radius = joyR, center = joyCenter, style = Stroke(width = 3f))
                            drawCircle(TelemetryCyan, radius = 4f, center = joyCenter)

                            val jumpCenter = Offset(config.jumpButtonX * w, config.jumpButtonY * h)
                            val jumpR = (minDim * 0.075f).coerceAtLeast(16f)
                            drawCircle(SafeYellow.copy(alpha = 0.18f), radius = jumpR, center = jumpCenter)
                            drawCircle(SafeYellow, radius = jumpR, center = jumpCenter, style = Stroke(width = 3f))
                            drawCircle(SafeYellow, radius = 4f, center = jumpCenter)
                        }
                    }
                } else {
                    CircularProgressIndicator(color = SafeYellow)
                }
            }

            // Layer toggle toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarbonElevated)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToggleLayerChip(
                    label = "Grid",
                    active = calibration.showGrid,
                    icon = Icons.Filled.GridOn,
                    activeColor = TelemetryCyan,
                    onClick = { onToggleOverlay(!calibration.showGrid, null, null) },
                    modifier = Modifier.weight(1f)
                )
                ToggleLayerChip(
                    label = "Jalur A*",
                    active = calibration.showPath,
                    icon = Icons.Filled.Route,
                    activeColor = PathEmerald,
                    onClick = { onToggleOverlay(null, !calibration.showPath, null) },
                    modifier = Modifier.weight(1f)
                )
                ToggleLayerChip(
                    label = "Tombol",
                    active = calibration.showTargets,
                    icon = Icons.Filled.MyLocation,
                    activeColor = SafeYellow,
                    onClick = { onToggleOverlay(null, null, !calibration.showTargets) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SampleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) SafeYellow.copy(alpha = 0.18f) else CarbonElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) SafeYellow else CarbonOutline)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) SafeYellow else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ToggleLayerChip(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (active) activeColor.copy(alpha = 0.16f) else CarbonSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) activeColor else CarbonOutline)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CalibrationSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, CarbonOutline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = SafeYellow, modifier = Modifier.size(18.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accent: Color = SafeYellow
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = CarbonElevated
            )
        )
    }
}
