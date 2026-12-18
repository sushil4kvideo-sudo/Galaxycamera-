package com.sec.android.app.camera.shootingmode.photo.zoommapui

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import com.example.R

class ZoomMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private val thumbnail: ImageView?
    private val guideRect: View?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_zoom_map, this, true)
        thumbnail = findViewById(R.id.zoom_map_preview_thumbnail)
        guideRect = findViewById(R.id.centre_guide_rect)
    }

    fun updatePreviewFrame(bitmap: Bitmap?, zoomRatio: Float) {
        if (bitmap != null) {
            thumbnail?.setImageBitmap(bitmap)
        }
        val boxScale = (1f / zoomRatio.coerceAtLeast(1f)).coerceIn(0.15f, 1f)
        guideRect?.scaleX = boxScale
        guideRect?.scaleY = boxScale
    }
}
