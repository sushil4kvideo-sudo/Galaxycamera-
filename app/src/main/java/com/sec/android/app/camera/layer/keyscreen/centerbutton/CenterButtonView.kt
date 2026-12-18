package com.sec.android.app.camera.layer.keyscreen.centerbutton

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.airbnb.lottie.LottieAnimationView
import com.example.R
import com.sec.android.app.camera.widget.RecordingControlButton

class CenterButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    val container: FrameLayout
    val normalButton: ImageView
    val burstCountText: TextView
    val stopPauseArea: ConstraintLayout
    val pauseButton: RecordingControlButton
    val pauseIcon: ImageView
    val stopButton: RecordingControlButton
    val stopIcon: ImageView
    val quickTakePressEffect: ImageView
    val ovalAnimationView: LottieAnimationView
    val singleTakePreRecordingShutter: LottieAnimationView

    init {
        LayoutInflater.from(context).inflate(R.layout.key_screen_center_button, this, true)
        container = findViewById(R.id.center_button_container)
        normalButton = findViewById(R.id.normal_center_button)
        burstCountText = findViewById(R.id.burst_count_text)
        stopPauseArea = findViewById(R.id.stop_pause_button_area)
        pauseButton = findViewById(R.id.pause_button)
        pauseIcon = findViewById(R.id.pause_button_icon)
        stopButton = findViewById(R.id.stop_button)
        stopIcon = findViewById(R.id.stop_button_icon)
        quickTakePressEffect = findViewById(R.id.quick_take_press_effect_image)
        ovalAnimationView = findViewById(R.id.oval_animation_view)
        singleTakePreRecordingShutter = findViewById(R.id.single_take_pre_recording_shutter)
    }

    fun setVideoStandby(isVideo: Boolean) {
        stopPauseArea.visibility = View.GONE
        container.visibility = View.VISIBLE
        normalButton.setImageResource(
            if (isVideo) R.drawable.camera_main_btn_00_rec else R.drawable.camera_main_btn_00_auto
        )
    }

    fun setRecordingActive(active: Boolean, isPaused: Boolean = false) {
        if (active) {
            container.visibility = View.GONE
            stopPauseArea.visibility = View.VISIBLE
            pauseIcon.setImageResource(
                if (isPaused) R.drawable.camera_main_btn_ic_record_selector
                else R.drawable.camera_main_btn_ic_pause_selector
            )
        } else {
            stopPauseArea.visibility = View.GONE
            container.visibility = View.VISIBLE
        }
    }

    fun animateCaptureBounce() {
        normalButton.animate()
            .scaleX(0.86f).scaleY(0.86f).setDuration(80L)
            .withEndAction {
                normalButton.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
            }.start()
    }
}
