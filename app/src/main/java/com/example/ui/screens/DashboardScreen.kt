package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.DetectionConfig
import com.example.engine.NavigationMode
import com.example.engine.RuntimeStatus
import com.example.ui.PermissionSnapshot
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HazardRed
import com.example.ui.theme.PathEmerald
import com.example.ui.theme.SafeYellow
import com.example.ui.theme.TelemetryCyan

@Composable
fun DashboardScreen(
    config: DetectionConfig,
    status: RuntimeStatus,
    permissions: PermissionSnapshot,
    onToggleOverlay: () -> Unit,
    onRequestCapture: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestNotification: () -> Unit,
    onLaunchRoblox: () -> Unit,
    onTestJump: () -> Unit,
    onSelectMode: (NavigationMode) -> Unit,
    onGoToCalibration: () -> Unit,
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DashboardHeader(status = status)
            }

            item {
                HeroControlCard(
                    status = status,
                    config = config,
                    onToggleOverlay = onToggleOverlay,
                    onLaunchRoblox = onLaunchRoblox,
                    onTestJump = onTestJump
                )
            }

            item {
                TelemetryRow(status = status)
            }

            item {
                QuickModeCard(
                    selectedMode = config.mode,
                    onSelectMode = onSelectMode,
                    onGoToCalibration = onGoToCalibration
                )
            }

            item {
                PermissionsChecklistCard(
                    permissions = permissions,
                    status = status,
                    onOverlayClick = onRequestOverlayPermission,
                    onAccessibilityClick = onRequestAccessibility,
                    onCaptureClick = onRequestCapture,
                    onNotificationClick = onRequestNotification
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DashboardHeader(status: RuntimeStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "OBBYPILOT",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Asisten Jalur Papan Catur Kuning-Merah",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val badgeColor = when {
            status.isAutoJumpActive -> PathEmerald
            status.isScanningActive -> SafeYellow
            status.isOverlayRunning -> TelemetryCyan
            else -> CarbonOutline
        }
        val badgeText = when {
            status.isAutoJumpActive -> "AUTO AKTIF"
            status.isScanningActive -> "MEMINDAI"
            status.isOverlayRunning -> "HUD AKTIF"
            else -> "SIAGA"
        }

        Surface(
            color = badgeColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (badgeColor == CarbonOutline) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else badgeColor
                )
            }
        }
    }
}

