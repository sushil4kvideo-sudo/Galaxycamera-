package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.graphics.RectF
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.TotalCaptureResult
import android.location.Location
import android.location.LocationManager
import android.media.Image
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Size
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewStub
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sec.android.app.camera.MainLayout
import com.sec.android.app.camera.controller.ActivePanelType
import com.sec.android.app.camera.controller.KeyScreenController
import com.sec.android.app.camera.controller.ModeAndProController
import com.sec.android.app.camera.controller.MoreAndMenuController
import com.sec.android.app.camera.data.AspectRatio
import com.sec.android.app.camera.data.BokehEffect
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.data.DiscoveredLens
import com.sec.android.app.camera.data.FilterPreset
import com.sec.android.app.camera.data.PhotoResolution
import com.sec.android.app.camera.data.ProManualSettings
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.data.TimerMode
import com.sec.android.app.camera.data.VideoFps
import com.sec.android.app.camera.data.VideoResolution
import com.sec.android.app.camera.engine.Camera2Engine
import com.sec.android.app.camera.engine.CameraDiscoveryManager
import com.sec.android.app.camera.engine.CameraEngineListener
import com.sec.android.app.camera.engine.MediaStoreSaver
import com.sec.android.app.camera.engine.PanoramaStitcher
import com.sec.android.app.camera.engine.SoundPlayer
import com.sec.android.app.camera.engine.WatermarkRenderer
import com.sec.android.app.camera.layer.LayerManagerView
import com.sec.android.app.camera.layer.dimscreen.DimScreenLayerView
import com.sec.android.app.camera.layer.keyscreen.KeyScreenLayerView
import com.sec.android.app.camera.layer.menu.MenuLayerView
import com.sec.android.app.camera.layer.popup.PopupLayerView
import com.sec.android.app.camera.layer.previewanimation.PreviewAnimationLayerView
import com.sec.android.app.camera.layer.previewoverlay.PreviewOverlayLayerView
import com.sec.android.app.camera.layer.previewoverlay.aeaf.AeAfView
import com.sec.android.app.camera.layer.previewoverlay.face.FaceGroupView
import com.sec.android.app.camera.layer.previewoverlay.guideline.GuideLineView
import com.sec.android.app.camera.layer.shootingmode.ShootingModeLayerView
import com.sec.android.app.camera.layer.shootingmodeoverlay.ShootingModeOverlayLayerView
import com.sec.android.app.camera.layer.shootingmodeoverlay.floatingshutterbutton.FloatingShutterButtonView
import com.sec.android.app.camera.layer.shootingmodeoverlay.timer.TimerView
import com.sec.android.app.camera.setting.CameraSettingActivity
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2

class MainActivity : AppCompatActivity(), CameraEngineListener, SensorEventListener {

    private lateinit var prefs: CameraPreferences
    private lateinit var discovery: CameraDiscoveryManager
    private lateinit var saver: MediaStoreSaver
    private lateinit var soundPlayer: SoundPlayer
    private lateinit var engine: Camera2Engine
    private val stitcher = PanoramaStitcher()
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var rootLayout: MainLayout
    private lateinit var previewSurfaceView: SurfaceView
    private var cameraPausingView: android.widget.ImageView? = null
    private lateinit var layerManager: LayerManagerView
    private lateinit var keyScreenLayer: KeyScreenLayerView
    private lateinit var previewAnimationLayer: PreviewAnimationLayerView
    private lateinit var previewOverlayLayer: PreviewOverlayLayerView
    private lateinit var shootingModeLayer: ShootingModeLayerView
    private lateinit var menuLayer: MenuLayerView
    private lateinit var shootingModeOverlayLayer: ShootingModeOverlayLayerView
    private lateinit var popupLayer: PopupLayerView
    private lateinit var dimScreenLayer: DimScreenLayerView

    private var aeAfView: AeAfView? = null
    private var faceGroupView: FaceGroupView? = null
    private var guideLineView: GuideLineView? = null
    private var timerView: TimerView? = null
    private var floatingShutterView: FloatingShutterButtonView? = null

    private lateinit var keyScreenController: KeyScreenController
    private lateinit var modeController: ModeAndProController
    private lateinit var menuController: MoreAndMenuController

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private var currentMode: ShootingMode = ShootingMode.PHOTO
    private var currentCameraId: String = "0"
    private var currentZoom: Float = 1.0f
    private var isFrontCamera: Boolean = false
    private var isSurfaceReady: Boolean = false
    private var startupFailed: Boolean = false
    private var cameraOpenInFlight: Boolean = false
    private var cameraPreviewReady: Boolean = false
    private var lastCameraRequestId: String? = null
    private var lastCameraRequestMode: ShootingMode? = null
    private var lastCameraRequestSurface: Surface? = null
    private var lastRequestedPreviewAspectRatio: AspectRatio? = null
    private var cameraOpenTimeoutRunnable: Runnable? = null
    private var pendingVideoStartAfterAudioPermission: Boolean = false
    private var isRecording: Boolean = false
    private var isRecordingStarting: Boolean = false
    private var isRecordingPaused: Boolean = false
    private var latestMediaUri: Uri? = null
    private var activeTimer: CountDownTimer? = null
    private var panoCaptureRunnable: Runnable? = null

