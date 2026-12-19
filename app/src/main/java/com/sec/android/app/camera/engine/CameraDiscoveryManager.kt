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
import android.view.SurfaceHolder
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.DiscoveredLens
import com.sec.android.app.camera.data.LensRole
import kotlin.math.abs

internal object CameraStreamSizeSelector {
    fun supportsFps(ranges: List<Range<Int>>, fps: Int): Boolean {
        return fps > 0 && ranges.any { fps >= it.lower && fps <= it.upper }
    }

    fun choosePreviewSize(sizes: List<Size>, targetRatio: Float, maxWidth: Int = 1920): Size? {
        if (sizes.isEmpty() || targetRatio <= 0f) return null
        val candidates = sizes.filter { it.width <= maxWidth && it.height <= maxWidth }.ifEmpty { sizes }
        return candidates.minByOrNull { size ->
            val ratio = size.width.toFloat() / size.height.toFloat().coerceAtLeast(1f)
            abs(ratio - targetRatio) + abs(size.width - 1440) * 0.00005f
        }
    }

    fun chooseVideoSize(sizes: List<Size>, target: Size, targetRatio: Float): Size? {
        if (sizes.isEmpty() || targetRatio <= 0f) return null
        val adequate = sizes.filter { it.width >= target.width && it.height >= target.height }
        val candidates = adequate.ifEmpty { sizes }
        val targetArea = (target.width.toLong() * target.height.toLong()).coerceAtLeast(1L).toFloat()
        return candidates.minByOrNull { size ->
            val ratio = size.width.toFloat() / size.height.toFloat().coerceAtLeast(1f)
            val area = (size.width.toLong() * size.height.toLong()).toFloat()
            abs(ratio - targetRatio) * 100f + abs(area - targetArea) / targetArea
        }
    }
}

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
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) ?: Range(1.0f, 1.0f)
            } else {
                val maxDigital = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1.0f)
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
            val aeRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE) ?: Range(0, 0)
            val aeStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0f

            val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: IntArray(0)
            val supportsOis = oisModes.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON)
            val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES) ?: IntArray(0)
            val supportsEis = eisModes.contains(CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)

            val faceModes = chars.get(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES) ?: IntArray(0)
            val maxFaces = chars.get(CameraCharacteristics.STATISTICS_INFO_MAX_FACE_COUNT) ?: 0
            val supportsFaceDetect = maxFaces > 0 && faceModes.any { it != CameraMetadata.STATISTICS_FACE_DETECT_MODE_OFF }

            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return null
            // The preview target is a SurfaceHolder-backed SurfaceView, not a JPEG ImageReader.
            val previewSizes = map.getOutputSizes(SurfaceHolder::class.java)
                ?.sortedByDescending { it.width.toLong() * it.height.toLong() }
                .orEmpty()
            val jpegSizes = map.getOutputSizes(ImageFormat.JPEG)
                ?.sortedByDescending { it.width.toLong() * it.height.toLong() }
                .orEmpty()
            val videoSizes = map.getOutputSizes(MediaRecorder::class.java)
                ?.sortedByDescending { it.width.toLong() * it.height.toLong() }
                .orEmpty()
            val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?.toList()
                .orEmpty()
            if (previewSizes.isEmpty() || jpegSizes.isEmpty()) return null

            val highSpeed = mutableMapOf<Size, List<Range<Int>>>()
            if (map != null) {
                for (hsSize in map.highSpeedVideoSizes.orEmpty()) {
                    highSpeed[hsSize] = map.getHighSpeedVideoFpsRangesFor(hsSize)?.toList().orEmpty()
                }
            }

            val topPx = jpegSizes.firstOrNull()?.let { (it.width.toLong() * it.height.toLong()) / 1_000_000L } ?: 1L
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
                previewSizes = previewSizes,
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
        // Compare public rear camera IDs to the primary rear camera's real focal length.
        // Digital zoom steps are intentionally not represented as optical lens buttons.
        val primaryId = findDefaultBackCameraId() ?: logicalId
        val primaryChars = if (primaryId == logicalId) logicalChars else runCatching {
            cameraManager.getCameraCharacteristics(primaryId)
        }.getOrNull() ?: logicalChars
        val primaryFocal = primaryChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.firstOrNull() ?: 0f
        val lenses = mutableListOf<DiscoveredLens>()

        lenses.add(
            DiscoveredLens(
                cameraId = primaryId,
                physicalId = null,
                role = LensRole.WIDE,
                zoomRatio = 1.0f,
                focalLengthMm = primaryFocal,
                label = "1",
                cameraZoomRatio = 1.0f
            )
        )

        if (primaryFocal > 0f) {
            for (id in cameraManager.cameraIdList) {
                if (id == primaryId) continue
                val chars = runCatching { cameraManager.getCameraCharacteristics(id) }.getOrNull() ?: continue
                if (chars.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) continue
                val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
                    ?: continue
                if (focal <= 0f) continue
                val equivalentRatio = focal / primaryFocal
                val role = when {
                    equivalentRatio < 0.85f -> LensRole.ULTRA_WIDE
                    equivalentRatio >= 7f -> LensRole.TELE_10X
                    equivalentRatio >= 4f -> LensRole.TELE_5X
                    equivalentRatio >= 2.5f -> LensRole.TELE_3X
                    equivalentRatio >= 1.35f -> LensRole.TELE_2X
                    else -> continue
                }
                val label = if (kotlin.math.abs(equivalentRatio - equivalentRatio.toInt()) < 0.05f) {
                    equivalentRatio.toInt().toString()
                } else {
                    String.format(java.util.Locale.US, "%.1f", equivalentRatio)
                }
                lenses.add(
                    DiscoveredLens(
                        cameraId = id,
                        physicalId = null,
                        role = role,
                        // A separate public camera starts at its own native 1x.
                        zoomRatio = equivalentRatio,
                        focalLengthMm = focal,
                        label = label,
                        cameraZoomRatio = 1.0f
                    )
                )
            }
        }

        // A logical camera may explicitly advertise zoom below 1x. That ratio is a real
        // HAL-supported field-of-view mode, unlike the hard-coded 0.6x fallback used before.
        if (logicalId == primaryId && zoomRange.lower < 0.95f) {
            val label = String.format(java.util.Locale.US, "%.1f", zoomRange.lower)
            lenses.add(
                DiscoveredLens(
                    cameraId = logicalId,
                    physicalId = null,
                    role = LensRole.ULTRA_WIDE,
                    zoomRatio = zoomRange.lower,
                    focalLengthMm = if (primaryFocal > 0f) primaryFocal * zoomRange.lower else 0f,
                    label = label,
                    cameraZoomRatio = zoomRange.lower
                )
            )
        }

        return lenses.distinctBy { "${it.cameraId}_${it.role}" }.sortedBy { it.zoomRatio }
    }

    fun choosePreviewSize(profile: CameraHardwareProfile, targetRatio: Float, maxWidth: Int = 1920): Size {
        return CameraStreamSizeSelector.choosePreviewSize(profile.previewSizes, targetRatio, maxWidth)
            ?: profile.previewSizes.first()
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
