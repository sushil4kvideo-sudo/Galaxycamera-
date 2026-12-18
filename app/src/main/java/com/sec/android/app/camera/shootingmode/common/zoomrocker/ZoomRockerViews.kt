package com.sec.android.app.camera.shootingmode.common.zoomrocker

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R

class ZoomRockerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private var onZoomStepListener: ((Float) -> Unit)? = null
    private var zoomSlider: SeekBar? = null
    private var zoomText: TextView? = null
    private var currentZoom = 1.0f

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_common_zoom_rocker, this, true)
        zoomSlider = findViewById(R.id.slider)
        zoomText = findViewById(R.id.zoom_rocker_text)
        findViewById<android.view.View>(R.id.minus_button)?.setOnClickListener {
            updateZoom((currentZoom - 0.1f).coerceAtLeast(0.6f))
        }
        findViewById<android.view.View>(R.id.plus_button)?.setOnClickListener {
            updateZoom((currentZoom + 0.1f).coerceAtMost(20f))
        }
        zoomSlider?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    val delta = (progress - 50) / 50f
                    val next = (currentZoom + delta * 0.25f).coerceIn(0.6f, 20f)
                    onZoomStepListener?.invoke(next)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar?.progress = 50
            }
        })
    }

    fun setZoomValue(zoom: Float) {
        currentZoom = zoom
        zoomText?.text = if (zoom < 10f) String.format("%.1f", zoom).removeSuffix(".0") else "${zoom.toInt()}"
    }

    private fun updateZoom(zoom: Float) {
        setZoomValue(zoom)
        onZoomStepListener?.invoke(zoom)
    }

    fun setOnZoomStepListener(listener: (Float) -> Unit) {
        onZoomStepListener = listener
    }
}

class ZoomRockerSlider @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_common_zoom_rocker_slider, this, true)
    }
}

class ZoomRockerButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_common_zoom_rocker_button, this, true)
    }
}

class ZoomRockerTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr)
