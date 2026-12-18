package com.sec.android.app.camera.engine

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.media.MediaRecorder
import android.os.Build
import android.util.Range
import android.util.Size
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.DiscoveredLens
import com.sec.android.app.camera.data.LensRole
import kotlin.math.abs

class CameraDiscoveryManager(context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val profileCache = mutableMapOf<String, CameraHardwareProfile>()

    fun findDefaultBackCameraId(): String? = findCameraByFacing(CameraCharacteristics.LENS_FACING_BACK)

    fun findDefaultFrontCameraId(): String? = findCameraByFacing(CameraCharacteristics.LENS_FACING_FRONT)

    private fun findCameraByFacing(targetFacing: Int): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == targetFacing
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getAvailableCameraIds(): List<String> {
        return try {
            cameraManager.cameraIdList.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getProfile(cameraId: String): CameraHardwareProfile? {
        profileCache[cameraId]?.let { return it }
        return try {
            val chars = cameraManager.getCameraCharacteristics(cameraId)
            val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
            val isFront = facing == CameraCharacteristics.LENS_FACING_FRONT
            val orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

            val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) ?: Range(1.0f, 8.0f)
            } else {
                val maxDigital = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4.0f)
                    .coerceAtLeast(1.0f)
                Range(1.0f, maxDigital)
            }

            val supportsZoomRatio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) != null

            val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
            val supportsManualSensor = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
            val supportsRaw = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)

            val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val minFocusDist = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val aeRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE) ?: Range(-20, 20)
            val aeStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.1f

            val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: IntArray(0)
            val supportsOis = oisModes.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON)
            val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES) ?: IntArray(0)
            val supportsEis = eisModes.contains(CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)

            val faceModes = chars.get(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES) ?: IntArray(0)
            val maxFaces = chars.get(CameraCharacteristics.STATISTICS_INFO_MAX_FACE_COUNT) ?: 0
            val supportsFaceDetect = maxFaces > 0 && faceModes.any { it != CameraMetadata.STATISTICS_FACE_DETECT_MODE_OFF }

            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val jpegSizes = map?.getOutputSizes(ImageFormat.JPEG)
                ?.sortedByDescending { it.width * it.height }
                ?: listOf(Size(1920, 1080))
            val videoSizes = map?.getOutputSizes(MediaRecorder::class.java)
                ?.sortedByDescending { it.width * it.height }
                ?: listOf(Size(1920, 1080))
            val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.toList()
                ?: listOf(Range(30, 30))

            val highSpeed = mutableMapOf<Size, List<Range<Int>>>()
            if (map != null) {
                for (hsSize in map.highSpeedVideoSizes.orEmpty()) {
                    highSpeed[hsSize] = map.getHighSpeedVideoFpsRangesFor(hsSize)?.toList().orEmpty()
                }
            }

            val topPx = jpegSizes.firstOrNull()?.let { (it.width.toLong() * it.height.toLong()) / 1_000_000L } ?: 12L
            val discoveredLenses = if (!isFront) {
                discoverRearLenses(cameraId, chars, zoomRange)
            } else {
                listOf(
                    DiscoveredLens(
                        cameraId = cameraId,
                        physicalId = null,
                        role = LensRole.WIDE,
                        zoomRatio = 1.0f,
                        focalLengthMm = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 3.0f,
                        label = "1x"
                    )
                )
            }

            val concurrentMultiCam = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    cameraManager.concurrentCameraIds.any { set -> set.size >= 2 }
                } catch (_: Exception) {
                    false
                }
            } else false

            CameraHardwareProfile(
                cameraId = cameraId,
                isFront = isFront,
                sensorOrientation = orientation,
                hasFlash = hasFlash,
                zoomRange = zoomRange,
                supportsZoomRatioControl = supportsZoomRatio,
                isoRange = isoRange,
                exposureTimeRangeNs = exposureRange,
                minFocusDistance = minFocusDist,
                supportsManualFocus = minFocusDist > 0f,
                supportsManualExposure = supportsManualSensor && isoRange != null && exposureRange != null,
                aeCompensationRange = aeRange,
                aeCompensationStep = aeStep,
                supportsRaw = supportsRaw,
                supportsOis = supportsOis,
                supportsVideoStabilization = supportsEis,
                supportsFaceDetect = supportsFaceDetect,
                maxFaceCount = maxFaces,
                jpegSizes = jpegSizes,
                videoSizes = videoSizes,
                supportedFpsRanges = fpsRanges,
                highSpeedSizes = highSpeed,
                maxMegapixels = topPx.toInt().coerceAtLeast(1),
                discoveredRearLenses = discoveredLenses,
                supportsConcurrentMultiCamera = concurrentMultiCam,
            ).also {
                profileCache[cameraId] = it
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun discoverRearLenses(
        logicalId: String,
        logicalChars: CameraCharacteristics,
        zoomRange: Range<Float>
    ): List<DiscoveredLens> {
        val lenses = mutableListOf<DiscoveredLens>()
        val mainFocal = logicalChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 5.0f

        // Always detect ultra-wide if logical zoom range goes below 0.9f or separate physical camera has shorter focal
        val minZoom = zoomRange.lower
        val maxZoom = zoomRange.upper

        if (minZoom <= 0.8f) {
            lenses.add(
                DiscoveredLens(
                    cameraId = logicalId,
                    physicalId = null,
                    role = LensRole.ULTRA_WIDE,
                    zoomRatio = minZoom.coerceIn(0.5f, 0.7f),
                    focalLengthMm = mainFocal * 0.6f,
                    label = "0.6"
                )
            )
        } else {
            // Check standalone back cameras if logical zoom didn't expose ultra-wide
            val uwCandidate = findSeparateBackCamera(logicalId) { focal -> focal < mainFocal * 0.75f }
            if (uwCandidate != null) {
                lenses.add(
                    DiscoveredLens(
                        cameraId = uwCandidate.first,
                        physicalId = null,
                        role = LensRole.ULTRA_WIDE,
                        zoomRatio = 1.0f,
                        focalLengthMm = uwCandidate.second,
                        label = "0.6"
                    )
                )
            }
        }

        // Main 1x wide lens
        lenses.add(
            DiscoveredLens(
                cameraId = logicalId,
                physicalId = null,
                role = LensRole.WIDE,
                zoomRatio = 1.0f,
                focalLengthMm = mainFocal,
                label = "1"
            )
        )

        // 2x optical/sensor crop if zoom range reaches 2x
        if (maxZoom >= 2.0f) {
            lenses.add(
                DiscoveredLens(
                    cameraId = logicalId,
                    physicalId = null,
                    role = LensRole.TELE_2X,
                    zoomRatio = 2.0f,
                    focalLengthMm = mainFocal * 2.0f,
                    label = "2"
                )
            )
        }

        if (maxZoom >= 3.0f) {
            lenses.add(
                DiscoveredLens(
                    cameraId = logicalId,
                    physicalId = null,
                    role = LensRole.TELE_3X,
                    zoomRatio = 3.0f,
                    focalLengthMm = mainFocal * 3.0f,
                    label = "3"
                )
            )
        }

        if (maxZoom >= 5.0f) {
            lenses.add(
                DiscoveredLens(
                    cameraId = logicalId,
                    physicalId = null,
                    role = LensRole.TELE_5X,
                    zoomRatio = 5.0f,
                    focalLengthMm = mainFocal * 5.0f,
                    label = "5"
                )
            )
        } else {
            val teleCandidate = findSeparateBackCamera(logicalId) { focal -> focal > mainFocal * 2.2f }
            if (teleCandidate != null && lenses.none { it.role == LensRole.TELE_3X }) {
                lenses.add(
                    DiscoveredLens(
                        cameraId = teleCandidate.first,
                        physicalId = null,
                        role = LensRole.TELE_3X,
                        zoomRatio = 1.0f,
                        focalLengthMm = teleCandidate.second,
                        label = "3"
                    )
                )
            }
        }

        if (maxZoom >= 10.0f) {
            lenses.add(
                DiscoveredLens(
                    cameraId = logicalId,
                    physicalId = null,
                    role = LensRole.TELE_10X,
                    zoomRatio = 10.0f,
                    focalLengthMm = mainFocal * 10.0f,
                    label = "10"
                )
            )
        }

        return lenses.distinctBy { "${it.cameraId}_${it.role}" }.sortedBy { it.role.defaultZoomRatio }
    }

    private fun findSeparateBackCamera(
        excludeId: String,
        focalPredicate: (Float) -> Boolean
    ): Pair<String, Float>? {
        return try {
            for (id in cameraManager.cameraIdList) {
                if (id == excludeId) continue
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) continue
                val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: continue
                if (focalPredicate(focal)) {
                    return id to focal
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun choosePreviewSize(profile: CameraHardwareProfile, targetRatio: Float, maxWidth: Int = 1920): Size {
        val candidates = profile.jpegSizes.filter { it.width <= maxWidth && it.height <= maxWidth }
            .ifEmpty { profile.jpegSizes }
        return candidates.minByOrNull { size ->
            val ratio = size.width.toFloat() / size.height.toFloat().coerceAtLeast(1f)
            abs(ratio - targetRatio) + abs(size.width - 1440) * 0.00005f
        } ?: Size(1440, 1080)
    }

    fun chooseCaptureSize(
        profile: CameraHardwareProfile,
        targetRatio: Float,
        targetMegapixels: Int = 12
    ): Size {
        val desiredPx = targetMegapixels.toLong() * 1_000_000L
        return profile.jpegSizes.minByOrNull { size ->
            val ratio = size.width.toFloat() / size.height.toFloat().coerceAtLeast(1f)
            val ratioPenalty = abs(ratio - targetRatio) * 100f
            val px = size.width.toLong() * size.height.toLong()
            val pxPenalty = abs(px - desiredPx) / 1_000_000f
            ratioPenalty + pxPenalty
        } ?: profile.jpegSizes.firstOrNull() ?: Size(1920, 1080)
    }
}
