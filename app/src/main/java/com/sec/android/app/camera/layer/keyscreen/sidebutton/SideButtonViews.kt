package com.sec.android.app.camera.layer.keyscreen.sidebutton

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R
import com.sec.android.app.camera.widget.DynamicBackgroundView

class LeftButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    val backgroundView: DynamicBackgroundView
    val quickViewLayout: FrameLayout
    val strokeView: ImageView
    val button: ImageButton
    private val thumbImageView: ImageView

    init {
        LayoutInflater.from(context).inflate(R.layout.key_screen_left_button, this, true)
        backgroundView = findViewById(R.id.left_button_bg)
        quickViewLayout = findViewById(R.id.quick_view_button_layout)
        strokeView = findViewById(R.id.stroke_view)
        button = findViewById(R.id.button)

        thumbImageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            val size = resources.getDimensionPixelSize(R.dimen.base_menu_side_button_size)
            layoutParams = FrameLayout.LayoutParams(size, size).apply {
                gravity = android.view.Gravity.CENTER
            }
        }
        quickViewLayout.addView(thumbImageView, 0)
        backgroundView.visibility = View.VISIBLE
        strokeView.visibility = View.VISIBLE
    }

    fun setThumbnail(bitmap: Bitmap?) {
        if (bitmap == null) {
            thumbImageView.setImageDrawable(null)
            return
        }
        val circular = toCircularBitmap(bitmap)
        thumbImageView.setImageBitmap(circular)
        thumbImageView.scaleX = 0.7f
        thumbImageView.scaleY = 0.7f
        thumbImageView.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
    }

    private fun toCircularBitmap(src: Bitmap): Bitmap {
        val size = minOf(src.width, src.height).coerceAtLeast(1)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size / 2f
        canvas.drawCircle(r, r, r, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val left = (src.width - size) / 2
        val top = (src.height - size) / 2
        val srcRect = android.graphics.Rect(left, top, left + size, top + size)
        val dstRect = android.graphics.Rect(0, 0, size, size)
        canvas.drawBitmap(src, srcRect, dstRect, paint)
        return out
    }
}

class RightButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    val backgroundView: DynamicBackgroundView
    val switchCameraButton: ImageButton
    val snapshotButton: ImageButton

    init {
        LayoutInflater.from(context).inflate(R.layout.key_screen_right_button, this, true)
        backgroundView = findViewById(R.id.right_button_bg)
        switchCameraButton = findViewById(R.id.switch_camera_button)
        snapshotButton = findViewById(R.id.snapshot_button)
    }

    fun setRecordingMode(recording: Boolean) {
        switchCameraButton.visibility = if (recording) View.GONE else View.VISIBLE
        snapshotButton.visibility = if (recording) View.VISIBLE else View.GONE
    }

    fun animateFlip() {
        switchCameraButton.animate()
            .rotationBy(180f)
            .setDuration(260L)
            .start()
    }
}
