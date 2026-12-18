package com.sec.android.app.camera.shootingmode.common.focusenhancer

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.Button
import androidx.constraintlayout.widget.ConstraintLayout
import com.airbnb.lottie.LottieAnimationView
import com.example.R

class FocusEnhancerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val buttonBg: Button?
    private val lottieIcon: LottieAnimationView?
    var isEnhancerEnabled: Boolean = false
        private set

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_common_focus_enhancer, this, true)
        buttonBg = findViewById(R.id.button_bg)
        lottieIcon = (0 until childCount)
            .map { getChildAt(it) }
            .filterIsInstance<LottieAnimationView>()
            .firstOrNull()
    }

    fun setEnhancerEnabled(enabled: Boolean) {
        isEnhancerEnabled = enabled
        isSelected = enabled
        buttonBg?.isSelected = enabled
        alpha = if (enabled) 1f else 0.72f
    }

    fun setOnToggleClickListener(listener: OnClickListener) {
        buttonBg?.setOnClickListener(listener)
        setOnClickListener(listener)
    }
}
