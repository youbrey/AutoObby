package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.DetectionConfig
import com.example.engine.NavigationMode
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HazardRed
import com.example.ui.theme.PathEmerald
import com.example.ui.theme.SafeYellow
import com.example.ui.theme.TelemetryCyan

@Composable
fun AutomationScreen(
    config: DetectionConfig,
    onUpdateConfig: ((DetectionConfig) -> DetectionConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "OTOMASI & KECEPATAN",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SafeYellow
                    )
                    Text(
                        text = "Atur ritme lompatan, strategi hindar kotak merah, dan tampilan HUD mengambang.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Text(
                    text = "Mode Pergerakan Papan Catur",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NavigationMode.entries.forEach { mode ->
                        ModeStrategyCard(
                            mode = mode,
                            selected = mode == config.mode,
                            onClick = { onUpdateConfig { it.copy(mode = mode) } }
                        )
                    }
                }
            }

            // Timing card
            item {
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
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = SafeYellow, modifier = Modifier.size(18.dp))
                            Text("Timing Gestur & Pemindaian", style = MaterialTheme.typography.titleMedium)
                        }

                        LabeledSlider(
                            label = "Jeda Antar Lompatan",
                            value = config.jumpCooldownMs.toFloat(),
                            valueText = "${config.jumpCooldownMs} ms",
                            range = 250f..1200f,
                            accent = SafeYellow,
                            onValueChange = { v -> onUpdateConfig { it.copy(jumpCooldownMs = v.toInt()) } }
                        )
                        LabeledSlider(
                            label = "Durasi Tahan Joystick",
                            value = config.stepDurationMs.toFloat(),
                            valueText = "${config.stepDurationMs} ms",
                            range = 120f..650f,
                            accent = TelemetryCyan,
                            onValueChange = { v -> onUpdateConfig { it.copy(stepDurationMs = v.toInt()) } }
                        )
                        LabeledSlider(
                            label = "Radius Geser Joystick",
                            value = config.joystickRadiusNorm,
                            valueText = "${(config.joystickRadiusNorm * 100).toInt()}%",
                            range = 0.04f..0.14f,
                            accent = PathEmerald,
                            onValueChange = { v -> onUpdateConfig { it.copy(joystickRadiusNorm = v) } }
                        )
                        LabeledSlider(
                            label = "Interval Pindai Layar",
                            value = config.scanIntervalMs.toFloat(),
                            valueText = "${config.scanIntervalMs} ms (~${(1000 / config.scanIntervalMs.coerceAtLeast(1))} FPS)",
                            range = 80f..350f,
                            accent = TelemetryCyan,
                            onValueChange = { v -> onUpdateConfig { it.copy(scanIntervalMs = v.toInt()) } }
                        )
                    }
                }
            }

            // Safety Guard Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
                    border = BorderStroke(1.dp, HazardRed.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = HazardRed, modifier = Modifier.size(18.dp))
                            Text("Proteksi Anti-Reset ke Base", style = MaterialTheme.typography.titleMedium)
                        }

                        SettingSwitchRow(
                            title = "Berhenti Otomatis saat Bahaya",
                            subtitle = "Hentikan lompatan bila lantai kuning menghilang atau rasio aman di bawah batas.",
                            checked = config.autoStopOnDanger,
                            onCheckedChange = { c -> onUpdateConfig { it.copy(autoStopOnDanger = c) } }
                        )

                        LabeledSlider(
                            label = "Batas Minimum Ubin Kuning",
                            value = config.minSafeRatioGuard,
                            valueText = "${(config.minSafeRatioGuard * 100).toInt()}%",
                            range = 0.05f..0.40f,
                            accent = HazardRed,
                            onValueChange = { v -> onUpdateConfig { it.copy(minSafeRatioGuard = v) } }
                        )
                    }
                }
            }

            // Overlay HUD Display card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
                    border = BorderStroke(1.dp, CarbonOutline.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                            Text("Tampilan Floating HUD", style = MaterialTheme.typography.titleMedium)
                        }

                        SettingSwitchRow(
                            title = "Tampilkan Panduan AR",
                            subtitle = "Gambar grid kuning/merah & jalur hijau langsung di atas layar game.",
                            checked = config.showArGuide,
                            onCheckedChange = { c -> onUpdateConfig { it.copy(showArGuide = c) } }
                        )

                        SettingSwitchRow(
                            title = "Tampilkan Reticle Tombol",
                            subtitle = "Perlihatkan lingkaran posisi Joystick & tombol Lompat.",
                            checked = config.showControlTargets,
                            onCheckedChange = { c -> onUpdateConfig { it.copy(showControlTargets = c) } }
                        )

                        LabeledSlider(
                            label = "Opasitas Panel Mengambang",
                            value = config.overlayOpacity,
                            valueText = "${(config.overlayOpacity * 100).toInt()}%",
                            range = 0.50f..1.0f,
                            accent = TelemetryCyan,
                            onValueChange = { v -> onUpdateConfig { it.copy(overlayOpacity = v) } }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ModeStrategyCard(
    mode: NavigationMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("strategy_card_${mode.name.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) SafeYellow.copy(alpha = 0.1f) else CarbonSurface
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SafeYellow else CarbonOutline.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mini vector checkerboard trajectory diagram
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CarbonBase),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val cellW = size.width / 3f
                    val cellH = size.height / 3f
                    for (r in 0..2) {
                        for (c in 0..2) {
                            val isYellow = (r + c) % 2 == 0
                            drawRect(
                                color = if (isYellow) SafeYellow.copy(alpha = 0.85f) else HazardRed.copy(alpha = 0.85f),
                                topLeft = Offset(c * cellW + 1f, r * cellH + 1f),
                                size = Size(cellW - 2f, cellH - 2f)
                            )
                        }
                    }
                    val p = Path().apply {
                        when (mode) {
                            NavigationMode.HYBRID_A_STAR -> {
                                moveTo(cellW * 1.5f, cellH * 2.5f)
                                lineTo(cellW * 2.5f, cellH * 1.5f)
                                lineTo(cellW * 1.5f, cellH * 0.5f)
                            }
                            NavigationMode.ZIG_ZAG_DIAGONAL -> {
                                moveTo(cellW * 0.5f, cellH * 2.5f)
                                lineTo(cellW * 1.5f, cellH * 1.5f)
                                lineTo(cellW * 0.5f, cellH * 0.5f)
                            }
                            NavigationMode.JUMP_OVER_RED -> {
                                moveTo(cellW * 1.5f, cellH * 2.6f)
                                quadraticTo(cellW * 2.3f, cellH * 1.5f, cellW * 1.5f, cellH * 0.4f)
                            }
                        }
                    }
                    drawPath(
                        path = p,
                        color = PathEmerald,
                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) SafeYellow else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonElevated)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CarbonBase,
                checkedTrackColor = PathEmerald,
                uncheckedTrackColor = CarbonSurface,
                uncheckedBorderColor = CarbonOutline
            )
        )
    }
}
