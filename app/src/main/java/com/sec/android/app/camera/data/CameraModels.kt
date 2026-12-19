package com.sec.android.app.camera.data

import android.util.Range
import android.util.Size

enum class ShootingMode(
    val id: String,
    val titleResName: String,
    val isVideoMode: Boolean = false,
    val isDefaultBarMode: Boolean = false,
) {
    PHOTO("PHOTO", "Title_Photo", isVideoMode = false, isDefaultBarMode = true),
    PORTRAIT("PORTRAIT", "Title_LiveFocus", isVideoMode = false, isDefaultBarMode = true),
    VIDEO("VIDEO", "Title_Video", isVideoMode = true, isDefaultBarMode = true),
    PRO("PRO", "Title_Pro", isVideoMode = false, isDefaultBarMode = false),
    PRO_VIDEO("PRO_VIDEO", "Title_ProVideo", isVideoMode = true, isDefaultBarMode = false),
    NIGHT("NIGHT", "Title_Night", isVideoMode = false, isDefaultBarMode = false),
    FOOD("FOOD", "Title_Food", isVideoMode = false, isDefaultBarMode = false),
    PANORAMA("PANORAMA", "Title_Panorama", isVideoMode = false, isDefaultBarMode = false),
    SLOW_MOTION("SLOW_MOTION", "Title_SlowMotion", isVideoMode = true, isDefaultBarMode = false),
    HYPERLAPSE("HYPERLAPSE", "Title_HyperLapse", isVideoMode = true, isDefaultBarMode = false),
    PORTRAIT_VIDEO("PORTRAIT_VIDEO", "Title_LiveFocusVideo", isVideoMode = true, isDefaultBarMode = false),
    DUAL_RECORDING("DUAL_RECORDING", "Title_DualRecording", isVideoMode = true, isDefaultBarMode = false),
    MORE("MORE", "Title_More", isVideoMode = false, isDefaultBarMode = true),
}

enum class AspectRatio(val label: String, val ratioWidth: Int, val ratioHeight: Int) {
    RATIO_3_4("3:4", 3, 4),
    RATIO_9_16("9:16", 9, 16),
    RATIO_1_1("1:1", 1, 1),
    RATIO_FULL("Full", 0, 0),
}

enum class FlashMode(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
}

enum class TimerMode(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SEC_2(2, "2s"),
    SEC_5(5, "5s"),
    SEC_10(10, "10s"),
}

enum class VideoResolution(val label: String, val shortLabel: String, val width: Int, val height: Int) {
    HD_720P("HD", "HD", 1280, 720),
    FHD_1080P("FHD", "FHD", 1920, 1080),
    UHD_4K("UHD", "UHD", 3840, 2160),
    UHD_8K("8K", "8K", 7680, 4320),
}

enum class VideoFps(val fps: Int, val label: String) {
    FPS_24(24, "24"),
    FPS_30(30, "30"),
    FPS_60(60, "60"),
    FPS_120(120, "120"),
    FPS_240(240, "240"),
}

enum class PhotoResolution(val label: String, val targetMegapixels: Int) {
    STANDARD("12M", 12),
    HIGH_24M("24M", 24),
    HIGH_50M("50M", 50),
    HIGH_200M("200M", 200),
}

enum class BokehEffect(val label: String, val rawResName: String) {
    BLUR("Blur", "lottie_ico_portrait_blur"),
    STUDIO("Studio", "lottie_ico_portrait_studio"),
    HIGH_KEY_MONO("High-Key Mono", "lottie_ico_portrait_highkey"),
    LOW_KEY_MONO("Low-Key Mono", "lottie_ico_portrait_lowkey"),
    BACKDROP("Backdrop", "lottie_ico_portrait_backdrop"),
    SPIN("Spin", "lottie_ico_portrait_spin"),
    ZOOM("Zoom", "lottie_ico_portrait_zoom"),
    COLOR_POINT("Color Point", "lottie_ico_portrait_colorpoint"),
}

enum class FilterPreset(val label: String, val saturation: Float, val contrast: Float, val warmth: Float) {
    ORIGINAL("Original", 1.0f, 1.0f, 0f),
    WARM("Warm", 1.12f, 1.05f, 22f),
    COOL("Cool", 1.05f, 1.04f, -22f),
    LOLIPOP("Lolipop", 1.32f, 1.10f, 10f),
    BREEZE("Breeze", 0.90f, 1.08f, -10f),
    BLOSSOM("Blossom", 1.15f, 0.98f, 16f),
    MONO("Mono", 0.0f, 1.18f, 0f),
    NOIR("Noir", 0.0f, 1.42f, 0f),
}

enum class ProParam(val label: String) {
    ISO("ISO"),
    SPEED("SPEED"),
    EV("EV"),
    FOCUS("FOCUS"),
    WB("WB"),
    COLOR("COLOR"),
    RESET("RESET"),
}

enum class LensRole(val shortLabel: String, val proLabel: String, val defaultZoomRatio: Float) {
    ULTRA_WIDE("0.6x", "UW", 0.6f),
    WIDE("1x", "W", 1.0f),
    TELE_2X("2x", "T", 2.0f),
    TELE_3X("3x", "T", 3.0f),
    TELE_5X("5x", "ST", 5.0f),
    TELE_10X("10x", "ST", 10.0f),
}

data class DiscoveredLens(
    val cameraId: String,
    val physicalId: String?,
    val role: LensRole,
    val zoomRatio: Float,
    val focalLengthMm: Float,
    val label: String,
    // Separate public camera IDs run at their own native 1x even when the label is an equivalent 0.6x/3x.
    val cameraZoomRatio: Float = zoomRatio,
)

data class CameraHardwareProfile(
    val cameraId: String,
    val isFront: Boolean,
    val sensorOrientation: Int,
    val hasFlash: Boolean,
    val zoomRange: Range<Float>,
    val supportsZoomRatioControl: Boolean,
    val isoRange: Range<Int>?,
    val exposureTimeRangeNs: Range<Long>?,
    val minFocusDistance: Float,
    val supportsManualFocus: Boolean,
    val supportsManualExposure: Boolean,
    val aeCompensationRange: Range<Int>,
    val aeCompensationStep: Float,
    val supportsRaw: Boolean,
    val supportsOis: Boolean,
    val supportsVideoStabilization: Boolean,
    val supportsFaceDetect: Boolean,
    val maxFaceCount: Int,
    val jpegSizes: List<Size>,
    val previewSizes: List<Size>,
    val videoSizes: List<Size>,
    val supportedFpsRanges: List<Range<Int>>,
    val highSpeedSizes: Map<Size, List<Range<Int>>>,
    val maxMegapixels: Int,
    val discoveredRearLenses: List<DiscoveredLens>,
    val supportsConcurrentMultiCamera: Boolean,
)

data class ProManualSettings(
    val iso: Int? = null, // null = AUTO
    val shutterSpeedNs: Long? = null, // null = AUTO
    val evStep: Int = 0,
    val focusDistance: Float? = null, // null = AUTO AF
    val wbKelvin: Int? = null, // null = AUTO AWB
    val tint: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
)
