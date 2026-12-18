package com.sec.android.app.camera.layer.shootingmodeoverlay.floatingshutterbutton

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.ImageView
import com.example.R

class FloatingShutterButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : androidx.appcompat.widget.AppCompatImageView(context, attrs, defStyleAttr) {
    private var downRawX = 0f
    private var downRawY = 0f
    private var isDragging = false
    var onShutterTap: (() -> Unit)? = null

    init {
        val size = resources.getDimensionPixelSize(R.dimen.base_menu_center_button_area_size)
        minimumWidth = size
        minimumHeight = size
        scaleType = ScaleType.FIT_CENTER
        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, intArrayOf(R.attr.buttonResId))
            val resId = ta.getResourceId(0, R.drawable.camera_main_btn_00_auto)
            setImageResource(resId)
            ta.recycle()
        } else {
            setImageResource(R.drawable.camera_main_btn_00_auto)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                isDragging = false
                animate().scaleX(0.92f).scaleY(0.92f).setDuration(80L).start()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (isDragging || (dx * dx + dy * dy > 100f)) {
                    isDragging = true
                    translationX += dx
                    translationY += dy
                    downRawX = event.rawX
                    downRawY = event.rawY
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
                if (!isDragging) {
                    onShutterTap?.invoke()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                animate().scaleX(1f).scaleY(1f).setDuration(100L).start()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
