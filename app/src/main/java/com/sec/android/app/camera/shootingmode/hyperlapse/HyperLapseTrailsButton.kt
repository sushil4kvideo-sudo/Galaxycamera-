package com.sec.android.app.camera.shootingmode.hyperlapse

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.RelativeLayout
import com.airbnb.lottie.LottieAnimationView
import com.example.R
import com.sec.android.app.camera.widget.findInnerViewById

class HyperLapseTrailsButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private val lottie: LottieAnimationView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_hyperlapse_trails_button, this, true)
        lottie = findInnerViewById(R.id.trail_button)
    }

    fun setTrailsSelected(selected: Boolean) {
        isSelected = selected
        alpha = if (selected) 1f else 0.72f
    }
}
