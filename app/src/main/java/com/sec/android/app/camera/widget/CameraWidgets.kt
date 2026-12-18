package com.sec.android.app.camera.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R

internal inline fun <reified T : View> android.view.ViewGroup.findInnerViewById(id: Int): T? {
    for (i in 0 until childCount) {
        val found = getChildAt(i).findViewById<View>(id)
        if (found is T) return found
    }
    return null
}

class DynamicBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {
    private var topBg: Drawable? = null
    private var bottomBg: Drawable? = null
    private var isDarkMode: Boolean = true

    init {
        if (attrs != null) {
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.topBackground)).use {
                topBg = it.getDrawable(0)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.bottomBackground)).use {
                bottomBg = it.getDrawable(0)
            }
        }
        applyBackground()
    }

    fun setDarkMode(dark: Boolean) {
        if (isDarkMode == dark) return
        isDarkMode = dark
        applyBackground()
    }

    private fun applyBackground() {
        val target = if (isDarkMode) (bottomBg ?: topBg) else (topBg ?: bottomBg)
        if (target != null) {
            background = target
        }
    }
}

class FloatingContainerWidget @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var leftButton: ImageButton? = null
        private set
    var rightButton: ImageButton? = null
        private set
    var centerContainer: FrameLayout? = null
        private set

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_floating_container, this, true)
        leftButton = findViewById(R.id.left_button)
        rightButton = findViewById(R.id.right_button)
        centerContainer = findViewById(R.id.center_view)
    }

    fun setCenterView(view: View) {
        centerContainer?.removeAllViews()
        centerContainer?.addView(
            view,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    fun configureButtons(
        showReset: Boolean,
        showClose: Boolean,
        onReset: (() -> Unit)? = null,
        onClose: (() -> Unit)? = null
    ) {
        leftButton?.apply {
            visibility = if (showReset) View.VISIBLE else View.INVISIBLE
            setOnClickListener { onReset?.invoke() }
        }
        rightButton?.apply {
            visibility = if (showClose) View.VISIBLE else View.INVISIBLE
            setOnClickListener { onClose?.invoke() }
        }
    }
}

open class StrokedTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr) {
    private var strokeEnabled = false
    private var strokeColor = Color.BLACK
    private var strokeWidthPx = 2f

    init {
        if (attrs != null) {
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.textViewStroke)).use {
                strokeEnabled = it.getBoolean(0, false)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.textViewStrokeColor)).use {
                strokeColor = it.getColor(0, Color.BLACK)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.textViewStrokeWidth)).use {
                strokeWidthPx = runCatching { it.getFloat(0, 2f) }.getOrDefault(2f)
            }
        }
    }

    fun setStroke(enabled: Boolean, color: Int = strokeColor, width: Float = strokeWidthPx) {
        strokeEnabled = enabled
        strokeColor = color
        strokeWidthPx = width
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (strokeEnabled && strokeWidthPx > 0f) {
            val originalColor = textColors
            val p = paint
            p.style = Paint.Style.STROKE
            p.strokeWidth = strokeWidthPx
            setTextColor(strokeColor)
            super.onDraw(canvas)
            p.style = Paint.Style.FILL
            setTextColor(originalColor)
        }
        super.onDraw(canvas)
    }
}

class VerticalStrokedTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : StrokedTextView(context, attrs, defStyleAttr)

class LineSpecificHeightTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.textViewStyle
) : AppCompatTextView(context, attrs, defStyleAttr)

open class StrokedTextButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.buttonStyle
) : AppCompatButton(context, attrs, defStyleAttr) {
    private var strokeEnabled = false
    private var strokeColor = Color.BLACK
    private var strokeWidthPx = 2f

    init {
        if (attrs != null) {
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.textStroke)).use {
                strokeEnabled = it.getBoolean(0, false)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.textStrokeColor)).use {
                strokeColor = it.getColor(0, Color.BLACK)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.textStrokeWidth)).use {
                strokeWidthPx = runCatching { it.getFloat(0, 2f) }.getOrDefault(2f)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (strokeEnabled && strokeWidthPx > 0f) {
            val original = textColors
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = strokeWidthPx
            setTextColor(strokeColor)
            super.onDraw(canvas)
            paint.style = Paint.Style.FILL
            setTextColor(original)
        }
        super.onDraw(canvas)
    }
}

class BodyContainedButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.buttonStyle
) : AppCompatButton(context, attrs, defStyleAttr)

