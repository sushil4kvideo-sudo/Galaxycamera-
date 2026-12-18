package com.sec.android.app.camera.layer.keyscreen.indicator

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.example.R

class IndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val storageIndicator: TextView?
    private val apertureIndicator: TextView?
    private val remainCounterIndicator: TextView?

    init {
        LayoutInflater.from(context).inflate(R.layout.key_screen_indicator, this, true)
        storageIndicator = findViewById(R.id.storage_indicator)
        apertureIndicator = findViewById(R.id.aperture_indicator)
        remainCounterIndicator = findViewById(R.id.remain_counter_indicator)
    }

    fun setRawLabel(label: String?) {
        remainCounterIndicator?.apply {
            text = label.orEmpty()
            visibility = if (label.isNullOrBlank()) View.GONE else View.VISIBLE
        }
    }

    fun setHdrLabel(label: String?) {
        apertureIndicator?.apply {
            text = label.orEmpty()
            visibility = if (label.isNullOrBlank()) View.GONE else View.VISIBLE
        }
    }

    fun setAeAfLocked(locked: Boolean) {
        storageIndicator?.apply {
            text = "AE/AF LOCK"
            visibility = if (locked) View.VISIBLE else View.GONE
        }
    }
}
