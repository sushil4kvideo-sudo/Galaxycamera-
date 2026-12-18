package com.sec.android.app.camera.shootingmode.common.nightscreenflash

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R

class NightScreenFlashView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_night_screen_flash, this, true)
    }

    fun showFlash(durationMs: Long = 350L) {
        visibility = VISIBLE
        alpha = 0.92f
        animate().alpha(0f).setDuration(durationMs).withEndAction {
            visibility = INVISIBLE
            alpha = 1f
        }.start()
    }
}
