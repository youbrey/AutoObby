package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ConfigRepository
import com.example.engine.CameraPreset
import com.example.engine.DetectionConfig
import com.example.engine.DetectionResult
import com.example.engine.OverlayControllerState
import com.example.engine.RuntimeStatus
import com.example.engine.TilePathDetector
import com.example.service.AutoJumpAccessibilityService
import com.example.service.FloatingOverlayService
import com.example.service.ScreenCapturePermissionActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SampleSource(val label: String) {
    CLOSE_OBBY("Dekat (Fl 152)"),
    HIGH_OBBY("Tinggi (Fl 232)"),
    CUSTOM_PHOTO("Foto Kustom")
}

data class PermissionSnapshot(
    val overlayGranted: Boolean = false,
    val accessibilityGranted: Boolean = false,
    val notificationGranted: Boolean = true,
    val robloxInstalled: Boolean = false
)

data class CalibrationUiState(
    val sampleSource: SampleSource = SampleSource.CLOSE_OBBY,
    val previewBitmap: Bitmap? = null,
    val previewResult: DetectionResult? = null,
    val isAnalyzing: Boolean = false,
    val showGrid: Boolean = true,
    val showPath: Boolean = true,
    val showTargets: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ConfigRepository(application)
    private val detector = TilePathDetector()

    val config: StateFlow<DetectionConfig> = OverlayControllerState.config
    val status: StateFlow<RuntimeStatus> = OverlayControllerState.status

    private val _permissions = MutableStateFlow(PermissionSnapshot())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _calibration = MutableStateFlow(CalibrationUiState())
    val calibration: StateFlow<CalibrationUiState> = _calibration.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    init {
        val loaded = repo.load()
        OverlayControllerState.setConfig(loaded)
        refreshPermissions()
        loadSample(SampleSource.CLOSE_OBBY, applyPreset = false)
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        val overlayOk = Settings.canDrawOverlays(ctx)
        val accOk = AutoJumpAccessibilityService.instance != null || isAccessibilityEnabledInSettings()
        val notifOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                ctx,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val robloxOk = runCatching {
            ctx.packageManager.getLaunchIntentForPackage("com.roblox.client") != null
        }.getOrDefault(false)

        _permissions.value = PermissionSnapshot(
            overlayGranted = overlayOk,
            accessibilityGranted = accOk,
            notificationGranted = notifOk,
            robloxInstalled = robloxOk
        )
    }

    private fun isAccessibilityEnabledInSettings(): Boolean {
        val ctx = getApplication<Application>()
        val expected = "${ctx.packageName}/${AutoJumpAccessibilityService::class.java.name}"
        val enabledServices = Settings.Secure.getString(
            ctx.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(expected, ignoreCase = true)
    }

    fun toggleFloatingOverlay() {
        val ctx = getApplication<Application>()
        refreshPermissions()
        if (!_permissions.value.overlayGranted) {
            _snackbar.tryEmit("Berikan izin Tampilkan di Atas Aplikasi lain terlebih dahulu.")
            openOverlayPermissionSettings()
            return
        }
        if (status.value.isOverlayRunning) {
            FloatingOverlayService.stop(ctx)
            _snackbar.tryEmit("Floating Window dimatikan.")
        } else {
            FloatingOverlayService.start(ctx)
            _snackbar.tryEmit("Floating Window aktif di layar.")
        }
    }

    fun startScreenCapture(enableAutoJump: Boolean = false) {
        val ctx = getApplication<Application>()
        if (!Settings.canDrawOverlays(ctx)) {
            _snackbar.tryEmit("Izinkan Floating Window terlebih dahulu.")
            return
        }
        if (!status.value.isOverlayRunning) {
            FloatingOverlayService.start(ctx)
        }
        ctx.startActivity(ScreenCapturePermissionActivity.createIntent(ctx, enableAutoJump))
    }

    fun openOverlayPermissionSettings() {
        val ctx = getApplication<Application>()
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${ctx.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    fun openAccessibilitySettings() {
        val ctx = getApplication<Application>()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }

    fun launchRoblox() {
        val ctx = getApplication<Application>()
        val launchIntent = ctx.packageManager.getLaunchIntentForPackage("com.roblox.client")
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(launchIntent)
        } else {
            _snackbar.tryEmit("Aplikasi Roblox tidak terdeteksi di perangkat ini.")
        }
    }

    fun performTestJump() {
        val acc = AutoJumpAccessibilityService.instance
        if (acc == null) {
            _snackbar.tryEmit("Aktifkan Layanan Aksesibilitas untuk menguji ketukan.")
            return
        }
        val dm = getApplication<Application>().resources.displayMetrics
        val ok = acc.performTestJump(config.value, dm.widthPixels, dm.heightPixels)
        _snackbar.tryEmit(if (ok) "Uji ketukan tombol lompat dikirim!" else "Gagal mengirim gestur.")
    }

    fun updateConfig(persist: Boolean = false, transform: (DetectionConfig) -> DetectionConfig) {
        OverlayControllerState.updateConfig(transform)
        val latest = config.value
        if (persist) {
            repo.save(latest)
        }
        runPreviewDetection()
    }

    fun saveConfig() {
        repo.save(config.value)
        _snackbar.tryEmit("Kalibrasi berhasil disimpan!")
    }

    fun resetConfig() {
        val def = repo.reset()
        OverlayControllerState.setConfig(def)
        OverlayControllerState.resetCounters()
        runPreviewDetection()
        _snackbar.tryEmit("Semua setelan dikembalikan ke default.")
    }

    fun applyPreset(preset: CameraPreset) {
        val updated = DetectionConfig.forPreset(preset, config.value)
        OverlayControllerState.setConfig(updated)
        repo.save(updated)
        runPreviewDetection()
    }

    fun togglePreviewOverlay(grid: Boolean? = null, path: Boolean? = null, targets: Boolean? = null) {
        _calibration.update {
            it.copy(
                showGrid = grid ?: it.showGrid,
                showPath = path ?: it.showPath,
                showTargets = targets ?: it.showTargets
            )
        }
    }

    fun loadSample(source: SampleSource, applyPreset: Boolean = true) {
        viewModelScope.launch {
            _calibration.update { it.copy(sampleSource = source, isAnalyzing = true) }
            val resId = when (source) {
                SampleSource.CLOSE_OBBY -> R.drawable.sample_roblox_close
                SampleSource.HIGH_OBBY -> R.drawable.sample_roblox_high
                SampleSource.CUSTOM_PHOTO -> return@launch
            }
            val bitmap = withContext(Dispatchers.IO) {
                decodeSampledResource(resId, maxWidth = 960)
            }
            if (applyPreset) {
                val targetPreset = if (source == SampleSource.HIGH_OBBY) {
                    CameraPreset.HIGH_VIEW
                } else {
                    CameraPreset.CLOSE_VIEW
                }
                val newCfg = DetectionConfig.forPreset(targetPreset, config.value)
                OverlayControllerState.setConfig(newCfg)
            }
            _calibration.update { it.copy(previewBitmap = bitmap, isAnalyzing = false) }
            runPreviewDetection()
        }
    }

    fun loadCustomImageUri(uri: Uri) {
        viewModelScope.launch {
            _calibration.update { it.copy(sampleSource = SampleSource.CUSTOM_PHOTO, isAnalyzing = true) }
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeStream(stream, null, options)
                    }
                }.getOrNull()
            }
            if (bitmap != null) {
                _calibration.update { it.copy(previewBitmap = bitmap, isAnalyzing = false) }
                runPreviewDetection()
                _snackbar.tryEmit("Screenshot berhasil dimuat ke lab kalibrasi.")
            } else {
                _calibration.update { it.copy(isAnalyzing = false) }
                _snackbar.tryEmit("Gagal membaca gambar terpilih.")
            }
        }
    }

    fun runPreviewDetection() {
        val bmp = _calibration.value.previewBitmap ?: return
        val cfg = config.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                detector.analyzeBitmap(bmp, cfg)
            }
            _calibration.update { it.copy(previewResult = result) }
        }
    }

    private fun decodeSampledResource(resId: Int, maxWidth: Int): Bitmap? {
        val res = getApplication<Application>().resources
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(res, resId, boundsOpts)
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxWidth) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeResource(res, resId, decodeOpts)
    }
}
