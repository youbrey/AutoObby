package com.example.service

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Activity transparan untuk meminta izin MediaProjection (tangkapan layar)
 * dengan aman baik dari Dashboard maupun langsung dari Floating Overlay.
 */
class ScreenCapturePermissionActivity : ComponentActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val serviceIntent = Intent(this, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_START_PROJECTION
                putExtra(FloatingOverlayService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(FloatingOverlayService.EXTRA_RESULT_DATA, data)
                putExtra(
                    FloatingOverlayService.EXTRA_ENABLE_AUTO_JUMP,
                    intent.getBooleanExtra(EXTRA_ENABLE_AUTO_JUMP, false)
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(MediaProjectionManager::class.java)
        if (manager != null) {
            captureLauncher.launch(manager.createScreenCaptureIntent())
        } else {
            finish()
        }
    }

    companion object {
        const val EXTRA_ENABLE_AUTO_JUMP = "extra_enable_auto_jump"

        fun createIntent(context: Context, enableAutoJump: Boolean = false): Intent =
            Intent(context, ScreenCapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_ENABLE_AUTO_JUMP, enableAutoJump)
            }
    }
}