    // Camera permission is the only permission required to open the photo preview.
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openActiveCameraIfReady()
        } else {
            showToast("Camera permission is required to use the camera")
        }
    }

    // Ask for microphone access only when the user first starts a video recording.
    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingVideoStartAfterAudioPermission) {
            pendingVideoStartAfterAudioPermission = false
            if (!granted) {
                showToast("Microphone access denied. Video will be recorded without audio.")
            }
            startRecordingInternal()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Do not allow direct launcher/system intents to bypass the permission-free crash screen.
        if (!intent.getBooleanExtra(DiagnosticActivity.EXTRA_RUN_CAMERA, false)) {
            CrashReportStore.recordEvent(this, "MainActivity entry redirected to Crash Log screen; Run button has not been pressed")
            startActivity(Intent(this, DiagnosticActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
            finish()
            return
        }

        var startupStage = "Applying fullscreen window settings"
        CrashReportStore.markStage(this, startupStage)
        try {
            enableFullscreen()
            startupStage = "Inflating the camera layout"
            CrashReportStore.markStage(this, startupStage)
            setContentView(R.layout.main)

            startupStage = "Initializing camera services and preferences"
            CrashReportStore.markStage(this, startupStage)
            prefs = CameraPreferences(this)
            discovery = CameraDiscoveryManager(this)
            saver = MediaStoreSaver(this, WatermarkRenderer(this))
            soundPlayer = SoundPlayer(this)
            engine = Camera2Engine(this, discovery, saver, prefs).apply {
                listener = this@MainActivity
            }

            startupStage = "Restoring the last camera mode"
            CrashReportStore.markStage(this, startupStage)
            currentMode = if (prefs.keepCameraMode) prefs.lastShootingMode else ShootingMode.PHOTO
            if (currentMode == ShootingMode.MORE) currentMode = ShootingMode.PHOTO
            enforceModeAspectRatio()
            isFrontCamera = if (prefs.keepSelfieAngle) prefs.isFrontCamera else false
            currentCameraId = resolveCameraId(isFrontCamera) ?: "0"

            startupStage = "Inflating camera UI layers"
            CrashReportStore.markStage(this, startupStage)
            bindViews()
            startupStage = "Initializing camera controls"
            CrashReportStore.markStage(this, startupStage)
            setupControllers()
            setupGestures()
            setupSensors()
            setupBackNavigation()
            startupStage = "Loading the latest gallery thumbnail"
            CrashReportStore.markStage(this, startupStage)
            loadLatestGalleryThumb()

            startupStage = "Checking camera permission"
            CrashReportStore.markStage(this, startupStage)
            ensurePermissions()
        } catch (error: Throwable) {
            if (error is ThreadDeath || error is VirtualMachineError) throw error
            android.util.Log.e("GalaxyCameraStartup", "Startup failed at: $startupStage", error)
            showStartupFailure(startupStage, error)
        }
    }

    /**
     * Keep startup exceptions visible instead of letting the splash screen disappear into a
     * silent process crash. The report is deliberately generated from the real exception.
     */
    /**
     * Camera2 callbacks can arrive after Activity.onPause/onDestroy. Never let late callbacks
     * touch detached views or uninitialized controllers on the main thread.
     */
    private fun dismissAllPanelsExcept(keep: ActivePanelType) {
        if (keep != ActivePanelType.MENU_LAYER && ::menuController.isInitialized) {
            menuController.dismissMenuImmediately()
        }
        if (::keyScreenController.isInitialized) {
            keyScreenController.closeTransientPanels(keep, animate = false)
        }
        val keepModePanel = keep == ActivePanelType.PRO_SLIDER ||
            keep == ActivePanelType.PRO_AUDIO ||
            keep == ActivePanelType.PRO_FOCUS ||
            keep == ActivePanelType.PRO_WB_TINT ||
            keep == ActivePanelType.PORTRAIT_DIALER
        if (!keepModePanel && ::modeController.isInitialized) {
            modeController.closeAllPanels()
        }
    }

    private fun postUiSafely(operation: String, action: () -> Unit) {
        mainHandler.post {
            if (isFinishing || isDestroyed) return@post
            try {
                action()
            } catch (error: Throwable) {
                if (error is ThreadDeath || error is VirtualMachineError) throw error
                android.util.Log.e("GalaxyCameraUi", "$operation failed", error)
            }
        }
    }

    private fun showStartupFailure(stage: String, error: Throwable) {
        if (error is ThreadDeath || error is VirtualMachineError) throw error

        startupFailed = true
        cameraOpenInFlight = false
        cameraPreviewReady = false
        cancelCameraOpenWatchdog()
        cameraPausingView?.visibility = View.GONE
        CrashReportStore.recordHandledFailure(this, stage, error)

        if (::engine.isInitialized) {
            runCatching { engine.closeCamera() }
        }

        android.util.Log.e("GalaxyCameraStartup", "Startup failed at: $stage", error)
        startActivity(Intent(this, DiagnosticActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        })
        finish()
    }

    private fun enableFullscreen() {
        // This is a full-screen camera activity, not a floating/dialog window. Explicitly
        // request the complete display bounds so a compatibility-sized activity window cannot
        // leave the camera controls compressed into the upper-left portion of the display.
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.TRANSPARENT
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    @Suppress("DEPRECATION")
    private fun windowMetricsSummary(): String {
        val realDisplaySize = Point()
        runCatching { windowManager.defaultDisplay.getRealSize(realDisplaySize) }
        val metrics = resources.displayMetrics
        val decor = window.decorView
        val currentBounds = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching { windowManager.currentWindowMetrics.bounds.toShortString() }.getOrDefault("unavailable")
        } else {
            "unavailable"
        }
        return "physicalDisplay=${realDisplaySize.x}x${realDisplaySize.y}, " +
            "resourcePixels=${metrics.widthPixels}x${metrics.heightPixels}, " +
            "density=${metrics.density}, screenDp=${resources.configuration.screenWidthDp}x${resources.configuration.screenHeightDp}, " +
            "windowBounds=$currentBounds, decor=${decor.width}x${decor.height}, " +
            "content=${if (::rootLayout.isInitialized) rootLayout.width else 0}x${if (::rootLayout.isInitialized) rootLayout.height else 0}"
    }

    private fun logWindowBounds(stage: String) {
        rootLayout.post {
            val summary = windowMetricsSummary()
            android.util.Log.i("GalaxyCameraWindow", "$stage: $summary")
            val realDisplaySize = Point()
            runCatching { windowManager.defaultDisplay.getRealSize(realDisplaySize) }
            if (realDisplaySize.x > 0 && rootLayout.width < realDisplaySize.x * 0.9f) {
                android.util.Log.w(
                    "GalaxyCameraWindow",
                    "Camera root is narrower than the physical display. Verify display compatibility / one-handed window mode. $summary"
                )
            }
        }
    }

    private fun bindViews() {
        rootLayout = findViewById(R.id.base_layout)
        rootLayout.layoutParams = rootLayout.layoutParams.apply {
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
        }
        logWindowBounds("Camera UI bound")
        previewSurfaceView = findViewById(R.id.camera_preview)
        cameraPausingView = findViewById(R.id.CameraPausingView)
        cameraPausingView?.visibility = View.GONE
        val layerStub = findViewById<ViewStub>(R.id.layer_manager)
        layerManager = layerStub.inflate() as LayerManagerView
        layerManager.inflateSubLayers()

        keyScreenLayer = layerManager.keyScreenLayer
        previewAnimationLayer = layerManager.previewAnimationLayer
        previewOverlayLayer = layerManager.previewOverlayLayer
        shootingModeLayer = layerManager.shootingModeLayer
        menuLayer = layerManager.menuLayer
        shootingModeOverlayLayer = layerManager.shootingModeOverlayLayer
        popupLayer = layerManager.popupLayer
        dimScreenLayer = layerManager.dimScreenLayer

        aeAfView = previewOverlayLayer.findViewById(R.id.ae_af)
        faceGroupView = previewOverlayLayer.findViewById(R.id.face_group_view)
        guideLineView = previewOverlayLayer.findViewById<ViewStub>(R.id.guide_line_view_stub)?.inflate() as? GuideLineView
        timerView = shootingModeOverlayLayer.findViewById(R.id.timer)
        floatingShutterView = shootingModeOverlayLayer.findViewById(R.id.floating_shutter_button_group)

        aeAfView?.onEvChanged = { evStep ->
            engine.setEvStep(evStep)
        }

        floatingShutterView?.setOnClickListener {
            handleShutterAction()
        }

        previewSurfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                isSurfaceReady = true
                logWindowBounds("Preview surface created")
                openActiveCameraIfReady()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                if (width > 0 && height > 0 && !cameraPreviewReady) {
                    openActiveCameraIfReady()
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                isSurfaceReady = false
                cameraOpenInFlight = false
                cameraPreviewReady = false
                cancelCameraOpenWatchdog()
                cameraPausingView?.visibility = View.GONE
                engine.closeCamera()
            }
        })
    }

    private fun setupControllers() {
        keyScreenController = KeyScreenController(this, keyScreenLayer, prefs).apply {
            callback = object : KeyScreenController.Callback {
                override fun onShutterPressed() = handleShutterAction()
                override fun onShutterLongPressed() = handleLongPressShutter()
                override fun onStopRecordingPressed() = stopRecording()
                override fun onPauseResumeRecordingPressed() = togglePauseRecording()
                override fun onCaptureSnapshotPressed() {
                    soundPlayer.playShutter(prefs.shutterSoundEnabled)
                    engine.captureStill()
                }
                override fun onSwitchCameraPressed() = switchFrontBackCamera()
                override fun onGalleryPressed() = openGallery()
                override fun onModeSelected(mode: ShootingMode) = selectShootingMode(mode)
                override fun onLensSelected(lens: DiscoveredLens) = switchToLens(lens)
                override fun onZoomChanged(zoomRatio: Float) {
                    currentZoom = zoomRatio
                    engine.setZoom(zoomRatio)
                    modeController.onZoomChanged(zoomRatio)
                }
                override fun onOpenSettingsPressed() {
                    dismissAllPanelsExcept(ActivePanelType.NONE)
                    startActivity(Intent(this@MainActivity, CameraSettingActivity::class.java))
                }
                override fun onOpenVideoResolutionMenu() {
                    dismissAllPanelsExcept(ActivePanelType.MENU_LAYER)
                    menuController.showVideoResolutionMenu(engine.activeProfile)
                }
                override fun onOpenPhotoResolutionMenu() {
                    dismissAllPanelsExcept(ActivePanelType.MENU_LAYER)
                    menuController.showPhotoResolutionMenu(engine.activeProfile)
                }
                override fun onOpenFilterMenu() {
                    dismissAllPanelsExcept(ActivePanelType.MENU_LAYER)
                    menuController.showFilterMenu()
                }
                override fun onPhotoResolutionChanged(resolution: PhotoResolution) {
                    keyScreenController.refreshQuickSettings()
                    openActiveCameraIfReady(force = true)
                }
                override fun onPanelOpening(panel: ActivePanelType) {
                    dismissAllPanelsExcept(panel)
                }
                override fun onQuickSettingChanged() {
                    engine.setFlashMode(prefs.flashMode)
                    val aspectRatioChanged = lastRequestedPreviewAspectRatio != prefs.aspectRatio
                    applyPreviewAspectRatio()
                    refreshOverlayPreferences()
                    if (aspectRatioChanged) {
                        lastRequestedPreviewAspectRatio = prefs.aspectRatio
                        openActiveCameraIfReady(force = true)
                    }
                }
            }
        }

        modeController = ModeAndProController(this, shootingModeLayer, prefs).apply {
            callback = object : ModeAndProController.Callback {
                override fun onProSettingsUpdated(settings: ProManualSettings) {
                    engine.updateProSettings(settings)
                }
                override fun onZoomUpdated(zoomRatio: Float) {
                    currentZoom = zoomRatio
                    engine.setZoom(zoomRatio)
                    keyScreenController.setZoomDisplay(zoomRatio)
                }
                override fun onBokehChanged(effect: BokehEffect, strength: Int) {
                    showToast("${effect.label} ($strength)")
                }
                override fun onNightModeMaxChanged(isMax: Boolean) {
                    showToast(if (isMax) "Night Max exposure enabled" else "Night Auto exposure")
                }
                override fun onDisplayOffToggled(dimmed: Boolean) {
                    dimScreenLayer.visibility = if (dimmed) View.VISIBLE else View.GONE
                    dimScreenLayer.setBackgroundColor(Color.argb(if (dimmed) 220 else 0, 0, 0, 0))
                    dimScreenLayer.setOnClickListener {
                        dimScreenLayer.visibility = View.GONE
                    }
                }
                override fun onToast(message: String) = showToast(message)
                override fun onPanelOpening(panel: ActivePanelType) {
                    dismissAllPanelsExcept(panel)
                }
            }
        }

        menuController = MoreAndMenuController(this, menuLayer, prefs).apply {
            callback = object : MoreAndMenuController.Callback {
                override fun onModeChosenFromMore(mode: ShootingMode) = selectShootingMode(mode)
                override fun onPinnedModesUpdated() {
                    keyScreenController.reloadShootingModeBar()
                }
                override fun onVideoQualityUpdated(resolution: VideoResolution, fps: VideoFps) {
                    keyScreenController.refreshQuickSettings()
                    applyPreviewAspectRatio()
                    openActiveCameraIfReady(force = true)
                }
                override fun onPhotoResolutionUpdated(resolution: PhotoResolution) {
                    keyScreenController.refreshQuickSettings()
                    // The JPEG ImageReader is sized when Camera2 opens; reopen to apply the new output size.
                    openActiveCameraIfReady(force = true)
                }
                override fun onFilterSelected(filter: FilterPreset) {
                    keyScreenController.refreshQuickSettings()
                    showToast("Filter: ${filter.label}")
                }
                override fun onPanelOpening(panel: ActivePanelType) {
                    dismissAllPanelsExcept(panel)
                }
                override fun onMenuClosed() = Unit
            }
        }

        selectShootingMode(currentMode)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupGestures() {
        val touchArea = layerManager.findViewById<View>(R.id.touch_area) ?: previewSurfaceView
        val scaleDetector = ScaleGestureDetector(
            this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val profile = engine.activeProfile ?: return false
                    currentZoom = (currentZoom * detector.scaleFactor)
                        .coerceIn(profile.zoomRange.lower, profile.zoomRange.upper)
                    engine.setZoom(currentZoom)
                    keyScreenController.setZoomDisplay(currentZoom)
                    modeController.onZoomChanged(currentZoom)
                    return true
                }
            }
        )

        val gestureDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapUp(e: MotionEvent): Boolean {
                    if (menuController.isMenuShowing) {
                        menuController.closeMenu()
                        return true
                    }
                    keyScreenController.setQuickPanelExpanded(false)
                    val w = touchArea.width.coerceAtLeast(1)
                    val h = touchArea.height.coerceAtLeast(1)
                    aeAfView?.showFocusAt(e.x, e.y, locked = false)
                    engine.triggerTapToFocus(e.x / w, e.y / h)
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    val w = touchArea.width.coerceAtLeast(1)
                    val h = touchArea.height.coerceAtLeast(1)
                    aeAfView?.showFocusAt(e.x, e.y, locked = true)
                    engine.setAeAfLocked(true)
                    engine.triggerTapToFocus(e.x / w, e.y / h)
                    performHaptic()
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (e1 == null || isRecording) return false
                    val dx = e2.x - e1.x
                    val dy = e2.y - e1.y
                    if (abs(dx) > abs(dy) && abs(dx) > 140f) {
                        cycleMainBarMode(if (dx < 0) 1 else -1)
                        return true
                    } else if (abs(dy) > abs(dx) && abs(dy) > 180f) {
                        switchFrontBackCamera()
                        return true
                    }
                    return false
                }
            }
        )

        touchArea.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            true
        }
    }

    private fun cycleMainBarMode(delta: Int) {
        val bar = prefs.pinnedModes.mapNotNull { id ->
            ShootingMode.entries.firstOrNull { it.id == id }
        } + ShootingMode.MORE
        val idx = bar.indexOf(currentMode).coerceAtLeast(0)
        val next = bar[(idx + delta).coerceIn(0, bar.lastIndex)]
        selectShootingMode(next)
    }

    private fun setupSensors() {
        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    menuController.isMenuShowing -> menuController.closeMenu()
                    keyScreenController.hasTransientPanels || modeController.hasOpenPanels ->
                        dismissAllPanelsExcept(ActivePanelType.NONE)
                    isRecording -> stopRecording()
                    currentMode !in listOf(ShootingMode.PHOTO, ShootingMode.PORTRAIT, ShootingMode.VIDEO) ->
                        selectShootingMode(ShootingMode.PHOTO)
                    else -> finish()
                }
            }
        })
    }

    private fun ensurePermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            openActiveCameraIfReady()
        }
    }

    private fun resolveCameraId(front: Boolean): String? {
        return if (front) discovery.findDefaultFrontCameraId() else discovery.findDefaultBackCameraId()
    }

    private fun cancelCameraOpenWatchdog() {
        cameraOpenTimeoutRunnable?.let(mainHandler::removeCallbacks)
        cameraOpenTimeoutRunnable = null
    }

    private fun startCameraOpenWatchdog(cameraId: String, mode: ShootingMode, surface: Surface) {
        cancelCameraOpenWatchdog()
        val timeout = Runnable {
            if (cameraOpenInFlight && !cameraPreviewReady &&
                lastCameraRequestId == cameraId &&
                lastCameraRequestMode == mode &&
                lastCameraRequestSurface === surface
            ) {
                cameraOpenInFlight = false
                cameraPausingView?.visibility = View.GONE
                showStartupFailure(
                    "Waiting for Camera2 preview",
                    IllegalStateException(
                        "Camera HAL did not complete preview startup within 15 seconds. " +
                            "cameraId=$cameraId, mode=$mode, surfaceValid=${surface.isValid}\n" +
                            windowMetricsSummary()
                    )
                )
            }
        }
        cameraOpenTimeoutRunnable = timeout
        mainHandler.postDelayed(timeout, 15_000L)
    }

    private fun openActiveCameraIfReady(force: Boolean = false) {
        if (!isSurfaceReady) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        val surface = previewSurfaceView.holder.surface
        if (!surface.isValid) return

        val sameRequest = lastCameraRequestId == currentCameraId &&
            lastCameraRequestMode == currentMode &&
            lastCameraRequestSurface === surface
        if (!force && sameRequest && (cameraOpenInFlight || cameraPreviewReady)) {
            return
        }

        enforceModeAspectRatio()
        val ratio = aspectRatioFloat(prefs.aspectRatio)
        val previewTargetSize = if (currentMode.isVideoMode) {
            Size(prefs.videoResolution.width, prefs.videoResolution.height)
        } else null
        lastRequestedPreviewAspectRatio = prefs.aspectRatio
        val rot = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            display?.rotation ?: 0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }

        CrashReportStore.markStage(this, "Opening cameraId=$currentCameraId mode=$currentMode")
        cameraOpenInFlight = true
        cameraPreviewReady = false
        lastCameraRequestId = currentCameraId
        lastCameraRequestMode = currentMode
        lastCameraRequestSurface = surface
        // Keep the camera controls visible while the HAL initializes. The old full-screen
        // pausing graphic looked like an app splash/crash screen on non-Samsung devices.
        cameraPausingView?.visibility = View.GONE
        startCameraOpenWatchdog(currentCameraId, currentMode, surface)

        try {
            engine.openCamera(
                cameraId = currentCameraId,
                surfaceHolder = previewSurfaceView.holder,
                targetRatio = ratio,
                mode = currentMode,
                displayRotation = rot,
                initialZoom = currentZoom,
                previewTargetSize = previewTargetSize
            )
        } catch (error: Throwable) {
            if (error is ThreadDeath || error is VirtualMachineError) throw error
            cameraOpenInFlight = false
            cameraPausingView?.visibility = View.GONE
            cancelCameraOpenWatchdog()
            showStartupFailure("Requesting camera preview", error)
        }
    }

    private fun selectShootingMode(mode: ShootingMode) {
        if (mode == ShootingMode.MORE) {
            dismissAllPanelsExcept(ActivePanelType.MENU_LAYER)
            menuController.showMoreModes()
            return
        }
        if (mode == currentMode && cameraPreviewReady) {
            keyScreenController.setSelectedMode(mode)
            return
        }

        dismissAllPanelsExcept(ActivePanelType.NONE)
        CrashReportStore.recordEvent(this, "Mode switch requested: ${currentMode.id} -> ${mode.id}")
        try {
            if (isRecording) stopRecording()
            currentMode = mode
            prefs.lastShootingMode = mode
            enforceModeAspectRatio()

            keyScreenController.setSelectedMode(mode)
            modeController.showMode(mode, engine.activeProfile)
            applyPreviewAspectRatio()
            openActiveCameraIfReady(force = true)

            CrashReportStore.recordEvent(this, "Mode switch UI applied: ${mode.id}")
        } catch (error: Throwable) {
            if (error is ThreadDeath || error is VirtualMachineError) throw error
            CrashReportStore.recordEvent(this, "Mode switch failed: ${mode.id}: ${error.message}")
            showStartupFailure("Switching camera mode to ${mode.id}", error)
        }
    }

    private fun switchToLens(lens: DiscoveredLens) {
        if (lens.cameraId != currentCameraId ||
            kotlin.math.abs(lens.cameraZoomRatio - currentZoom) > 0.05f
        ) {
            previewAnimationLayer.triggerCameraSwitchBlur()
        }
        if (lens.cameraId != currentCameraId) {
            currentCameraId = lens.cameraId
            currentZoom = lens.cameraZoomRatio
            openActiveCameraIfReady()
        } else {
            currentZoom = lens.cameraZoomRatio
            engine.setZoom(currentZoom)
            modeController.onZoomChanged(currentZoom)
        }
    }

    private fun switchFrontBackCamera() {
        isFrontCamera = !isFrontCamera
        prefs.isFrontCamera = isFrontCamera
        val nextId = resolveCameraId(isFrontCamera) ?: return
        currentCameraId = nextId
        currentZoom = 1.0f
        previewAnimationLayer.triggerCameraSwitchBlur()
        openActiveCameraIfReady()
    }

    private fun handleShutterAction() {
        performHaptic()
        if (currentMode == ShootingMode.PANORAMA) {
            if (stitcher.isCapturing) finishPanorama() else startPanorama()
            return
        }
        if (currentMode.isVideoMode) {
            if (isRecording) stopRecording() else startRecording()
            return
        }

        val timerSec = prefs.timerMode.seconds
        if (timerSec > 0) {
            startTimerCapture(timerSec)
        } else {
            executeStillCapture()
        }
    }

    private fun startTimerCapture(seconds: Int) {
        activeTimer?.cancel()
        activeTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val rem = ((millisUntilFinished + 900L) / 1000L).toInt().coerceAtLeast(1)
                timerView?.showNumber(rem)
                soundPlayer.playTimerTick(prefs.shutterSoundEnabled, rem <= 2)
            }
            override fun onFinish() {
                timerView?.hide()
                executeStillCapture()
            }
        }.start()
    }

    private fun executeStillCapture() {
        if (currentMode == ShootingMode.NIGHT) {
            val sec = if (prefs.nightMaxCapture) 4 else 2
            modeController.flashNightCapture(sec)
            mainHandler.postDelayed({ modeController.hideNightCountdown() }, sec * 500L)
        }
        soundPlayer.playShutter(prefs.shutterSoundEnabled)
        previewAnimationLayer.triggerShutterFlash()
        engine.captureStill()
    }

    private fun handleLongPressShutter() {
        if (currentMode == ShootingMode.PHOTO) {
            performHaptic()
            repeat(3) { idx ->
                mainHandler.postDelayed({
                    soundPlayer.playShutter(prefs.shutterSoundEnabled)
                    engine.captureStill()
                }, idx * 180L)
            }
        }
    }

    private fun startPanorama() {
        stitcher.start()
        showToast("Move camera steadily in one direction")
        val r = object : Runnable {
            override fun run() {
                if (!stitcher.isCapturing) return
                // Capture lightweight strip frame via snapshot bitmap fallback
                val w = previewSurfaceView.width.coerceAtLeast(1)
                val h = previewSurfaceView.height.coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w.coerceAtMost(720), h.coerceAtMost(540), Bitmap.Config.ARGB_8888)
                val strip = stitcher.addFrame(bmp)
                bmp.recycle()
                modeController.updatePanoramaStrip(strip)
                mainHandler.postDelayed(this, 320L)
            }
        }
        panoCaptureRunnable = r
        mainHandler.post(r)
    }

    private fun finishPanorama() {
        panoCaptureRunnable?.let { mainHandler.removeCallbacks(it) }
        val finalBmp = stitcher.finish()
        soundPlayer.playShutter(prefs.shutterSoundEnabled)
        if (finalBmp != null) {
            ioExecutor.execute {
                val uri = saver.saveProcessedBitmap(finalBmp, prefs, "PANO")
                finalBmp.recycle()
                mainHandler.post {
                    if (uri != null) {
                        latestMediaUri = uri
                        loadLatestGalleryThumb()
                        showToast("Panorama saved")
                    }
                }
            }
        }
    }

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            if (!pendingVideoStartAfterAudioPermission) {
                pendingVideoStartAfterAudioPermission = true
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            return
        }
        startRecordingInternal()
    }

    private fun startRecordingInternal() {
        if (isRecording || isRecordingStarting) return
        if (!cameraPreviewReady || engine.activeProfile == null) {
            showToast("Camera is not ready to record")
            return
        }
        val hasAudio = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        isRecordingStarting = true
        try {
            engine.startVideoRecording(
                resolution = prefs.videoResolution,
                fps = prefs.videoFps,
                hasAudioPermission = hasAudio,
                targetRatio = aspectRatioFloat(prefs.aspectRatio),
                speedMultiplier = if (currentMode == ShootingMode.HYPERLAPSE) prefs.hyperlapseSpeed else 1,
                slowMotion = currentMode == ShootingMode.SLOW_MOTION
            )
        } catch (error: Throwable) {
            if (error is ThreadDeath || error is VirtualMachineError) throw error
            isRecordingStarting = false
            showToast(error.message ?: "Unable to start video recording")
            android.util.Log.e("GalaxyCameraRecording", "Recording request failed", error)
        }
    }

    private fun togglePauseRecording() {
        if (!isRecording) return
        isRecordingPaused = !isRecordingPaused
        if (isRecordingPaused) {
            engine.pauseVideoRecording()
            modeController.pauseRecordingTimer()
        } else {
            engine.resumeVideoRecording()
            modeController.resumeRecordingTimer()
        }
        keyScreenController.setRecordingUi(true, isRecordingPaused)
    }

    private fun stopRecording() {
        if (!isRecording && !isRecordingStarting) return
        val wasRecording = isRecording
        isRecording = false
        isRecordingStarting = false
        isRecordingPaused = false
        if (wasRecording) soundPlayer.playRecordStop(prefs.shutterSoundEnabled)
        engine.stopVideoRecording()
        keyScreenController.setRecordingUi(false, false)
        modeController.stopRecordingTimer()
    }

    private fun enforceModeAspectRatio() {
        val required = if (currentMode.isVideoMode) AspectRatio.RATIO_9_16 else AspectRatio.RATIO_3_4
        if (prefs.aspectRatio != required) prefs.aspectRatio = required
    }

    private fun applyPreviewAspectRatio() {
        val parent = rootLayout
        val parentWidth = parent.width
        val parentHeight = parent.height
        if (parentWidth <= 0 || parentHeight <= 0) return

        val layoutParams = previewSurfaceView.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
            ?: return

        // MainLayout extends ConstraintLayout, so the preview must use ConstraintLayout.LayoutParams.
        // Constrain all four edges and use the calculated size to keep the preview centered.
        layoutParams.startToStart = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        layoutParams.endToEnd = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        layoutParams.topToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        layoutParams.bottomToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        layoutParams.horizontalBias = 0.5f
        layoutParams.verticalBias = 0.5f

        when (prefs.aspectRatio) {
            AspectRatio.RATIO_FULL -> {
                // Match the full parent bounds.
                layoutParams.width = 0
                layoutParams.height = 0
            }
            AspectRatio.RATIO_1_1 -> {
                val size = minOf(parentWidth, parentHeight)
                layoutParams.width = size
                layoutParams.height = size
            }
            else -> {
                // AspectRatio values are portrait height / width (4:3 or 16:9).
                val heightToWidth = aspectRatioFloat(prefs.aspectRatio)
                val desiredHeight = parentWidth * heightToWidth
                if (desiredHeight <= parentHeight) {
                    layoutParams.width = parentWidth
                    layoutParams.height = desiredHeight.toInt()
                } else {
                    layoutParams.width = (parentHeight / heightToWidth).toInt()
                    layoutParams.height = parentHeight
                }
            }
        }
        previewSurfaceView.layoutParams = layoutParams
    }

    private fun aspectRatioFloat(ratio: AspectRatio): Float {
        return when (ratio) {
            AspectRatio.RATIO_3_4 -> 4f / 3f
            AspectRatio.RATIO_9_16 -> 16f / 9f
            AspectRatio.RATIO_1_1 -> 1f
            AspectRatio.RATIO_FULL -> 20f / 9f
        }
    }

    private fun refreshOverlayPreferences() {
        guideLineView?.showGrid = prefs.guideLinesEnabled
        guideLineView?.showLevel = prefs.guideLinesEnabled
        floatingShutterView?.visibility = if (prefs.floatingShutterEnabled) View.VISIBLE else View.GONE
    }

    private fun openGallery() {
        val intent = if (latestMediaUri != null) {
            Intent(Intent.ACTION_VIEW, latestMediaUri).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("No gallery app found")
        }
    }

    private fun loadLatestGalleryThumb() {
        if (!::saver.isInitialized) return
        runCatching {
            ioExecutor.execute {
                val latest = saver.loadLatestThumbnail()
                mainHandler.post {
                    if (isFinishing || isDestroyed || !::keyScreenController.isInitialized) return@post
                    latestMediaUri = latest.uri
                    runCatching { keyScreenController.updateThumbnail(latest.bitmap) }
                        .onFailure { error ->
                            android.util.Log.e("GalaxyCameraStartup", "Gallery thumbnail UI update failed", error)
                        }
                }
            }
        }.onFailure { error ->
            android.util.Log.e("GalaxyCameraStartup", "Could not schedule gallery thumbnail load", error)
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastLocationIfPermitted(): Location? {
        if (!prefs.locationTagEnabled) return null
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine) return null
        val lm = getSystemService(LOCATION_SERVICE) as? LocationManager ?: return null
        return lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
    }

    private fun performHaptic() {
        if (!prefs.touchVibrationsEnabled) return
        val vib = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun showToast(message: String) {
        val existing = popupLayer.findViewById<View>(R.id.toast_view_group)
        if (existing != null) popupLayer.removeView(existing)
        val toastView = LayoutInflater.from(this).inflate(R.layout.popup_toast, popupLayer, false)
        toastView.findViewById<TextView>(R.id.description)?.text = message
        popupLayer.addView(toastView)
        mainHandler.postDelayed({
            popupLayer.removeView(toastView)
        }, 2000L)
    }

    override fun onCameraOpened(profile: CameraHardwareProfile, previewSize: Size) {
        mainHandler.post {
            try {
                CrashReportStore.recordEvent(this, "Camera2 preview configured: cameraId=${profile.cameraId}, previewSize=$previewSize")
                keyScreenController.bindHardwareProfile(profile)
                applyPreviewAspectRatio()
                refreshOverlayPreferences()
                cameraOpenInFlight = false
                cameraPreviewReady = true
                cancelCameraOpenWatchdog()
                cameraPausingView?.visibility = View.GONE
                logWindowBounds("Camera preview ready")
            } catch (error: Throwable) {
                if (error is ThreadDeath || error is VirtualMachineError) throw error
                cameraOpenInFlight = false
                cameraPreviewReady = false
                cancelCameraOpenWatchdog()
                android.util.Log.e("GalaxyCameraStartup", "Camera-open UI binding failed", error)
                showStartupFailure("Binding the detected camera to the UI", error)
            }
        }
    }

    override fun onCameraError(message: String) {
        postUiSafely("Camera error display") {
            val failedDuringStartup = cameraOpenInFlight || !cameraPreviewReady
            val recordingFailed = isRecordingStarting || isRecording
            if (recordingFailed) {
                isRecordingStarting = false
                isRecording = false
                isRecordingPaused = false
                if (::keyScreenController.isInitialized) keyScreenController.setRecordingUi(false, false)
                if (::modeController.isInitialized) modeController.stopRecordingTimer()
            }
            cameraOpenInFlight = false
            cameraPreviewReady = false
            cancelCameraOpenWatchdog()
            cameraPausingView?.visibility = View.GONE
            CrashReportStore.recordEvent(this, "Camera2 reported ${if (failedDuringStartup) "startup" else "runtime"} error: $message")
            android.util.Log.e("GalaxyCameraStartup", message)

            if (failedDuringStartup) {
                // Camera2 can fail via an error callback instead of an uncaught exception.
                // Persist that failure and return to the same copyable diagnostics screen.
                showStartupFailure(
                    "Camera2 initialization",
                    IllegalStateException(message)
                )
            } else {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onStillCaptured(jpegBytes: ByteArray, nightBrighten: Boolean) {
        val loc = getLastLocationIfPermitted()
        ioExecutor.execute {
            val savedUri = saver.saveJpegBytes(
                jpegBytes = jpegBytes,
                prefs = prefs,
                isFront = isFrontCamera,
                filterPreset = prefs.activeFilter,
                location = loc,
                nightBrighten = nightBrighten,
                bokehStrength = if (currentMode == ShootingMode.PORTRAIT) prefs.bokehStrength else 0
            )
            if (savedUri != null) {
                loadLatestGalleryThumb()
            }
        }
    }

    override fun onRawCaptured(image: Image, characteristics: CameraCharacteristics, result: TotalCaptureResult) {
        saver.saveDngRaw(image, characteristics, result)
    }

    override fun onHistogramUpdated(bins: IntArray) {
        postUiSafely("Histogram update") {
            if (::modeController.isInitialized) modeController.onHistogramBins(bins)
        }
    }

    override fun onFacesDetected(normalizedFaces: List<RectF>) {
        postUiSafely("Face detection update") {
            faceGroupView?.updateNormalizedFaces(normalizedFaces)
            if (::modeController.isInitialized) modeController.onFacesDetected(normalizedFaces)
        }
    }

    override fun onFocusStateChanged(locked: Boolean, success: Boolean) {
        postUiSafely("Focus state update") {
            if (::keyScreenController.isInitialized) {
                keyScreenController.indicatorView.setAeAfLocked(locked)
            }
        }
    }

    override fun onRecordingStarted() {
        postUiSafely("Recording started update") {
            isRecordingStarting = false
            isRecording = true
            isRecordingPaused = false
            soundPlayer.playRecordStart(prefs.shutterSoundEnabled)
            keyScreenController.setRecordingUi(true, false)
            modeController.startRecordingTimer()
        }
    }

    override fun onRecordingStopped(savedUri: Uri?) {
        postUiSafely("Recording completion update") {
            isRecordingStarting = false
            isRecording = false
            isRecordingPaused = false
            if (::keyScreenController.isInitialized) keyScreenController.setRecordingUi(false, false)
            if (::modeController.isInitialized) modeController.stopRecordingTimer()
            if (savedUri != null) {
                latestMediaUri = savedUri
                loadLatestGalleryThumb()
                showToast("Video saved")
            }
        }
    }

    override fun onZoomMapFrame(bitmap: Bitmap) {
        postUiSafely("Zoom map frame update") {
            if (::modeController.isInitialized) modeController.onZoomChanged(currentZoom, bitmap)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val gx = event.values[0]
        val gy = event.values[1]
        val angle = Math.toDegrees(atan2(gx.toDouble(), gy.toDouble())).toFloat()
        guideLineView?.updateRollAngle(angle)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            when (prefs.volumeKeyAction) {
                "0" -> {
                    handleShutterAction()
                    return true
                }
                "1" -> {
                    val delta = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) 0.5f else -0.5f
                    val profile = engine.activeProfile ?: return false
                    currentZoom = (currentZoom + delta).coerceIn(profile.zoomRange.lower, profile.zoomRange.upper)
                    engine.setZoom(currentZoom)
                    keyScreenController.setZoomDisplay(currentZoom)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        if (startupFailed) return
        try {
            accelerometer?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            keyScreenController.refreshQuickSettings()
            refreshOverlayPreferences()
            openActiveCameraIfReady()
        } catch (error: Throwable) {
            if (error is ThreadDeath || error is VirtualMachineError) throw error
            android.util.Log.e("GalaxyCameraStartup", "Resume failed", error)
            showStartupFailure("Resuming the camera screen", error)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
        activeTimer?.cancel()
        if ((isRecording || isRecordingStarting) && ::engine.isInitialized && ::keyScreenController.isInitialized) {
            stopRecording()
        }
        cameraOpenInFlight = false
        cameraPreviewReady = false
        cancelCameraOpenWatchdog()
        cameraPausingView?.visibility = View.GONE
        if (::engine.isInitialized) {
            engine.closeCamera()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelCameraOpenWatchdog()
        if (::engine.isInitialized) {
            engine.stopThread()
        }
        if (::soundPlayer.isInitialized) {
            soundPlayer.release()
        }
        ioExecutor.shutdownNow()
    }
}
