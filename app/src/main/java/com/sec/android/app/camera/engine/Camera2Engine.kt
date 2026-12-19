package com.sec.android.app.camera.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.RectF
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.ColorSpaceTransform
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.RggbChannelVector
import android.hardware.camera2.params.SessionConfiguration
import android.media.Image
import android.media.ImageReader
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Range
import android.util.Rational
import android.util.Size
import android.view.Surface
import android.view.SurfaceHolder
import com.example.CrashReportStore
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.data.FlashMode
import com.sec.android.app.camera.data.ProManualSettings
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.data.VideoFps
import com.sec.android.app.camera.data.VideoResolution
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

interface CameraEngineListener {
    fun onCameraOpened(profile: CameraHardwareProfile, previewSize: Size)
    fun onCameraError(message: String)
    fun onStillCaptured(jpegBytes: ByteArray, nightBrighten: Boolean)
    fun onRawCaptured(image: Image, characteristics: CameraCharacteristics, result: TotalCaptureResult)
    fun onHistogramUpdated(bins: IntArray)
    fun onFacesDetected(normalizedFaces: List<RectF>)
    fun onFocusStateChanged(locked: Boolean, success: Boolean)
    fun onRecordingStarted()
    fun onRecordingStopped(savedUri: Uri?)
    fun onZoomMapFrame(bitmap: Bitmap)
}

