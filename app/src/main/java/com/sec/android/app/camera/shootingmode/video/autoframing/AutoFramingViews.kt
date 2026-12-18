package com.sec.android.app.camera.shootingmode.video.autoframing

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R
import com.sec.android.app.camera.widget.findInnerViewById

class AutoFramingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {
    val rectView: AutoFramingRectView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_video_autoframing, this, true)
        rectView = findInnerViewById(R.id.auto_framing_rect_view)
    }
}

class AutoFramingRectView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
    }
    private val trackingRects = mutableListOf<RectF>()

    fun updateRects(rects: List<RectF>) {
        trackingRects.clear()
        trackingRects.addAll(rects)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = 10f * resources.displayMetrics.density
        for (rect in trackingRects) {
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}
