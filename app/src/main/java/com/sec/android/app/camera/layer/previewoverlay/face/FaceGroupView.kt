package com.sec.android.app.camera.layer.previewoverlay.face

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.example.R

class FaceGroupView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var faces: List<RectF> = emptyList()
    private var rectType: Int = 0

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFFFCC00")
        strokeWidth = 2f * resources.displayMetrics.density
    }

    init {
        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, intArrayOf(R.attr.faceRectType))
            rectType = ta.getInt(0, 0)
            ta.recycle()
        }
    }

    fun updateNormalizedFaces(normalizedFaces: List<RectF>) {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        faces = normalizedFaces.map { n ->
            RectF(n.left * w, n.top * h, n.right * w, n.bottom * h)
        }
        invalidate()
    }

    fun updateFaces(newFaces: List<RectF>) {
        faces = newFaces
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (faces.isEmpty()) return
        val corner = 8f * resources.displayMetrics.density
        for (rect in faces) {
            canvas.drawRoundRect(rect, corner, corner, strokePaint)
        }
    }
}