class Camera2Engine(
    private val context: Context,
    private val discovery: CameraDiscoveryManager,
    private val saver: MediaStoreSaver,
    private val prefs: CameraPreferences,
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val openGeneration = AtomicInteger(0)
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null
    private val sessionExecutor = Executors.newSingleThreadExecutor()
    private val mainThreadHandler = Handler(Looper.getMainLooper())

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewBuilder: CaptureRequest.Builder? = null
    private var previewSurface: Surface? = null
    private var jpegReader: ImageReader? = null
    private var rawReader: ImageReader? = null
    private var yuvReader: ImageReader? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingPfd: ParcelFileDescriptor? = null
    private var activeVideoUri: Uri? = null
    private var activePreviewSize: Size? = null
    private var activeAspectRatio: Float = 16f / 9f

    var activeCameraId: String = "0"
        private set
    var activeProfile: CameraHardwareProfile? = null
        private set
    private var activeCharacteristics: CameraCharacteristics? = null
    private var activeMode: ShootingMode = ShootingMode.PHOTO
    private var currentZoom: Float = 1.0f
    private var currentFlash: FlashMode = FlashMode.OFF
    private var currentDisplayRotation: Int = 0
    private var aeAfLocked: Boolean = false
    private var proSettings: ProManualSettings = ProManualSettings()
    private var isRecording: Boolean = false
    private var lastRawResult: TotalCaptureResult? = null
    private var lastHistogramTimeMs: Long = 0L

    var listener: CameraEngineListener? = null

    fun startThread() {
        if (backgroundThread == null) {
            backgroundThread = HandlerThread("Camera2EngineThread").apply { start() }
            backgroundHandler = Handler(backgroundThread!!.looper)
        }
    }

    fun stopThread() {
        closeCamera()
        backgroundThread?.quitSafely()
        runCatching { backgroundThread?.join(500) }
        backgroundThread = null
        backgroundHandler = null
        runCatching { sessionExecutor.shutdownNow() }
    }

    @SuppressLint("MissingPermission")
    fun openCamera(
        cameraId: String,
        surfaceHolder: SurfaceHolder,
        targetRatio: Float,
        mode: ShootingMode,
        displayRotation: Int,
        initialZoom: Float = 1.0f,
        previewTargetSize: Size? = null,
    ) {
        CrashReportStore.recordEvent(context, "Camera2 open requested: cameraId=$cameraId mode=$mode targetRatio=$targetRatio")
        val requestId = openGeneration.incrementAndGet()
        startThread()
        val handler = backgroundHandler
        if (handler == null) {
            notifyCameraError("Camera worker thread is unavailable")
            return
        }

        handler.post {
            try {
                if (requestId != openGeneration.get()) return@post
                closeCameraInternal()
                if (requestId != openGeneration.get()) return@post

                var surface = surfaceHolder.surface
                if (!surface.isValid) {
                    notifyCameraError("Camera preview surface is not ready")
                    return@post
                }

                CrashReportStore.recordEvent(context, "Camera2 discovery started for cameraId=$cameraId")
                val profile = discovery.getProfile(cameraId)
                if (profile == null) {
                    notifyCameraError("Camera characteristics unavailable for camera $cameraId")
                    return@post
                }

                CrashReportStore.recordEvent(context, "Camera2 profile ready: cameraId=$cameraId, rear=${!profile.isFront}, maxPhotoMp=${profile.maxMegapixels}")
                activeCameraId = cameraId
                activeProfile = profile
                activeCharacteristics = cameraManager.getCameraCharacteristics(cameraId)
                activeMode = mode
                currentDisplayRotation = displayRotation
                currentZoom = initialZoom.coerceIn(profile.zoomRange.lower, profile.zoomRange.upper)
                currentFlash = prefs.flashMode

                val previewSize = discovery.choosePreviewSize(
                    profile,
                    targetRatio,
                    preferredSize = previewTargetSize
                )
                activePreviewSize = previewSize
                activeAspectRatio = targetRatio

                // Camera2 requires a SurfaceView-backed surface to be fixed to an advertised
                // SurfaceHolder output size before creating the capture session. This call must
                // run on the UI thread that owns the SurfaceView; wait only on the camera worker.
                val sizeApplied = CountDownLatch(1)
                val sizeError = AtomicReference<Throwable?>(null)
                val posted = mainThreadHandler.post {
                    try {
                        surfaceHolder.setFixedSize(previewSize.width, previewSize.height)
                    } catch (error: Throwable) {
                        if (error is ThreadDeath || error is VirtualMachineError) throw error
                        sizeError.set(error)
                    } finally {
                        sizeApplied.countDown()
                    }
                }
                if (!posted || !sizeApplied.await(3, TimeUnit.SECONDS)) {
                    throw IllegalStateException("Timed out setting the Camera2 preview surface size")
                }
                sizeError.get()?.let { throw IllegalStateException("Unable to set the supported preview size", it) }
                surface = surfaceHolder.surface
                if (!surface.isValid) {
                    throw IllegalStateException("Camera preview surface became invalid after setting its output size")
                }
                previewSurface = surface

                val captureSize = discovery.chooseCaptureSize(
                    profile,
                    targetRatio,
                    prefs.photoResolution.targetMegapixels
                )

                // ImageReader creation is device/HAL dependent. Keep it inside this guarded
                // request so an unsupported size cannot terminate Camera2EngineThread.
                setupReaders(profile, captureSize, mode)
                CrashReportStore.recordEvent(context, "ImageReaders created: jpeg=${captureSize.width}x${captureSize.height}, mode=$mode")
                if (requestId != openGeneration.get()) {
                    closeCameraInternal()
                    return@post
                }

                cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        CrashReportStore.recordEvent(context, "CameraDevice.onOpened: cameraId=$cameraId, request=$requestId")
                        if (requestId != openGeneration.get() || !surface.isValid) {
                            camera.close()
                            return
                        }
                        cameraDevice = camera
                        try {
                            createPreviewSession(profile, previewSize, requestId = requestId)
                        } catch (error: Throwable) {
                            rethrowIfFatal(error)
                            runCatching { camera.close() }
                            cameraDevice = null
                            notifyCameraError("Unable to create camera preview: ${error.message}", error)
                        }
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        CrashReportStore.recordEvent(context, "CameraDevice.onDisconnected: cameraId=$cameraId")
                        runCatching { camera.close() }
                        if (requestId == openGeneration.get()) {
                            cameraDevice = null
                            captureSession = null
                            notifyCameraError("Camera disconnected while starting preview")
                        }
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        CrashReportStore.recordEvent(context, "CameraDevice.onError: cameraId=$cameraId error=$error")
                        runCatching { camera.close() }
                        if (requestId == openGeneration.get()) {
                            cameraDevice = null
                            captureSession = null
                            notifyCameraError("Camera HAL returned error $error")
                        }
                    }
                }, handler)
            } catch (error: Throwable) {
                rethrowIfFatal(error)
                android.util.Log.e("GalaxyCameraEngine", "Camera open failed for id=$cameraId request=$requestId", error)
                closeCameraInternal()
                notifyCameraError(
                    error.message?.takeIf { it.isNotBlank() }
                        ?: "Camera could not initialize. Check camera permission and device compatibility.",
                    error
                )
            }
        }
    }

    private fun rethrowIfFatal(error: Throwable) {
        if (error is ThreadDeath || error is VirtualMachineError) throw error
    }

    private fun notifyCameraError(message: String, error: Throwable? = null) {
        CrashReportStore.recordEvent(context, "Camera2 error: $message")
        if (error != null) {
            android.util.Log.e("GalaxyCameraEngine", message, error)
        } else {
            android.util.Log.e("GalaxyCameraEngine", message)
        }
        runCatching { listener?.onCameraError(message) }
            .onFailure { callbackError ->
                android.util.Log.e("GalaxyCameraEngine", "Camera error callback failed", callbackError)
            }
    }

    private fun setupReaders(profile: CameraHardwareProfile, captureSize: Size, mode: ShootingMode) {
        jpegReader?.close()
        rawReader?.close()
        yuvReader?.close()

        jpegReader = ImageReader.newInstance(
            captureSize.width,
            captureSize.height,
            ImageFormat.JPEG,
            3
        ).apply {
            setOnImageAvailableListener({ reader ->
                val image = try {
                    reader.acquireLatestImage()
                } catch (error: Throwable) {
                    rethrowIfFatal(error)
                    notifyCameraError("Could not read the captured photo", error)
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    val buffer = image.planes.firstOrNull()?.buffer
                    if (buffer == null) {
                        notifyCameraError("Camera returned an empty JPEG frame")
                    } else {
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        runCatching { listener?.onStillCaptured(bytes, activeMode == ShootingMode.NIGHT) }
                            .onFailure { error ->
                                android.util.Log.e("GalaxyCameraEngine", "Photo callback failed", error)
                            }
                    }
                } catch (error: Throwable) {
                    rethrowIfFatal(error)
                    notifyCameraError("Failed to process the captured photo", error)
                } finally {
                    runCatching { image.close() }
                }
            }, backgroundHandler)
        }

        if (mode == ShootingMode.PRO && prefs.rawFileEnabled && profile.supportsRaw) {
            val map = activeCharacteristics?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val rawSize = map?.getOutputSizes(ImageFormat.RAW_SENSOR)?.maxByOrNull { it.width * it.height }
            if (rawSize != null) {
                rawReader = ImageReader.newInstance(rawSize.width, rawSize.height, ImageFormat.RAW_SENSOR, 2).apply {
                    setOnImageAvailableListener({ reader ->
                        val image = try {
                            reader.acquireLatestImage()
                        } catch (error: Throwable) {
                            rethrowIfFatal(error)
                            notifyCameraError("Could not read the RAW capture", error)
                            null
                        } ?: return@setOnImageAvailableListener
                        try {
                            val characteristics = activeCharacteristics
                            val result = lastRawResult
                            if (characteristics != null && result != null) {
                                runCatching { listener?.onRawCaptured(image, characteristics, result) }
                                    .onFailure { error ->
                                        android.util.Log.e("GalaxyCameraEngine", "RAW callback failed", error)
                                    }
                            }
                        } finally {
                            runCatching { image.close() }
                        }
                    }, backgroundHandler)
                }
            }
        } else {
            rawReader = null
        }

        if (mode == ShootingMode.PRO || mode == ShootingMode.PRO_VIDEO || mode == ShootingMode.PANORAMA) {
            yuvReader = ImageReader.newInstance(320, 240, ImageFormat.YUV_420_888, 2).apply {
                setOnImageAvailableListener({ reader ->
                    val image = try {
                        reader.acquireLatestImage()
                    } catch (error: Throwable) {
                        rethrowIfFatal(error)
                        notifyCameraError("Could not read the camera analysis frame", error)
                        null
                    } ?: return@setOnImageAvailableListener
                    try {
                        processYuvFrame(image)
                    } catch (error: Throwable) {
                        rethrowIfFatal(error)
                        android.util.Log.e("GalaxyCameraEngine", "YUV analysis frame failed", error)
                    } finally {
                        runCatching { image.close() }
                    }
                }, backgroundHandler)
            }
        } else {
            yuvReader = null
        }
    }

    private fun processYuvFrame(image: Image) {
        val now = System.currentTimeMillis()
        if (now - lastHistogramTimeMs < 90L) return
        lastHistogramTimeMs = now
        val yPlane = image.planes.firstOrNull() ?: return
        val buf = yPlane.buffer
        val bins = IntArray(64)
        val total = buf.remaining()
        val step = (total / 4096).coerceAtLeast(1)
        var i = 0
        while (i < total) {
            val luma = buf.get(i).toInt() and 0xFF
            val bucket = (luma * 63) / 255
            bins[bucket]++
            i += step
        }
        listener?.onHistogramUpdated(bins)
    }

    private fun createPreviewSession(profile: CameraHardwareProfile, previewSize: Size, includeAux: Boolean = true, requestId: Int) {
        val device = cameraDevice ?: return
        val pSurface = previewSurface ?: return
        val surfaces = mutableListOf(pSurface)
        jpegReader?.surface?.let { surfaces.add(it) }
        if (includeAux) {
            rawReader?.surface?.let { surfaces.add(it) }
            yuvReader?.surface?.let { surfaces.add(it) }
        }

        try {
            val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(pSurface)
                if (includeAux) {
                    yuvReader?.surface?.let { addTarget(it) }
                }
            }
            previewBuilder = builder
            applyCommonParameters(builder, profile)

            val callback = object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    val activeDevice = cameraDevice
                    if (requestId != openGeneration.get() || activeDevice !== device || !pSurface.isValid) {
                        runCatching { session.close() }
                        return
                    }
                    captureSession = session
                    CrashReportStore.recordEvent(context, "CameraCaptureSession configured for cameraId=$activeCameraId")
                    if (!updateRepeatingRequest()) {
                        runCatching { session.close() }
                        captureSession = null
                        return
                    }
                    if (requestId == openGeneration.get()) {
                        runCatching { listener?.onCameraOpened(profile, previewSize) }
                            .onFailure { callbackError ->
                                android.util.Log.e("GalaxyCameraEngine", "Camera-open callback failed", callbackError)
                                notifyCameraError("Camera preview started, but UI initialization failed", callbackError)
                            }
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    CrashReportStore.recordEvent(context, "CameraCaptureSession.onConfigureFailed cameraId=$activeCameraId includeAux=$includeAux")
                    runCatching { session.close() }
                    if (requestId != openGeneration.get()) return
                    if (includeAux && (rawReader != null || yuvReader != null)) {
                        runCatching { rawReader?.close() }; rawReader = null
                        runCatching { yuvReader?.close() }; yuvReader = null
                        createPreviewSession(profile, previewSize, includeAux = false, requestId = requestId)
                    } else {
                        notifyCameraError("Preview session configuration failed on camera $activeCameraId")
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val configs = surfaces.map { OutputConfiguration(it) }
                val sessionConfig = SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    configs,
                    sessionExecutor,
                    callback
                )
                device.createCaptureSession(sessionConfig)
            } else {
                @Suppress("DEPRECATION")
                device.createCaptureSession(surfaces, callback, backgroundHandler)
            }
        } catch (error: Throwable) {
            rethrowIfFatal(error)
            notifyCameraError(error.message ?: "Failed to create capture session", error)
        }
    }

    private fun applyCommonParameters(builder: CaptureRequest.Builder, profile: CameraHardwareProfile) {
        builder.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
        applyZoomToBuilder(builder, profile, currentZoom)

        if (activeMode == ShootingMode.PRO || activeMode == ShootingMode.PRO_VIDEO) {
            applyProToBuilder(builder, profile)
        } else {
            builder.set(CaptureRequest.CONTROL_AF_MODE,
                if (activeMode.isVideoMode) CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                else CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
            applyFlashToPreviewBuilder(builder, profile)
            val aeSteps = proSettings.evStep.coerceIn(profile.aeCompensationRange.lower, profile.aeCompensationRange.upper)
            builder.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, aeSteps)
            builder.set(CaptureRequest.CONTROL_AE_LOCK, aeAfLocked)
            builder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
        }

        if (profile.supportsFaceDetect) {
            builder.set(CaptureRequest.STATISTICS_FACE_DETECT_MODE, CaptureRequest.STATISTICS_FACE_DETECT_MODE_SIMPLE)
        }
        if (profile.supportsOis) {
            builder.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON)
        }
        if (activeMode.isVideoMode && prefs.videoStabilizationEnabled && profile.supportsVideoStabilization) {
            builder.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)
        }
    }

    private fun applyFlashToPreviewBuilder(builder: CaptureRequest.Builder, profile: CameraHardwareProfile) {
        if (!profile.hasFlash || profile.isFront) {
            builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            return
        }
        if (activeMode.isVideoMode && currentFlash == FlashMode.ON) {
            builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
        } else {
            builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            val aeMode = when (currentFlash) {
                FlashMode.ON -> CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
                FlashMode.AUTO -> CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH
                FlashMode.OFF -> CaptureRequest.CONTROL_AE_MODE_ON
            }
            builder.set(CaptureRequest.CONTROL_AE_MODE, aeMode)
        }
    }

    private fun applyProToBuilder(builder: CaptureRequest.Builder, profile: CameraHardwareProfile) {
        val manualExposure = proSettings.iso != null || proSettings.shutterSpeedNs != null
        if (manualExposure && profile.supportsManualExposure) {
            builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            val iso = (proSettings.iso ?: 200).coerceIn(profile.isoRange?.lower ?: 100, profile.isoRange?.upper ?: 3200)
            val expNs = (proSettings.shutterSpeedNs ?: 16_666_666L).coerceIn(
                profile.exposureTimeRangeNs?.lower ?: 100_000L,
                profile.exposureTimeRangeNs?.upper ?: 1_000_000_000L
            )
            builder.set(CaptureRequest.SENSOR_SENSITIVITY, iso)
            builder.set(CaptureRequest.SENSOR_EXPOSURE_TIME, expNs)
        } else {
            builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            val aeSteps = proSettings.evStep.coerceIn(profile.aeCompensationRange.lower, profile.aeCompensationRange.upper)
            builder.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, aeSteps)
        }

        val focusDist = proSettings.focusDistance
        if (focusDist != null && profile.supportsManualFocus) {
            builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            builder.set(CaptureRequest.LENS_FOCUS_DISTANCE, focusDist.coerceIn(0f, profile.minFocusDistance))
        } else {
            builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        }

        val kelvin = proSettings.wbKelvin
        if (kelvin != null) {
            builder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF)
            builder.set(CaptureRequest.COLOR_CORRECTION_MODE, CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX)
            builder.set(CaptureRequest.COLOR_CORRECTION_GAINS, kelvinToRggb(kelvin, proSettings.tint))
            builder.set(
                CaptureRequest.COLOR_CORRECTION_TRANSFORM,
                ColorSpaceTransform(
                    arrayOf(
                        Rational(1, 1), Rational(0, 1), Rational(0, 1),
                        Rational(0, 1), Rational(1, 1), Rational(0, 1),
                        Rational(0, 1), Rational(0, 1), Rational(1, 1)
                    )
                )
            )
        } else {
            builder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
        }
    }

    private fun kelvinToRggb(kelvin: Int, tint: Int): RggbChannelVector {
        val temp = kelvin.coerceIn(2300, 10000) / 100f
        val r = if (temp <= 66f) 255f else 329.69873f * (temp - 60f).pow(-0.13320476f)
        val g = if (temp <= 66f) 99.4708f * kotlin.math.ln(temp) - 161.11957f
        else 288.12216f * (temp - 60f).pow(-0.07551485f)
        val b = when {
            temp >= 66f -> 255f
            temp <= 19f -> 0f
            else -> 138.51773f * kotlin.math.ln(temp - 10f) - 305.0448f
        }
        val tintFactor = 1f + (tint * 0.025f)
        val redGain = (r.coerceIn(30f, 255f) / 128f).coerceIn(0.8f, 3.2f)
        val greenGain = (1.0f / tintFactor).coerceIn(0.75f, 1.4f)
        val blueGain = (b.coerceIn(30f, 255f) / 128f).coerceIn(0.8f, 3.2f)
        return RggbChannelVector(redGain, greenGain, greenGain, blueGain)
    }

    private fun applyZoomToBuilder(builder: CaptureRequest.Builder, profile: CameraHardwareProfile, zoom: Float) {
        val clamped = zoom.coerceIn(profile.zoomRange.lower, profile.zoomRange.upper)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && profile.supportsZoomRatioControl) {
            builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, clamped)
        } else {
            val activeArray = activeCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return
            val cropW = (activeArray.width() / clamped.coerceAtLeast(1f)).roundToInt()
            val cropH = (activeArray.height() / clamped.coerceAtLeast(1f)).roundToInt()
            val xOff = (activeArray.width() - cropW) / 2
            val yOff = (activeArray.height() - cropH) / 2
            builder.set(CaptureRequest.SCALER_CROP_REGION, Rect(xOff, yOff, xOff + cropW, yOff + cropH))
        }
    }

    private fun updateRepeatingRequest(): Boolean {
        val session = captureSession ?: return false
        val builder = previewBuilder ?: return false
        val profile = activeProfile ?: return false
        return try {
            applyCommonParameters(builder, profile)
            session.setRepeatingRequest(builder.build(), repeatingCallback, backgroundHandler)
            true
        } catch (error: Throwable) {
            rethrowIfFatal(error)
            notifyCameraError(
                error.message?.takeIf { it.isNotBlank() }
                    ?: "Camera preview request was rejected by the device",
                error
            )
            false
        }
    }

    private val repeatingCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult
        ) {
            try {
                val faces = result.get(CaptureResult.STATISTICS_FACES)
                val sensorRect = activeCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
                if (faces != null && sensorRect != null && sensorRect.width() > 0 && sensorRect.height() > 0) {
                    val mapped = faces.map { face ->
                        val bounds = face.bounds
                        RectF(
                            bounds.left.toFloat() / sensorRect.width(),
                            bounds.top.toFloat() / sensorRect.height(),
                            bounds.right.toFloat() / sensorRect.width(),
                            bounds.bottom.toFloat() / sensorRect.height()
                        )
                    }
                    runCatching { listener?.onFacesDetected(mapped) }
                        .onFailure { error ->
                            android.util.Log.e("GalaxyCameraEngine", "Face detection callback failed", error)
                        }
                }
            } catch (error: Throwable) {
                rethrowIfFatal(error)
                android.util.Log.e("GalaxyCameraEngine", "Capture result processing failed", error)
            }
        }
    }

    fun setZoom(zoomRatio: Float) {
        val profile = activeProfile ?: return
        currentZoom = zoomRatio.coerceIn(profile.zoomRange.lower, profile.zoomRange.upper)
        backgroundHandler?.post { updateRepeatingRequest() }
    }

    fun setFlashMode(mode: FlashMode) {
        currentFlash = mode
        backgroundHandler?.post { updateRepeatingRequest() }
    }

    fun setEvStep(step: Int) {
        proSettings = proSettings.copy(evStep = step)
        backgroundHandler?.post { updateRepeatingRequest() }
    }

    fun setAeAfLocked(locked: Boolean) {
        aeAfLocked = locked
        backgroundHandler?.post { updateRepeatingRequest() }
    }

    fun updateProSettings(settings: ProManualSettings) {
        proSettings = settings
        backgroundHandler?.post { updateRepeatingRequest() }
    }

    fun triggerTapToFocus(normX: Float, normY: Float) {
        val session = captureSession ?: return
        val builder = previewBuilder ?: return
        val sensorRect = activeCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return
        val profile = activeProfile ?: return

        backgroundHandler?.post {
            val cx = (normX.coerceIn(0f, 1f) * sensorRect.width()).roundToInt()
            val cy = (normY.coerceIn(0f, 1f) * sensorRect.height()).roundToInt()
            val half = (minOf(sensorRect.width(), sensorRect.height()) * 0.08f).roundToInt()
            val meterRect = MeteringRectangle(
                (cx - half).coerceIn(0, sensorRect.width() - 1),
                (cy - half).coerceIn(0, sensorRect.height() - 1),
                (half * 2).coerceAtLeast(10),
                (half * 2).coerceAtLeast(10),
                MeteringRectangle.METERING_WEIGHT_MAX - 1
            )
            builder.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(meterRect))
            builder.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(meterRect))
            builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START)
            runCatching {
                session.capture(builder.build(), object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        s: CameraCaptureSession,
                        r: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        val afState = result.get(CaptureResult.CONTROL_AF_STATE)
                        val focused = afState == CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED ||
                            afState == CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED
                        listener?.onFocusStateChanged(aeAfLocked, focused)
                        builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE)
                        if (!aeAfLocked) {
                            builder.set(
                                CaptureRequest.CONTROL_AF_MODE,
                                if (activeMode.isVideoMode) CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
                                else CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                            )
                        }
                        applyCommonParameters(builder, profile)
                        updateRepeatingRequest()
                    }
                }, backgroundHandler)
            }
        }
    }

    fun captureStill() {
        val device = cameraDevice ?: return
        val session = captureSession ?: return
        val profile = activeProfile ?: return
        val jSurface = jpegReader?.surface ?: return

        backgroundHandler?.post {
            try {
                val capBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                    addTarget(jSurface)
                    rawReader?.surface?.let { addTarget(it) }
                    applyCommonParameters(this, profile)
                    set(CaptureRequest.JPEG_ORIENTATION, computeJpegOrientation(profile))
                    set(CaptureRequest.JPEG_QUALITY, 95.toByte())
                    if (currentFlash == FlashMode.ON && profile.hasFlash && !profile.isFront) {
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH)
                    }
                }
                session.capture(capBuilder.build(), object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        s: CameraCaptureSession,
                        r: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        lastRawResult = result
                    }
                }, backgroundHandler)
            } catch (e: Exception) {
                listener?.onCameraError(e.message ?: "Capture failed")
            }
        }
    }

    fun startVideoRecording(
        resolution: VideoResolution,
        fps: VideoFps,
        hasAudioPermission: Boolean,
        speedMultiplier: Int = 1,
        slowMotion: Boolean = false,
        targetRatio: Float = 16f / 9f
    ) {
        val device = cameraDevice ?: return
        val pSurface = previewSurface ?: return
        val profile = activeProfile ?: return

        backgroundHandler?.post {
            try {
                closeRecordingResources()
                val requestedSize = Size(resolution.width, resolution.height)
                val chosenSize = CameraStreamSizeSelector.chooseVideoSize(
                    profile.videoSizes,
                    requestedSize,
                    targetRatio
                ) ?: run {
                    val available = profile.videoSizes.take(8)
                        .joinToString { "${it.width}x${it.height}" }
                        .ifBlank { "none reported by Camera2" }
                    listener?.onCameraError(
                        "${resolution.shortLabel} output (${requestedSize.width}x${requestedSize.height}) " +
                            "is not supported by this camera. Available outputs: $available"
                    )
                    CrashReportStore.recordEvent(
                        context,
                        "Video size rejected: requested=$requestedSize cameraId=$activeCameraId available=$available"
                    )
                    return@post
                }
                CrashReportStore.recordEvent(
                    context,
                    "MediaRecorder output selected: ${chosenSize.width}x${chosenSize.height} " +
                        "requested=${requestedSize.width}x${requestedSize.height} cameraId=$activeCameraId"
                )
                val outUri = saver.createVideoOutputUri(if (slowMotion) "SLOWMO" else "VID") ?: run {
                    listener?.onCameraError("Unable to create MediaStore video entry")
                    return@post
                }
                activeVideoUri = outUri
                val pfd = context.contentResolver.openFileDescriptor(outUri, "w") ?: return@post
                recordingPfd = pfd

                val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
                else @Suppress("DEPRECATION") MediaRecorder()

                if (hasAudioPermission && !slowMotion && speedMultiplier == 1) {
                    mr.setAudioSource(MediaRecorder.AudioSource.CAMCORDER)
                }
                mr.setVideoSource(MediaRecorder.VideoSource.SURFACE)
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setOutputFile(pfd.fileDescriptor)
                mr.setVideoEncodingBitRate(computeBitrate(chosenSize, fps))
                mr.setVideoFrameRate(fps.fps.coerceAtMost(60))
                mr.setVideoSize(chosenSize.width, chosenSize.height)
                val codec = if (prefs.hevcEnabled) MediaRecorder.VideoEncoder.HEVC else MediaRecorder.VideoEncoder.H264
                mr.setVideoEncoder(codec)
                if (hasAudioPermission && !slowMotion && speedMultiplier == 1) {
                    mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    mr.setAudioEncodingBitRate(128_000)
                    mr.setAudioSamplingRate(48_000)
                }
                mr.setOrientationHint(computeJpegOrientation(profile))
                mr.prepare()
                mediaRecorder = mr

                val recSurface = mr.surface
                val surfaces = mutableListOf(pSurface, recSurface)
                jpegReader?.surface?.let { surfaces.add(it) }

                val recBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                    addTarget(pSurface)
                    addTarget(recSurface)
                    applyCommonParameters(this, profile)
                    findBestFpsRange(profile, fps.fps)?.let {
                        set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it)
                    }
                }
                previewBuilder = recBuilder

                val cb = object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(recBuilder.build(), repeatingCallback, backgroundHandler)
                            mr.start()
                            isRecording = true
                            listener?.onRecordingStarted()
                        }.onFailure {
                            stopVideoRecording()
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        closeRecordingResources()
                        listener?.onCameraError("Video session configuration failed")
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val configs = surfaces.map { OutputConfiguration(it) }
                    device.createCaptureSession(
                        SessionConfiguration(SessionConfiguration.SESSION_REGULAR, configs, sessionExecutor, cb)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    device.createCaptureSession(surfaces, cb, backgroundHandler)
                }
            } catch (e: Exception) {
                closeRecordingResources()
                listener?.onCameraError(e.message ?: "Failed to start recording")
            }
        }
    }

    fun pauseVideoRecording() {
        if (!isRecording) return
        runCatching { mediaRecorder?.pause() }
    }

    fun resumeVideoRecording() {
        if (!isRecording) return
        runCatching { mediaRecorder?.resume() }
    }

    fun stopVideoRecording() {
        backgroundHandler?.post {
            val saved = activeVideoUri
            val wasRecording = isRecording
            isRecording = false
            if (wasRecording) {
                runCatching { mediaRecorder?.stop() }
            }
            closeRecordingResources()
            if (saved != null) {
                saver.finalizeVideoUri(saved)
            }
            listener?.onRecordingStopped(saved)
            val profile = activeProfile
            val surface = previewSurface
            if (profile != null && surface != null && cameraDevice != null) {
                createPreviewSession(
                    profile,
                    activePreviewSize ?: discovery.choosePreviewSize(profile, activeAspectRatio),
                    requestId = openGeneration.get()
                )
            }
        }
    }

    private fun closeRecordingResources() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { recordingPfd?.close() }
        recordingPfd = null
        activeVideoUri = null
    }

    private fun computeBitrate(size: Size, fps: VideoFps): Int {
        val base = when {
            size.width >= 3840 -> 45_000_000
            size.width >= 1920 -> 17_000_000
            else -> 8_000_000
        }
        return if (fps.fps >= 60) (base * 1.4f).toInt() else base
    }

    private fun findBestFpsRange(profile: CameraHardwareProfile, desiredFps: Int): Range<Int>? {
        return profile.supportedFpsRanges.firstOrNull {
            it.upper == desiredFps && it.lower <= desiredFps
        } ?: profile.supportedFpsRanges.minByOrNull { abs(it.upper - desiredFps) }
    }

    private fun computeJpegOrientation(profile: CameraHardwareProfile): Int {
        val deviceDegrees = when (currentDisplayRotation) {
            Surface.ROTATION_0 -> 0
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return if (profile.isFront) {
            (profile.sensorOrientation + deviceDegrees) % 360
        } else {
            (profile.sensorOrientation - deviceDegrees + 360) % 360
        }
    }

    fun closeCamera() {
        openGeneration.incrementAndGet()
        val handler = backgroundHandler
        if (handler != null) {
            handler.post { closeCameraInternal() }
        } else {
            closeCameraInternal()
        }
    }

    /**
     * Camera state transitions are serialized on Camera2EngineThread. Do not block this thread
     * on a semaphore held until an asynchronous CameraDevice callback: that callback is also
     * dispatched on this thread and would be unable to release the semaphore.
     */
    private fun closeCameraInternal() {
        if (isRecording) {
            runCatching { mediaRecorder?.stop() }
            isRecording = false
        }
        closeRecordingResources()
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { jpegReader?.close() }; jpegReader = null
        runCatching { rawReader?.close() }; rawReader = null
        runCatching { yuvReader?.close() }; yuvReader = null
        activeCharacteristics = null
        activeProfile = null
        previewSurface = null
    }
}
