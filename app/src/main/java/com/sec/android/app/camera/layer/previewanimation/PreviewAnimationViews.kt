package com.sec.android.app.camera.layer.previewanimation

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

class PreviewAnimationLayerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    fun triggerShutterFlash() {
        setBackgroundColor(Color.BLACK)
        alpha = 0.65f
        animate().alpha(0f).setDuration(110L).withEndAction {
            setBackgroundColor(Color.TRANSPARENT)
            alpha = 1f
        }.start()
    }

    fun triggerCameraSwitchBlur() {
        setBackgroundColor(Color.argb(140, 0, 0, 0))
        alpha = 0.9f
        animate().alpha(0f).setDuration(240L).withEndAction {
            setBackgroundColor(Color.TRANSPARENT)
            alpha = 1f
        }.start()
    }
}

class PreviewBlackArea @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr)
