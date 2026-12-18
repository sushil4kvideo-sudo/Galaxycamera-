package com.sec.android.app.camera.shootingmode.night

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.RelativeLayout
import android.widget.TextView
import com.example.R

class NightTimeIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private val timeText: TextView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_night_time_indicator, this, true)
        timeText = findViewById(R.id.time_indicator_text)
    }

    fun setDurationSeconds(sec: Int) {
        timeText?.text = "${sec}s"
    }
}

class NightSelectTimeIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var onModeSelected: ((Boolean) -> Unit)? = null
    private val autoText: TextView?
    private val maxText: TextView?
    private val indicatorText: TextView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_night_select_time_indicator, this, true)
        autoText = findViewById(R.id.auto_text_view)
        maxText = findViewById(R.id.max_text_view)
        indicatorText = findViewById(R.id.time_indicator_text)
        autoText?.setOnClickListener {
            selectMax(false)
            onModeSelected?.invoke(false)
        }
        maxText?.setOnClickListener {
            selectMax(true)
            onModeSelected?.invoke(true)
        }
        selectMax(false)
    }

    fun selectMax(isMax: Boolean) {
        autoText?.alpha = if (!isMax) 1f else 0.55f
        maxText?.alpha = if (isMax) 1f else 0.55f
        indicatorText?.text = if (isMax) "Max" else "Auto"
    }

    fun setOnModeSelectedListener(listener: (Boolean) -> Unit) {
        onModeSelected = listener
    }
}
