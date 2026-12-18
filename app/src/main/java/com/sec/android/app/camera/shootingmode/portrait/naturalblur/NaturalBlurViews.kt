package com.sec.android.app.camera.shootingmode.portrait.naturalblur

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

class NaturalBlurView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    val rectView: NaturalBlurRectView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_portrait_video_natural_blur, this, true)
        rectView = findInnerViewById(R.id.rect_view)
    }
}

class NaturalBlurRectView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFD600")
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
    }
    private val rect = RectF()
    private var active = false

    fun setSubjectRect(r: RectF?) {
        active = r != null
        if (r != null) rect.set(r)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (active) {
            val rad = 12f * resources.displayMetrics.density
            canvas.drawRoundRect(rect, rad, rad, paint)
        }
    }
}
