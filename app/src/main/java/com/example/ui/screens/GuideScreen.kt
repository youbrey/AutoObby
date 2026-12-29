package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CarbonBase
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HazardRed
import com.example.ui.theme.PathEmerald
import com.example.ui.theme.SafeYellow
import com.example.ui.theme.TelemetryCyan

@Composable
fun GuideScreen(
    onResetConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showResetDialog by remember { mutableStateOf(false) }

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
                        text = "PANDUAN & LEGENDA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SafeYellow
                    )
                    Text(
                        text = "Cara menyiapkan ObbyPilot agar stabil melewati papan catur merah-kuning.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Color legend card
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
                            Icon(Icons.Filled.Info, contentDescription = null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                            Text("Arti Warna Deteksi", style = MaterialTheme.typography.titleMedium)
                        }
                        LegendRow(
                            color = SafeYellow,
                            title = "Kotak Kuning (Aman)",
                            desc = "Lantai yang aman untuk diinjak. Mesin pencari jalur hanya memilih ubin kuning sebagai pijakan."
                        )
                        LegendRow(
                            color = HazardRed,
                            title = "Kotak Merah (Bahaya)",
                            desc = "Menyentuh kotak merah mengembalikan karakter ke base. Ditandai silang merah (✕) dan selalu dihindari."
                        )
                        LegendRow(
                            color = PathEmerald,
                            title = "Garis Hijau (Jalur A*)",
                            desc = "Urutan langkah teraman dari posisi karakter ke baris paling depan yang dapat dijangkau."
                        )
                        LegendRow(
                            color = TelemetryCyan,
                            title = "Lingkaran Biru (Joystick)",
                            desc = "Titik awal geseran thumbstick virtual yang dikirim layanan Aksesibilitas."
                        )
                    }
                }
            }

            // Step-by-step setup guide
            item {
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
                        Text("Langkah Pemakaian", style = MaterialTheme.typography.titleMedium)

                        StepItem(1, "Izinkan Jendela Mengambang", "Buka tab Dasbor lalu beri izin 'Tampil di atas aplikasi lain' agar bubble ObbyPilot muncul di atas Roblox.")
                        StepItem(2, "Aktifkan Layanan Aksesibilitas", "Nyalakan 'ObbyPilot Auto Lompat' pada Setelan Aksesibilitas agar aplikasi dapat menggerakkan joystick dan menekan lompat.")
                        StepItem(3, "Pilih Sudut Kamera di Kalibrasi", "Sesuaikan grid dengan sudut pandang Anda (Dekat atau Tinggi) dan periksa apakah kotak hijau/merah sudah tepat di atas papan catur.")
                        StepItem(4, "Posisikan Tombol Langsung di Game", "Saat Roblox terbuka, ketuk bubble mengambang → ATUR, lalu seret bulatan JOY dan LOMPAT tepat ke atas kontrol Roblox Anda, kemudian ketuk SIMPAN.")
                        StepItem(5, "Mulai Scan & Auto Lompat", "Ketuk SCAN JALUR untuk melihat panduan AR secara langsung. Jika jalur sudah akurat, aktifkan AUTO LOMPAT!")
                    }
                }
            }

            // Tips card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
                    border = BorderStroke(1.dp, SafeYellow.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.TipsAndUpdates, contentDescription = null, tint = SafeYellow, modifier = Modifier.size(18.dp))
                            Text("Tips Akurasi Maksimal", style = MaterialTheme.typography.titleMedium)
                        }
                        BulletTip("Gunakan sudut kamera agak menunduk dan lurus menghadap jalur agar kotak membentuk trapesium rapi.")
                        BulletTip("Aktifkan tombol Shift Lock di Roblox agar arah maju karakter selalu sejajar dengan kamera.")
                        BulletTip("Pada HP Xiaomi/OPPO/vivo, aktifkan opsi 'Tampilkan jendela pop-up saat di latar belakang' di info aplikasi.")
                        BulletTip("Jika jeda lompatan terlalu cepat untuk stage Medium, naikkan 'Jeda Antar Lompatan' ke 600–750 ms di tab Otomasi.")
                    }
                }
            }

            // Reset button
            item {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("reset_defaults_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HazardRed.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = HazardRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_reset_default),
                        style = MaterialTheme.typography.labelLarge,
                        color = HazardRed
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = CarbonSurface,
            title = { Text("Reset Semua Setelan?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Semua koordinat grid, ambang warna HSV, dan posisi tombol akan dikembalikan ke nilai bawaan.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetConfig()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HazardRed, contentColor = Color.White)
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun LegendRow(color: Color, title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonElevated)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(color)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = color)
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StepItem(number: Int, title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(SafeYellow),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = CarbonBase
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BulletTip(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(SafeYellow)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
