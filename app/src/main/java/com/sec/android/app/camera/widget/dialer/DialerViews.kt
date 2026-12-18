package com.sec.android.app.camera.widget.dialer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R
import kotlin.math.roundToInt

class DialerScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : HorizontalScrollView(context, attrs, defStyleAttr) {
    var onScrollChangedListener: ((Int) -> Unit)? = null

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onScrollChangedListener?.invoke(l)
    }
}

class DialerTickView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    var labels: List<String> = emptyList()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var tickStepPx: Int = (28 * resources.displayMetrics.density).toInt()
    var sidePaddingPx: Int = 300
    var selectedIndex: Int = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 2f * resources.displayMetrics.density
    }
    private val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 255, 255, 255)
        strokeWidth = 1.2f * resources.displayMetrics.density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 255, 255, 255)
        textSize = 11f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val count = (labels.size - 1).coerceAtLeast(1)
        val totalW = sidePaddingPx * 2 + count * tickStepPx
        val h = MeasureSpec.getSize(heightMeasureSpec).coerceAtLeast((56 * resources.displayMetrics.density).toInt())
        setMeasuredDimension(totalW, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (labels.isEmpty()) return
        val density = resources.displayMetrics.density
        val baseY = height - 8f * density
        val majorH = 18f * density
        val minorH = 10f * density

        for (i in labels.indices) {
            val x = sidePaddingPx + i * tickStepPx.toFloat()
            val isMajor = i % 2 == 0 || labels.size <= 15
            val topY = baseY - if (isMajor) majorH else minorH
            canvas.drawLine(x, topY, x, baseY, if (isMajor) majorPaint else minorPaint)
            if (isMajor && i != selectedIndex && (i % 2 == 0 || labels.size <= 10)) {
                canvas.drawText(labels[i], x, topY - 6f * density, textPaint)
            }
        }
    }
}

class Dialer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {
    private val scrollView: DialerScrollView
    private val levelText: TextView
    private val levelImage: ImageView
    private val titleText: TextView
    private val tickView: DialerTickView

    private var entries: List<String> = emptyList()
    private var currentIndex: Int = 0
    private var onValueChanged: ((Int, String) -> Unit)? = null
    private var suppressCallback = false

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_dialer, this, true)
        scrollView = findViewById(R.id.dialer_scroll_view)
        levelText = findViewById(R.id.dialer_level)
        levelImage = findViewById(R.id.dialer_level_image)
        titleText = findViewById(R.id.dialer_title)

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
        tickView = DialerTickView(context)
        container.addView(tickView)
        scrollView.addView(container)

        scrollView.onScrollChangedListener = { scrollX ->
            if (!suppressCallback && entries.isNotEmpty()) {
                val idx = (scrollX.toFloat() / tickView.tickStepPx).roundToInt().coerceIn(0, entries.lastIndex)
                if (idx != currentIndex) {
                    currentIndex = idx
                    tickView.selectedIndex = idx
                    levelText.text = entries[idx]
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onValueChanged?.invoke(idx, entries[idx])
                }
            }
        }
    }

    fun initialize(
        title: String,
        labels: List<String>,
        initialIndex: Int,
        listener: (Int, String) -> Unit
    ) {
        titleText.text = title
        entries = labels
        onValueChanged = listener
        val stepPx = if (labels.size > 25) {
            (20 * resources.displayMetrics.density).toInt()
        } else {
            (32 * resources.displayMetrics.density).toInt()
        }
        tickView.tickStepPx = stepPx
        tickView.labels = labels

        post {
            val halfW = (scrollView.width / 2).coerceAtLeast(150)
            tickView.sidePaddingPx = halfW
            tickView.requestLayout()
            setSelectedIndex(initialIndex, notify = false)
        }
    }

    fun setSelectedIndex(index: Int, notify: Boolean = false) {
        if (entries.isEmpty()) return
        val clamped = index.coerceIn(0, entries.lastIndex)
        currentIndex = clamped
        tickView.selectedIndex = clamped
        levelText.text = entries[clamped]
        suppressCallback = !notify
        scrollView.post {
            scrollView.scrollTo(clamped * tickView.tickStepPx, 0)
            suppressCallback = false
        }
    }
}
