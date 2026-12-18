package com.sec.android.app.camera.shootingmode.panorama

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.RelativeLayout
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R

class PanoramaCenterButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_panorama_center_button, this, true)
    }
}

class PanoramaGuide @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    val previewThumb: ImageView?
    val guideBackground: ImageView?
    val guideRect: ImageView?
    val guideText: android.widget.TextView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_panorama_guide, this, true)
        previewThumb = findViewById(R.id.live_thumbnail)
        guideBackground = findViewById(R.id.guide_background)
        guideRect = findViewById(R.id.guide_rect)
        guideText = findViewById(R.id.guide_text)
    }

    fun updatePreviewStrip(bitmap: Bitmap?) {
        previewThumb?.setImageBitmap(bitmap)
    }
}
