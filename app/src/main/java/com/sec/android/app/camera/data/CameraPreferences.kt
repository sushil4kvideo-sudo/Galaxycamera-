package com.sec.android.app.camera.data

import android.content.Context
import android.content.SharedPreferences
import com.example.R

class CameraPreferences(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("samsung_camera_prefs", Context.MODE_PRIVATE)

    private fun key(resId: Int): String = context.getString(resId)

    var lastShootingMode: ShootingMode
        get() {
            val saved = prefs.getString("last_shooting_mode", ShootingMode.PHOTO.id)
            return ShootingMode.entries.firstOrNull { it.id == saved } ?: ShootingMode.PHOTO
        }
        set(value) {
            prefs.edit().putString("last_shooting_mode", value.id).apply()
        }

    var pinnedModes: List<String>
        get() {
            val raw = prefs.getString("pinned_modes", "PORTRAIT,PHOTO,VIDEO") ?: "PORTRAIT,PHOTO,VIDEO"
            return raw.split(",").filter { it.isNotBlank() }
        }
        set(value) {
            prefs.edit().putString("pinned_modes", value.joinToString(",")).apply()
        }

    var isFrontCamera: Boolean
        get() = prefs.getBoolean("is_front_camera", false)
        set(value) = prefs.edit().putBoolean("is_front_camera", value).apply()

    var flashMode: FlashMode
        get() = FlashMode.entries.getOrNull(prefs.getInt("flash_mode", 0)) ?: FlashMode.OFF
        set(value) = prefs.edit().putInt("flash_mode", value.ordinal).apply()

    var timerMode: TimerMode
        get() = TimerMode.entries.getOrNull(prefs.getInt("timer_mode", 0)) ?: TimerMode.OFF
        set(value) = prefs.edit().putInt("timer_mode", value.ordinal).apply()

    var aspectRatio: AspectRatio
        get() = AspectRatio.entries.getOrNull(prefs.getInt("aspect_ratio", 0)) ?: AspectRatio.RATIO_3_4
        set(value) = prefs.edit().putInt("aspect_ratio", value.ordinal).apply()

    var photoResolution: PhotoResolution
        get() = PhotoResolution.entries.getOrNull(prefs.getInt("photo_resolution", 0)) ?: PhotoResolution.STANDARD
        set(value) = prefs.edit().putInt("photo_resolution", value.ordinal).apply()

    var videoResolution: VideoResolution
        get() = VideoResolution.entries.getOrNull(prefs.getInt("video_resolution", VideoResolution.UHD_4K.ordinal)) ?: VideoResolution.UHD_4K
        set(value) = prefs.edit().putInt("video_resolution", value.ordinal).apply()

    var videoFps: VideoFps
        get() = VideoFps.entries.getOrNull(prefs.getInt("video_fps", 1)) ?: VideoFps.FPS_30
        set(value) = prefs.edit().putInt("video_fps", value.ordinal).apply()

    var motionPhotoEnabled: Boolean
        get() = prefs.getBoolean("motion_photo", false)
        set(value) = prefs.edit().putBoolean("motion_photo", value).apply()

    var superSteadyEnabled: Boolean
        get() = prefs.getBoolean("super_steady", false)
        set(value) = prefs.edit().putBoolean("super_steady", value).apply()

    var activeFilter: FilterPreset
        get() = FilterPreset.entries.getOrNull(prefs.getInt("active_filter", 0)) ?: FilterPreset.ORIGINAL
        set(value) = prefs.edit().putInt("active_filter", value.ordinal).apply()

    var bokehStrength: Int
        get() = prefs.getInt("bokeh_strength", 5)
        set(value) = prefs.edit().putInt("bokeh_strength", value.coerceIn(0, 7)).apply()

    var bokehEffect: BokehEffect
        get() = BokehEffect.entries.getOrNull(prefs.getInt("bokeh_effect", 0)) ?: BokehEffect.BLUR
        set(value) = prefs.edit().putInt("bokeh_effect", value.ordinal).apply()

    var foodColorTone: Int
        get() = prefs.getInt("food_color_tone", 0)
        set(value) = prefs.edit().putInt("food_color_tone", value.coerceIn(-5, 5)).apply()

    var foodBlurEnabled: Boolean
        get() = prefs.getBoolean("food_blur", true)
        set(value) = prefs.edit().putBoolean("food_blur", value).apply()

    var hyperlapseSpeed: Int
        get() = prefs.getInt("hyperlapse_speed", 4) // 0=Auto, 4, 8, 16, 32, 64
        set(value) = prefs.edit().putInt("hyperlapse_speed", value).apply()

    var nightMaxCapture: Boolean
        get() = prefs.getBoolean("night_max_capture", false)
        set(value) = prefs.edit().putBoolean("night_max_capture", value).apply()

    // Settings Activity keys (backed by R.string.key_*)
    var gridLineMode: String
        get() = prefs.getString(key(R.string.key_guide_line), "1") ?: "1" // 0=off, 1=3x3, 2=square
        set(value) = prefs.edit().putString(key(R.string.key_guide_line), value).apply()

    var guideLinesEnabled: Boolean
        get() = prefs.getBoolean("guide_lines_enabled", true)
        set(value) = prefs.edit().putBoolean("guide_lines_enabled", value).apply()

    var locationTagEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_location_tag), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_location_tag), value).apply()

    var shutterSoundEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_shutter_sound), true)
        set(value) = prefs.edit().putBoolean(key(R.string.key_shutter_sound), value).apply()

    var touchVibrationsEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_touch_vibrations), true)
        set(value) = prefs.edit().putBoolean(key(R.string.key_touch_vibrations), value).apply()

    var saveAsFlipped: Boolean
        get() = prefs.getBoolean(key(R.string.key_save_as_flipped), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_save_as_flipped), value).apply()

    var videoStabilizationEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_video_stabilisation), true)
        set(value) = prefs.edit().putBoolean(key(R.string.key_video_stabilisation), value).apply()

    var heifEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_heif), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_heif), value).apply()

    var rawFileEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_picture_format), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_picture_format), value).apply()

    var hevcEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_hevc), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_hevc), value).apply()

    var floatingShutterEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_floating_camera_button), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_floating_camera_button), value).apply()

    var palmDetectionEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_palm_detection), true)
        set(value) = prefs.edit().putBoolean(key(R.string.key_palm_detection), value).apply()

    var volumeKeyAction: String
        get() = prefs.getString(key(R.string.key_volume_key_to), "0") ?: "0" // 0=capture, 1=zoom, 2=volume
        set(value) = prefs.edit().putString(key(R.string.key_volume_key_to), value).apply()

    var swipeShutterAction: String
        get() = prefs.getString(key(R.string.key_swipe_up_down), "0") ?: "0" // 0=burst, 1=gif
        set(value) = prefs.edit().putString(key(R.string.key_swipe_up_down), value).apply()

    var qrDetectionEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_qr_code_detection), true)
        set(value) = prefs.edit().putBoolean(key(R.string.key_qr_code_detection), value).apply()

    var compositionGuideEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_composition_guide), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_composition_guide), value).apply()

    var watermarkEnabled: Boolean
        get() = prefs.getBoolean(key(R.string.key_watermark), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_watermark), value).apply()

    var watermarkModelEnabled: Boolean
        get() = prefs.getBoolean("watermark_model_enabled", true)
        set(value) = prefs.edit().putBoolean("watermark_model_enabled", value).apply()

    var watermarkModelText: String
        get() = prefs.getString("watermark_model_text", android.os.Build.MODEL ?: "Galaxy S24 Ultra")
            ?: "Galaxy S24 Ultra"
        set(value) = prefs.edit().putString("watermark_model_text", value).apply()

    var watermarkDateEnabled: Boolean
        get() = prefs.getBoolean("watermark_date_enabled", true)
        set(value) = prefs.edit().putBoolean("watermark_date_enabled", value).apply()

    var watermarkTimeEnabled: Boolean
        get() = prefs.getBoolean("watermark_time_enabled", false)
        set(value) = prefs.edit().putBoolean("watermark_time_enabled", value).apply()

    var watermarkAlignment: Int
        get() = prefs.getInt("watermark_alignment", 0) // 0=left, 1=center, 2=right
        set(value) = prefs.edit().putInt("watermark_alignment", value).apply()

    var keepCameraMode: Boolean
        get() = prefs.getBoolean(key(R.string.key_keep_camera_mode), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_keep_camera_mode), value).apply()

    var keepSelfieAngle: Boolean
        get() = prefs.getBoolean(key(R.string.key_keep_selfie_angle), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_keep_selfie_angle), value).apply()

    var keepFilters: Boolean
        get() = prefs.getBoolean(key(R.string.key_keep_filters), false)
        set(value) = prefs.edit().putBoolean(key(R.string.key_keep_filters), value).apply()

    var histogramEnabled: Boolean
        get() = prefs.getBoolean("pro_histogram_enabled", true)
        set(value) = prefs.edit().putBoolean("pro_histogram_enabled", value).apply()

    fun getRawPrefs(): SharedPreferences = prefs

    fun resetAll() {
        prefs.edit().clear().apply()
    }
}
