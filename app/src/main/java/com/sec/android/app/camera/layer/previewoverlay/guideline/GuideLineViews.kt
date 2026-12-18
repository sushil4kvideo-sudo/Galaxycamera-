package com.sec.android.app.camera.layer.previewoverlay.guideline

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.Group
import com.example.R
import kotlin.math.abs

class GuideLineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    var showGrid: Boolean = true
        set(value) {
            field = value
            setGridMode(if (value) "1" else "0")
        }

    var showLevel: Boolean = true
        set(value) {
            field = value
            findViewById<LevelMeter>(R.id.level_meter)?.visibility = if (value) View.VISIBLE else View.GONE
            findViewById<Inclinometer>(R.id.inclinometer)?.visibility = if (value) View.VISIBLE else View.GONE
        }

    fun updateRollAngle(degrees: Float) {
        findViewById<Inclinometer>(R.id.inclinometer)?.updateRoll(degrees)
        findViewById<LevelMeter>(R.id.level_meter)?.setAligned(abs(degrees) < 1.2f)
    }

    fun setGridMode(mode: String) {
        val group = findViewById<Group>(R.id.grid_line_group)
        val x1 = findViewById<View>(R.id.line_x1)
        val x2 = findViewById<View>(R.id.line_x2)
        val y1 = findViewById<View>(R.id.line_y1)
        val y2 = findViewById<View>(R.id.line_y2)
        val level = findViewById<LevelMeter>(R.id.level_meter)
        val inclinometer = findViewById<Inclinometer>(R.id.inclinometer)

        when (mode) {
            "0" -> {
                visibility = View.GONE
            }
            "1", "2" -> {
                visibility = View.VISIBLE
                group?.visibility = View.VISIBLE
                x1?.visibility = View.VISIBLE
                x2?.visibility = View.VISIBLE
                y1?.visibility = View.VISIBLE
                y2?.visibility = View.VISIBLE
                level?.visibility = if (showLevel) View.VISIBLE else View.GONE
                inclinometer?.visibility = if (showLevel) View.VISIBLE else View.GONE
            }
            else -> {
                visibility = View.GONE
            }
        }
    }
}

class Inclinometer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var rollDeg = 0f
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 2f * resources.displayMetrics.density
    }
    private val alignedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFCC00")
        strokeWidth = 2.5f * resources.displayMetrics.density
    }

    fun updateRoll(degrees: Float) {
        rollDeg = degrees
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val halfLen = (width * 0.28f)
        val aligned = abs(rollDeg) < 1.2f
        val p = if (aligned) alignedPaint else linePaint

        canvas.save()
        canvas.rotate(-rollDeg, cx, cy)
        canvas.drawLine(cx - halfLen, cy, cx + halfLen, cy, p)
        canvas.restore()
    }
}

class InclinometerBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr)

class LevelMeter @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private var aligned = false
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 255, 255, 255)
        strokeWidth = 1.5f * resources.displayMetrics.density
    }
    private val alignedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFCC00")
        strokeWidth = 2f * resources.displayMetrics.density
    }

    fun setAligned(isAligned: Boolean) {
        if (aligned != isAligned) {
            aligned = isAligned
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = 18f * resources.displayMetrics.density
        val gap = 6f * resources.displayMetrics.density
        val p = if (aligned) alignedPaint else guidePaint
        canvas.drawLine(cx - r - gap, cy, cx - gap, cy, p)
        canvas.drawLine(cx + gap, cy, cx + r + gap, cy, p)
    }
}
