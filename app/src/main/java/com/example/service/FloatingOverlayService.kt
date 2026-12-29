package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.R
import com.example.data.ConfigRepository
import com.example.engine.DetectionConfig
import com.example.engine.MoveAction
import com.example.engine.NavigationMode
import com.example.engine.OverlayControllerState
import com.example.engine.RuntimeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Foreground service utama yang menampilkan floating window interaktif di atas Roblox:
 * 1. Bubble status mengambang yang bisa digeser (collapsed).
 * 2. Panel kontrol mini lengkap (expanded) untuk Scan, Auto Lompat, Ganti Mode, & Kalibrasi.
 * 3. Layer AR panduan jalur aman kuning-merah transparan.
 * 4. Marker reticle interaktif yang bisa digeser langsung ke atas tombol Joystick & Lompat Roblox!
 */
class FloatingOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var configRepository: ConfigRepository
    private lateinit var captureManager: ScreenCaptureManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var arGuideView: ArGuideOverlayView? = null
    private var controlRootView: View? = null
    private var controlParams: WindowManager.LayoutParams? = null

    private var collapsedBubble: LinearLayout? = null
    private var bubbleGlyphView: TextView? = null
    private var bubbleDotView: View? = null

    private var expandedPanel: LinearLayout? = null
    private var panelStatusText: TextView? = null
    private var panelStatsText: TextView? = null
    private var scanToggleBtn: Button? = null
    private var autoJumpToggleBtn: Button? = null
    private var arToggleBtn: Button? = null
    private var dragCalibBtn: Button? = null
    private var modeButtons = mutableMapOf<NavigationMode, Button>()

    // Draggable calibration handles (only attached in calibration drag mode)
    private var joyHandleView: TextView? = null
    private var joyHandleParams: WindowManager.LayoutParams? = null
    private var jumpHandleView: TextView? = null
    private var jumpHandleParams: WindowManager.LayoutParams? = null

    private var isExpanded = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        configRepository = ConfigRepository(this)
        OverlayControllerState.setConfig(configRepository.load())

        captureManager = ScreenCaptureManager(this) {
            serviceScope.launch {
                OverlayControllerState.updateStatus {
                    it.copy(
                        isProjectionActive = false,
                        isScanningActive = false,
                        isAutoJumpActive = false,
                        statusBanner = "Tangkapan layar dihentikan"
                    )
                }
                promoteForeground(includeMediaProjection = false)
            }
        }

        ensureNotificationChannel()
        promoteForeground(includeMediaProjection = false)

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        setupArGuideLayer()
        setupControlWindow()
        observeState()

        OverlayControllerState.updateStatus {
            it.copy(
                isOverlayRunning = true,
                statusBanner = "Floating Window aktif — siap memindai"
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_PROJECTION -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, -1)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                val enableAuto = intent.getBooleanExtra(EXTRA_ENABLE_AUTO_JUMP, false)
                if (resultData != null) {
                    promoteForeground(includeMediaProjection = true)
                    val ok = captureManager.start(resultCode, resultData)
                    if (ok && enableAuto && AutoJumpAccessibilityService.instance != null) {
                        OverlayControllerState.updateStatus {
                            it.copy(isAutoJumpActive = true, isScanningActive = true)
                        }
                    }
                }
            }
            ACTION_STOP_PROJECTION -> {
                captureManager.stop()
                promoteForeground(includeMediaProjection = false)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        captureManager.stop()
        detachCalibrationHandles()
        arGuideView?.let { runCatching { windowManager.removeView(it) } }
        controlRootView?.let { runCatching { windowManager.removeView(it) } }
        arGuideView = null
        controlRootView = null
        OverlayControllerState.updateStatus {
            it.copy(
                isOverlayRunning = false,
                isProjectionActive = false,
                isScanningActive = false,
                isAutoJumpActive = false,
                isCalibrationDragMode = false
            )
        }
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(status: RuntimeStatus): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentText = when {
            status.isAutoJumpActive -> getString(R.string.notification_text_auto)
            status.isScanningActive -> getString(R.string.notification_text_scanning)
            else -> getString(R.string.notification_text_standby)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(contentText)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Tutup",
                    stopIntent
                ).build()
            )
            .build()
    }

    private fun promoteForeground(includeMediaProjection: Boolean) {
        val notif = buildNotification(OverlayControllerState.status.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (includeMediaProjection) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(NOTIFICATION_ID, notif, type)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (includeMediaProjection) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                0
            }
            startForeground(NOTIFICATION_ID, notif, type)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun setupArGuideLayer() {
        val view = ArGuideOverlayView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        arGuideView = view
        runCatching { windowManager.addView(view, params) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupControlWindow() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // --- Collapsed floating bubble ---
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val sizePx = dp(56)
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E60E121A"))
                setStroke(dp(3), Color.parseColor("#FFD600"))
            }
            elevation = dp(10).toFloat()
        }

        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                bottomMargin = dp(2)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00D4FF"))
            }
        }
        val glyph = TextView(this).apply {
            text = "⤊"
            setTextColor(Color.parseColor("#FFD600"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        bubble.addView(dot)
        bubble.addView(glyph)
        collapsedBubble = bubble
        bubbleDotView = dot
        bubbleGlyphView = glyph

        // --- Expanded tactical mini HUD panel ---
        val panel = buildExpandedPanel()
        panel.visibility = View.GONE
        expandedPanel = panel

        root.addView(bubble)
        root.addView(panel)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(120)
        }

        attachDragListener(bubble, params) { toggleExpanded(true) }

        controlRootView = root
        controlParams = params
        runCatching { windowManager.addView(root, params) }
    }

    private fun buildExpandedPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(12)
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams(dp(236), LinearLayout.LayoutParams.WRAP_CONTENT)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#EB0E121A"))
                setStroke(dp(2), Color.parseColor("#44FFD600"))
            }
            elevation = dp(12).toFloat()
        }

        // Header drag bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val title = TextView(this).apply {
            text = "OBBYPILOT HUD"
            setTextColor(Color.parseColor("#FFD600"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val collapseBtn = makeMiniButton("—", "#232C3F", "#F3F6FC") {
            toggleExpanded(false)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(34))
        }
        header.addView(title)
        header.addView(collapseBtn)
        panel.addView(header)

        // Attach drag on header to move the expanded panel smoothly
        controlParams?.let { p -> attachDragListener(header, p) {} }
        header.post {
            controlParams?.let { p -> attachDragListener(header, p) {} }
        }

        // Status & stats readout
        val statusTv = TextView(this).apply {
            text = "Siaga"
            setTextColor(Color.parseColor("#00D4FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(2))
        }
        val statsTv = TextView(this).apply {
            text = "FPS: 0.0  •  Aman: --%  •  Aksi: •"
            setTextColor(Color.parseColor("#9BA8C2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.MONOSPACE
            setPadding(0, 0, 0, dp(8))
        }
        panelStatusText = statusTv
        panelStatsText = statsTv
        panel.addView(statusTv)
        panel.addView(statsTv)

        // Primary toggles row
        val primaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        val scanBtn = makeMiniButton("SCAN JALUR", "#1E2636", "#F3F6FC") {
            handleToggleScan()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) }
        }
        val autoBtn = makeMiniButton("AUTO LOMPAT", "#1E2636", "#F3F6FC") {
            handleToggleAutoJump()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { leftMargin = dp(4) }
        }
        scanToggleBtn = scanBtn
        autoJumpToggleBtn = autoBtn
        primaryRow.addView(scanBtn)
        primaryRow.addView(autoBtn)
        panel.addView(primaryRow)

        // Mode switcher pills
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        NavigationMode.entries.forEachIndexed { idx, mode ->
            val btn = makeMiniButton(mode.shortLabel, "#161C28", "#9BA8C2") {
                OverlayControllerState.updateConfig { cfg ->
                    cfg.copy(mode = mode).also { configRepository.save(it) }
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply {
                    if (idx < NavigationMode.entries.lastIndex) rightMargin = dp(3)
                }
            }
            modeButtons[mode] = btn
            modeRow.addView(btn)
        }
        panel.addView(modeRow)

        // Utility row: AR Grid, Atur Tombol, Uji Lompat
        val utilRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        val arBtn = makeMiniButton("AR ON", "#062A36", "#00D4FF") {
            OverlayControllerState.updateConfig { cfg ->
                cfg.copy(showArGuide = !cfg.showArGuide).also { configRepository.save(it) }
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(3) }
        }
        val dragBtn = makeMiniButton("ATUR", "#1E2636", "#FFD600") {
            toggleCalibrationDragMode()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
        }
        val testJumpBtn = makeMiniButton("UJI", "#1E2636", "#00E676") {
            val acc = AutoJumpAccessibilityService.instance
            if (acc != null) {
                val (w, h, _) = captureManager.getScreenSpec()
                acc.performTestJump(OverlayControllerState.config.value, w, h)
            } else {
                OverlayControllerState.updateStatus {
                    it.copy(statusBanner = "Aktifkan Aksesibilitas dulu!")
                }
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply { leftMargin = dp(3) }
        }
        arToggleBtn = arBtn
        dragCalibBtn = dragBtn
        utilRow.addView(arBtn)
        utilRow.addView(dragBtn)
        utilRow.addView(testJumpBtn)
        panel.addView(utilRow)

        // Footer row: Buka App & Tutup
        val footerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val openAppBtn = makeMiniButton("BUKA APP", "#161C28", "#9BA8C2") {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
            toggleExpanded(false)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(4) }
        }
        val closeBtn = makeMiniButton("TUTUP", "#3B0E14", "#FF2E43") {
            stopSelf()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply { leftMargin = dp(4) }
        }
        footerRow.addView(openAppBtn)
        footerRow.addView(closeBtn)
        panel.addView(footerRow)

        return panel
    }

    private fun handleToggleScan() {
        val status = OverlayControllerState.status.value
        if (!status.isProjectionActive) {
            startActivity(ScreenCapturePermissionActivity.createIntent(this, enableAutoJump = false))
            return
        }
        OverlayControllerState.updateStatus {
            val next = !it.isScanningActive
            it.copy(
                isScanningActive = next,
                isAutoJumpActive = if (!next) false else it.isAutoJumpActive,
                statusBanner = if (next) "Memindai jalur aman…" else "Pemindaian dijeda"
            )
        }
    }

    private fun handleToggleAutoJump() {
        val status = OverlayControllerState.status.value
        if (AutoJumpAccessibilityService.instance == null) {
            OverlayControllerState.updateStatus {
                it.copy(statusBanner = "Aktifkan Layanan Aksesibilitas di App!")
            }
            return
        }
        if (!status.isProjectionActive) {
            startActivity(ScreenCapturePermissionActivity.createIntent(this, enableAutoJump = true))
            return
        }
        OverlayControllerState.updateStatus {
            val next = !it.isAutoJumpActive
            it.copy(
                isAutoJumpActive = next,
                isScanningActive = if (next) true else it.isScanningActive,
                statusBanner = if (next) "AUTO LOMPAT AKTIF!" else "Auto Lompat dimatikan"
            )
        }
    }

    private fun toggleCalibrationDragMode() {
        val next = !OverlayControllerState.status.value.isCalibrationDragMode
        OverlayControllerState.updateStatus {
            it.copy(
                isCalibrationDragMode = next,
                statusBanner = if (next) "Geser bulatan JOY & LOMPAT lalu ketuk SIMPAN" else "Kalibrasi disimpan"
            )
        }
        if (next) {
            attachCalibrationHandles()
        } else {
            detachCalibrationHandles()
            configRepository.save(OverlayControllerState.config.value)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachCalibrationHandles() {
        detachCalibrationHandles()
        val (w, h, _) = captureManager.getScreenSpec()
        val cfg = OverlayControllerState.config.value

        val joyView = makeDraggableTarget("JOY", "#00D4FF")
        val joySize = dp(68)
        val jp = WindowManager.LayoutParams(
            joySize,
            joySize,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (cfg.joystickCenterX * w - joySize / 2).toInt()
            y = (cfg.joystickCenterY * h - joySize / 2).toInt()
        }
        attachHandleDrag(joyView, jp) { newX, newY ->
            val (sw, sh, _) = captureManager.getScreenSpec()
            OverlayControllerState.updateConfig {
                it.copy(
                    joystickCenterX = ((newX + joySize / 2f) / sw).coerceIn(0.05f, 0.95f),
                    joystickCenterY = ((newY + joySize / 2f) / sh).coerceIn(0.05f, 0.95f)
                )
            }
        }
        joyHandleView = joyView
        joyHandleParams = jp
        runCatching { windowManager.addView(joyView, jp) }

        val jumpView = makeDraggableTarget("LOMPAT", "#FFD600")
        val jumpSize = dp(64)
        val jmp = WindowManager.LayoutParams(
            jumpSize,
            jumpSize,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (cfg.jumpButtonX * w - jumpSize / 2).toInt()
            y = (cfg.jumpButtonY * h - jumpSize / 2).toInt()
        }
        attachHandleDrag(jumpView, jmp) { newX, newY ->
            val (sw, sh, _) = captureManager.getScreenSpec()
            OverlayControllerState.updateConfig {
                it.copy(
                    jumpButtonX = ((newX + jumpSize / 2f) / sw).coerceIn(0.05f, 0.95f),
                    jumpButtonY = ((newY + jumpSize / 2f) / sh).coerceIn(0.05f, 0.95f)
                )
            }
        }
        jumpHandleView = jumpView
        jumpHandleParams = jmp
        runCatching { windowManager.addView(jumpView, jmp) }
    }

    private fun detachCalibrationHandles() {
        joyHandleView?.let { runCatching { windowManager.removeView(it) } }
        jumpHandleView?.let { runCatching { windowManager.removeView(it) } }
        joyHandleView = null
        joyHandleParams = null
        jumpHandleView = null
        jumpHandleParams = null
    }

    private fun makeDraggableTarget(label: String, strokeHex: String): TextView =
        TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#660E121A"))
                setStroke(dp(3), Color.parseColor(strokeHex))
            }
        }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachHandleDrag(
        view: View,
        params: WindowManager.LayoutParams,
        onMoved: (Int, Int) -> Unit
    ) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    runCatching { windowManager.updateViewLayout(view, params) }
                    onMoved(params.x, params.y)
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        isExpanded = expand
        collapsedBubble?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
        if (expand) {
            controlParams?.let { params ->
                // Attach drag on panel header once layout exists
                expandedPanel?.getChildAt(0)?.let { header ->
                    attachDragListener(header, params) {}
                }
            }
        }
    }

    private fun makeMiniButton(
        text: String,
        bgHex: String,
        fgHex: String,
        onClick: () -> Unit
    ): Button = Button(this).apply {
        this.text = text
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setTextColor(Color.parseColor(fgHex))
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(4), 0, dp(4), 0)
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(Color.parseColor(bgHex))
        }
        setOnClickListener { onClick() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(
        target: View,
        params: WindowManager.LayoutParams,
        onClick: () -> Unit
    ) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var initX = 0
        var initY = 0
        var downRawX = 0f
        var downRawY = 0f
        var dragging = false

        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        params.x = initX + dx.toInt()
                        params.y = initY + dy.toInt()
                        controlRootView?.let { root ->
                            runCatching { windowManager.updateViewLayout(root, params) }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) onClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun observeState() {
        serviceScope.launch {
            combine(
                OverlayControllerState.config,
                OverlayControllerState.status
            ) { cfg, status -> cfg to status }
                .collect { (cfg, status) ->
                    applyUiState(cfg, status)
                }
        }
    }

    private fun applyUiState(cfg: DetectionConfig, status: RuntimeStatus) {
        arGuideView?.updateState(cfg, status.latestDetection)
        expandedPanel?.alpha = cfg.overlayOpacity.coerceIn(0.45f, 1.0f)

        val ringColor = when {
            status.latestDetection?.isHazardAlert == true && status.isScanningActive -> "#FF2E43"
            status.isAutoJumpActive -> "#00E676"
            status.isScanningActive -> "#FFD600"
            else -> "#00D4FF"
        }
        (bubbleDotView?.background as? GradientDrawable)?.setColor(Color.parseColor(ringColor))
        (collapsedBubble?.background as? GradientDrawable)?.setStroke(dp(3), Color.parseColor(ringColor))
        bubbleGlyphView?.text = when (status.lastAction) {
            MoveAction.HOLD_SAFE -> "⤊"
            else -> status.lastAction.arrowGlyph
        }

        panelStatusText?.text = status.statusBanner
        panelStatusText?.setTextColor(Color.parseColor(ringColor))

        val safePct = status.latestDetection?.let { "${(it.safeRatio * 100).toInt()}%" } ?: "--%"
        panelStatsText?.text = String.format(
            "FPS: %.1f • Aman: %s • %s",
            status.currentFps,
            safePct,
            status.lastAction.arrowGlyph
        )

        scanToggleBtn?.apply {
            text = if (status.isScanningActive) "SCAN ON" else "SCAN JALUR"
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(if (status.isScanningActive) "#FFD600" else "#1E2636"))
            }
            setTextColor(Color.parseColor(if (status.isScanningActive) "#0A0D13" else "#F3F6FC"))
        }

        autoJumpToggleBtn?.apply {
            text = if (status.isAutoJumpActive) "AUTO ON" else "AUTO LOMPAT"
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(if (status.isAutoJumpActive) "#00E676" else "#1E2636"))
            }
            setTextColor(Color.parseColor(if (status.isAutoJumpActive) "#0A0D13" else "#F3F6FC"))
        }

        arToggleBtn?.apply {
            text = if (cfg.showArGuide) "AR ON" else "AR OFF"
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(if (cfg.showArGuide) "#062A36" else "#1E2636"))
            }
            setTextColor(Color.parseColor(if (cfg.showArGuide) "#00D4FF" else "#667491"))
        }

        dragCalibBtn?.apply {
            text = if (status.isCalibrationDragMode) "SIMPAN" else "ATUR"
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(if (status.isCalibrationDragMode) "#FFD600" else "#1E2636"))
            }
            setTextColor(Color.parseColor(if (status.isCalibrationDragMode) "#0A0D13" else "#FFD600"))
        }

        modeButtons.forEach { (mode, btn) ->
            val selected = mode == cfg.mode
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(if (selected) "#332B00" else "#161C28"))
                if (selected) setStroke(dp(1), Color.parseColor("#FFD600"))
            }
            btn.setTextColor(Color.parseColor(if (selected) "#FFD600" else "#9BA8C2"))
        }

        // Update foreground notification dynamically
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(status))
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        const val CHANNEL_ID = "obbypilot_overlay_channel"
        const val NOTIFICATION_ID = 2049

        const val ACTION_START_PROJECTION = "com.example.action.START_PROJECTION"
        const val ACTION_STOP_PROJECTION = "com.example.action.STOP_PROJECTION"
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_ENABLE_AUTO_JUMP = "extra_enable_auto_jump"

        fun start(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
        }
    }
}
