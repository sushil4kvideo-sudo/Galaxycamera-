package com.sec.android.app.camera.shootingmode.pro.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R
import com.sec.android.app.camera.widget.findInnerViewById

class Histogram @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private var bins: IntArray = IntArray(64)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 255, 255, 255)
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val path = Path()

    init {
        setWillNotDraw(false)
    }

    fun updateBins(newBins: IntArray) {
        if (newBins.isEmpty()) return
        bins = newBins.copyOf()
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || bins.isEmpty()) return
        val maxVal = (bins.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
        val step = w / (bins.size - 1).coerceAtLeast(1)
        path.reset()
        path.moveTo(0f, h)
        for (i in bins.indices) {
            val x = i * step
            val norm = (bins[i] / maxVal).coerceIn(0f, 1f)
            val y = h - norm * (h * 0.9f)
            path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, linePaint)
    }
}

class AudioInputLevelIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private var levelDb: Float = -60f
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFD600")
        style = Paint.Style.FILL
    }

    init {
        setWillNotDraw(false)
    }

    fun setAudioLevel(db: Float) {
        levelDb = db.coerceIn(-60f, 0f)
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val norm = ((levelDb + 60f) / 60f).coerceIn(0f, 1f)
        val fillW = width * norm
        canvas.drawRect(0f, height * 0.75f, fillW, height.toFloat(), barPaint)
    }
}

class DisplayOffButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val button: ImageButton?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_pro_display_off, this, true)
        button = findInnerViewById(R.id.display_off_button)
    }

    fun setOnDisplayOffClickListener(listener: OnClickListener) {
        button?.setOnClickListener(listener)
        setOnClickListener(listener)
    }
}