class ShutterProgressWheel @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private var progress = 0f
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(90, 255, 255, 255)
        strokeWidth = 8f
    }
    private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
        strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND
    }
    private val oval = RectF()

    init {
        if (attrs != null) {
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.progressBarThickness)).use {
                val thickness = it.getDimension(0, 8f)
                bgPaint.strokeWidth = thickness
                fgPaint.strokeWidth = thickness
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.progressbarBgColor)).use {
                bgPaint.color = it.getColor(0, bgPaint.color)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.progressbarColor)).use {
                fgPaint.color = it.getColor(0, fgPaint.color)
            }
            context.obtainStyledAttributes(attrs, intArrayOf(R.attr.progressbarRoundBorder)).use {
                val round = it.getBoolean(0, true)
                fgPaint.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
            }
        }
    }

    fun setProgress(value: Float) {
        progress = value.coerceIn(0f, 100f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = fgPaint.strokeWidth / 2f + 2f
        oval.set(pad, pad, width - pad, height - pad)
        canvas.drawArc(oval, 0f, 360f, false, bgPaint)
        if (progress > 0f) {
            canvas.drawArc(oval, -90f, 360f * (progress / 100f), false, fgPaint)
        }
    }
}

class RecordingControlButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageButton(context, attrs, defStyleAttr)

class RecordingTimeIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    private val timeView: TextView?
    private val dotView: ImageView?
    private val handler = Handler(Looper.getMainLooper())
    private var startTimeMs = 0L
    private var accumulatedMs = 0L
    private var isRunning = false
    private var isPaused = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (isRunning && !isPaused) {
                val elapsed = accumulatedMs + (SystemClock.elapsedRealtime() - startTimeMs)
                updateText(elapsed)
                dotView?.alpha = if ((elapsed / 500L) % 2L == 0L) 1f else 0.35f
                handler.postDelayed(this, 250L)
            }
        }
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_recording_time_indicator, this, true)
        timeView = findViewById(R.id.recording_time)
        dotView = findViewById(R.id.time_bg)
    }

    fun start() {
        accumulatedMs = 0L
        startTimeMs = SystemClock.elapsedRealtime()
        isRunning = true
        isPaused = false
        visibility = View.VISIBLE
        updateText(0L)
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    fun pause() {
        if (isRunning && !isPaused) {
            accumulatedMs += SystemClock.elapsedRealtime() - startTimeMs
            isPaused = true
            dotView?.alpha = 0.5f
        }
    }

    fun resume() {
        if (isRunning && isPaused) {
            startTimeMs = SystemClock.elapsedRealtime()
            isPaused = false
            handler.post(tickRunnable)
        }
    }

    fun stop() {
        isRunning = false
        isPaused = false
        handler.removeCallbacks(tickRunnable)
        visibility = View.INVISIBLE
        updateText(0L)
    }

    private fun updateText(ms: Long) {
        val totalSec = ms / 1000L
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        timeView?.text = if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(tickRunnable)
    }
}

class ProgressCircle @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr)

class StabilityIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {
    init {
        LayoutInflater.from(context).inflate(R.layout.widget_stability_indicator, this, true)
    }
}

class RotatableConstraintLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr)

class RoundedClipRect @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr)

class DualPipRect @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr)

class ResizableRect @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private var lastX = 0f
    private var lastY = 0f

    init {
        setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    v.translationX += dx
                    v.translationY += dy
                    lastX = event.rawX
                    lastY = event.rawY
                    true
                }
                else -> false
            }
        }
    }
}

class NightCaptureCountDownTimer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    private val textView: TextView?

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_night_capture_count_down_timer, this, true)
        textView = findInnerViewById(R.id.count_down_timer)
    }

    fun showSeconds(sec: Int) {
        visibility = View.VISIBLE
        textView?.text = "${sec}s"
    }

    fun hide() {
        visibility = View.INVISIBLE
    }
}

class NightShutter @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    init {
        LayoutInflater.from(context).inflate(R.layout.widget_night_shutter, this, true)
    }
}

class PhotoNightSceneDetectMaxButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    init {
        LayoutInflater.from(context).inflate(R.layout.widget_night_scene_button, this, true)
    }
}

class SceneDetectButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    init {
        LayoutInflater.from(context).inflate(R.layout.widget_night_scene_button, this, true)
    }
}