@Composable
private fun HeroControlCard(
    status: RuntimeStatus,
    config: DetectionConfig,
    onToggleOverlay: () -> Unit,
    onLaunchRoblox: () -> Unit,
    onTestJump: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val accent = when {
        status.isAutoJumpActive -> PathEmerald
        status.isOverlayRunning -> SafeYellow
        else -> TelemetryCyan
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.12f),
                            CarbonSurface,
                            HazardRed.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Tactical Checkerboard + animated radar emblem
                    Box(
                        modifier = Modifier.size(68.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxR = size.minDimension / 2f
                            drawCircle(
                                color = accent.copy(alpha = (1f - pulse) * 0.45f),
                                radius = maxR * (0.5f + 0.5f * pulse),
                                center = center,
                                style = Stroke(width = 3f)
                            )
                            drawCircle(
                                color = CarbonBase,
                                radius = maxR * 0.68f,
                                center = center
                            )
                            // Mini 2x2 red-yellow checkerboard core
                            val sq = maxR * 0.32f
                            val left = center.x - sq
                            val top = center.y - sq
                            drawRect(SafeYellow, topLeft = Offset(left, top), size = androidx.compose.ui.geometry.Size(sq, sq))
                            drawRect(HazardRed, topLeft = Offset(center.x, top), size = androidx.compose.ui.geometry.Size(sq, sq))
                            drawRect(HazardRed, topLeft = Offset(left, center.y), size = androidx.compose.ui.geometry.Size(sq, sq))
                            drawRect(SafeYellow, topLeft = Offset(center.x, center.y), size = androidx.compose.ui.geometry.Size(sq, sq))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (status.isOverlayRunning) {
                                "Jendela Mengambang Aktif"
                            } else {
                                "Siap Melintasi Obby"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = status.statusBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Mode: ${config.mode.label} • Grid ${config.gridRows}×${config.gridCols}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SafeYellow
                        )
                    }
                }

                Button(
                    onClick = onToggleOverlay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("toggle_overlay_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (status.isOverlayRunning) HazardRed else SafeYellow,
                        contentColor = if (status.isOverlayRunning) Color.White else CarbonBase
                    )
                ) {
                    Icon(
                        imageVector = if (status.isOverlayRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (status.isOverlayRunning) R.string.action_stop_overlay else R.string.action_start_overlay
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLaunchRoblox,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("launch_roblox_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarbonOutline)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Launch,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = TelemetryCyan
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_launch_roblox),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedButton(
                        onClick = onTestJump,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_jump_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarbonOutline)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = PathEmerald
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_test_jump),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryRow(status: RuntimeStatus) {
    val safePct = status.latestDetection?.let { "${(it.safeRatio * 100).toInt()}%" } ?: "--%"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatTile(
            label = "LOMPATAN",
            value = status.totalJumpsExecuted.toString(),
            accent = SafeYellow,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = "LANGKAH",
            value = status.totalSafeSteps.toString(),
            accent = PathEmerald,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = "AMAN %",
            value = safePct,
            accent = TelemetryCyan,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = "FPS",
            value = String.format("%.1f", status.currentFps),
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, CarbonOutline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickModeCard(
    selectedMode: NavigationMode,
    onSelectMode: (NavigationMode) -> Unit,
    onGoToCalibration: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, CarbonOutline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = SafeYellow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Strategi Navigasi",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "Lab Kalibrasi →",
                    style = MaterialTheme.typography.labelMedium,
                    color = TelemetryCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onGoToCalibration)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("goto_calibration_link")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NavigationMode.entries.forEach { mode ->
                    val selected = mode == selectedMode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectMode(mode) }
                            .testTag("mode_chip_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SafeYellow.copy(alpha = 0.18f) else CarbonElevated,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) SafeYellow else CarbonOutline
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SafeYellow else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = selectedMode.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionsChecklistCard(
    permissions: PermissionSnapshot,
    status: RuntimeStatus,
    onOverlayClick: () -> Unit,
    onAccessibilityClick: () -> Unit,
    onCaptureClick: () -> Unit,
    onNotificationClick: () -> Unit
) {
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
                Icon(
                    imageVector = Icons.Filled.Layers,
                    contentDescription = null,
                    tint = TelemetryCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Izin & Kesiapan Sistem",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            PermissionItemRow(
                icon = Icons.Filled.PictureInPictureAlt,
                title = "Jendela Mengambang",
                subtitle = "Tampil interaktif di atas game",
                granted = permissions.overlayGranted,
                onAction = onOverlayClick,
                tag = "perm_overlay_row"
            )
            PermissionItemRow(
                icon = Icons.Filled.AccessibilityNew,
                title = "Aksesibilitas Auto-Lompat",
                subtitle = "Kirim geseran joystick & lompat",
                granted = permissions.accessibilityGranted,
                onAction = onAccessibilityClick,
                tag = "perm_accessibility_row"
            )
            PermissionItemRow(
                icon = Icons.Filled.ScreenShare,
                title = "Tangkapan Layar (Scan)",
                subtitle = "Deteksi papan catur secara langsung",
                granted = status.isProjectionActive,
                onAction = onCaptureClick,
                tag = "perm_projection_row"
            )
            PermissionItemRow(
                icon = Icons.Filled.NotificationsActive,
                title = "Notifikasi Layanan",
                subtitle = "Kontrol cepat dari panel notifikasi",
                granted = permissions.notificationGranted,
                onAction = onNotificationClick,
                tag = "perm_notif_row"
            )
        }
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit,
    tag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onAction)
            .testTag(tag),
        color = CarbonElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (granted) PathEmerald.copy(alpha = 0.4f) else HazardRed.copy(alpha = 0.25f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (granted) PathEmerald.copy(alpha = 0.14f) else SafeYellow.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) PathEmerald else SafeYellow,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = if (granted) "Aktif" else "Perlu izin",
                tint = if (granted) PathEmerald else SafeYellow,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
