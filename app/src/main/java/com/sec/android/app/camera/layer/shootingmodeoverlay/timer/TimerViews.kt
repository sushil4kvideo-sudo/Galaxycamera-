package com.sec.android.app.camera.layer.shootingmodeoverlay.timer

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageSwitcher
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R

class TimerIntervalProgressDot @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr)

class TimerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val numberSwitcher: ImageSwitcher
    private val progressDot: TimerIntervalProgressDot

    init {
        LayoutInflater.from(context).inflate(R.layout.layer_shooting_mode_overlay_timer, this, true)
        numberSwitcher = findViewById(R.id.timer_number)
        if (numberSwitcher.childCount == 0) {
            numberSwitcher.setFactory {
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
            }
        }
        progressDot = findViewById(R.id.progress_dot)
    }

    fun showNumber(second: Int) {
        visibility = View.VISIBLE
        numberSwitcher.visibility = View.VISIBLE
        val resId = when (second) {
            1 -> R.drawable.camera_timer_no1
            2 -> R.drawable.camera_timer_no2
            3 -> R.drawable.camera_timer_no3
            4 -> R.drawable.camera_timer_no4
            5 -> R.drawable.camera_timer_no5
            6 -> R.drawable.camera_timer_no6
            7 -> R.drawable.camera_timer_no7
            8 -> R.drawable.camera_timer_no8
            9 -> R.drawable.camera_timer_no9
            10 -> R.drawable.camera_timer_no10
            else -> R.drawable.camera_timer_no1
        }
        numberSwitcher.setImageResource(resId)
    }

    fun hide() {
        numberSwitcher.visibility = View.INVISIBLE
        progressDot.visibility = View.INVISIBLE
        visibility = View.GONE
    }
}
