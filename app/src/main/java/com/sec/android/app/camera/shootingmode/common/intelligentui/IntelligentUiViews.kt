package com.sec.android.app.camera.shootingmode.common.intelligentui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.constraintlayout.widget.ConstraintLayout
import com.airbnb.lottie.LottieAnimationView
import com.example.R
import com.sec.android.app.camera.widget.findInnerViewById

class IntelligentView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_intelligent, this, true)
    }
}

class CompositionGuide @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_intelligent_composition_guide, this, true)
    }
}

class DetailEnhancerButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private val buttonBg: Button?
    private val lottieButton: LottieAnimationView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_detail_enhancer, this, true)
        buttonBg = findInnerViewById(R.id.button_bg)
        lottieButton = findInnerViewById(R.id.detail_enhancer_button)
    }

    fun setEnhancerSelected(selected: Boolean) {
        isSelected = selected
        buttonBg?.isSelected = selected
        alpha = if (selected) 1f else 0.72f
    }

    fun setOnEnhancerClickListener(listener: OnClickListener) {
        buttonBg?.setOnClickListener(listener)
        setOnClickListener(listener)
    }
}

class ScanButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_intelligent_scan_button, this, true)
    }
}

class TextScanButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private val button: ImageButton?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_intelligent_text_scan_button, this, true)
        button = findInnerViewById(R.id.text_scan_button)
    }

    fun setOnScanClickListener(listener: OnClickListener) {
        button?.setOnClickListener(listener)
        setOnClickListener(listener)
    }
}

class SmartScan @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_photo_intelligent_smart_scan, this, true)
    }
}

class SmartScanRect @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFD600")
        style = Paint.Style.STROKE
        strokeWidth = 4f * resources.displayMetrics.density
    }
    private val corners = mutableListOf<PointF>()

    fun setCorners(points: List<PointF>) {
        corners.clear()
        corners.addAll(points)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (corners.size == 4) {
            for (i in 0 until 4) {
                val p1 = corners[i]
                val p2 = corners[(i + 1) % 4]
                canvas.drawLine(p1.x, p1.y, p2.x, p2.y, strokePaint)
            }
        }
    }
}
