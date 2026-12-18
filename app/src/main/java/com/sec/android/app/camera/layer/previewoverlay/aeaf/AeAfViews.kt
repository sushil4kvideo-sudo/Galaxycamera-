package com.sec.android.app.camera.layer.previewoverlay.aeaf

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewStub
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import com.airbnb.lottie.LottieAnimationView
import com.example.R

open class AeAfGroup @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr)

class DivideAeAfGroup @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AeAfGroup(context, attrs, defStyleAttr)

class AeAfView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val circleGroup: FrameLayout
    private val circleView: ImageView
    private val lockAnimView: LottieAnimationView
    private val subViewGroup: FrameLayout
    private val aeAfText: TextView
    private var evSlider: SeekBar? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isLocked = false

    var onEvChanged: ((Int) -> Unit)? = null

    private val autoHideRunnable = Runnable {
        if (!isLocked) {
            circleGroup.animate().alpha(0f).setDuration(200L).withEndAction {
                circleGroup.visibility = View.INVISIBLE
                subViewGroup.visibility = View.INVISIBLE
            }.start()
        }
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.ae_af, this, true)
        circleGroup = findViewById(R.id.ae_af_circle_group)
        circleView = findViewById(R.id.ae_af_circle)
        lockAnimView = findViewById(R.id.ae_af_lock_btn)
        subViewGroup = findViewById(R.id.ae_af_sub_view_group)
        aeAfText = findViewById(R.id.ae_af_text)

        circleGroup.visibility = View.INVISIBLE
        subViewGroup.visibility = View.INVISIBLE

        val stub = findViewById<ViewStub>(R.id.ev_slider_stub)
        evSlider = (stub?.inflate() as? SeekBar)?.apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        handler.removeCallbacks(autoHideRunnable)
                        val centered = progress - (max / 2)
                        onEvChanged?.invoke(centered)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    handler.removeCallbacks(autoHideRunnable)
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    scheduleHide()
                }
            })
        }
    }

    fun showFocusAt(x: Float, y: Float, locked: Boolean = false) {
        isLocked = locked
        val groupSize = resources.getDimensionPixelSize(R.dimen.ae_af_group_size)
        val half = groupSize / 2f

        val clampedX = (x - half).coerceIn(0f, (width - groupSize).coerceAtLeast(0).toFloat())
        val clampedY = (y - half).coerceIn(0f, (height - groupSize).coerceAtLeast(0).toFloat())

        circleGroup.x = clampedX
        circleGroup.y = clampedY
        subViewGroup.x = clampedX
        subViewGroup.y = clampedY + (groupSize * 0.55f)

        circleGroup.alpha = 1f
        circleGroup.visibility = View.VISIBLE
        subViewGroup.visibility = View.VISIBLE

        aeAfText.visibility = if (locked) View.VISIBLE else View.INVISIBLE
        aeAfText.isSelected = locked
        circleView.isSelected = locked
        if (locked) {
            lockAnimView.visibility = View.VISIBLE
            lockAnimView.playAnimation()
        } else {
            lockAnimView.visibility = View.INVISIBLE
        }

        circleGroup.scaleX = 1.3f
        circleGroup.scaleY = 1.3f
        circleGroup.animate().scaleX(1f).scaleY(1f).setDuration(220L).start()

        scheduleHide()
    }

    fun resetEvSlider() {
        evSlider?.let { it.progress = it.max / 2 }
    }

    fun clearFocusIndicator() {
        isLocked = false
        handler.removeCallbacks(autoHideRunnable)
        circleGroup.visibility = View.INVISIBLE
        subViewGroup.visibility = View.INVISIBLE
    }

    private fun scheduleHide() {
        handler.removeCallbacks(autoHideRunnable)
        if (!isLocked) {
            handler.postDelayed(autoHideRunnable, 3000L)
        }
    }
}
