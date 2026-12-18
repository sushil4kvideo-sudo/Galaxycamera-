package com.sec.android.app.camera.layer.keyscreen.zoom.widget

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.sec.android.app.camera.widget.DynamicBackgroundView
import com.sec.android.app.camera.widget.StrokedTextView

class ZoomLensTextButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    fun bind(label: String, selected: Boolean) {
        val bg = findViewById<DynamicBackgroundView>(R.id.zoom_button_background)
        val focusGroup = findViewById<LinearLayout>(R.id.zoom_focus_text)
        val focusText = findViewById<TextView>(R.id.zoom_button_text)
        val normalText = findViewById<TextView>(R.id.zoom_normal_text)
        val clean = label.removeSuffix("x").removeSuffix("X")
        if (selected) {
            bg?.visibility = View.VISIBLE
            focusGroup?.visibility = View.VISIBLE
            normalText?.visibility = View.INVISIBLE
            focusText?.text = clean
            focusText?.setTextColor(resources.getColor(R.color.zoom_main_text_color, null))
        } else {
            bg?.visibility = View.INVISIBLE
            focusGroup?.visibility = View.INVISIBLE
            normalText?.visibility = View.VISIBLE
            normalText?.text = clean
            normalText?.setTextColor(Color.WHITE)
        }
    }
}

class ZoomLensImageButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr)

class ZoomLensNameButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {
    fun bind(label: String, selected: Boolean) {
        val bg = findViewById<DynamicBackgroundView>(R.id.zoom_button_background)
        val text = findViewById<TextView>(R.id.zoom_button_text)
        text?.text = label
        bg?.visibility = if (selected) View.VISIBLE else View.INVISIBLE
        text?.setTextColor(
            if (selected) resources.getColor(R.color.zoom_main_text_color, null)
            else Color.WHITE
        )
    }
}

class ZoomLensShortcutButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr)

class ZoomLensShortcutListView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr)

class ZoomShortcutButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr)

class ZoomShortcutListView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr)

class ZoomTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    private val zoomText: StrokedTextView?
    private val zoomX: ImageView?

    init {
        LayoutInflater.from(context).inflate(R.layout.zoom_text_view, this, true)
        zoomText = findViewById(R.id.zoom_text)
        zoomX = findViewById(R.id.zoom_button_x)
    }

    fun setZoomText(text: String) {
        zoomText?.text = text.removeSuffix("x").removeSuffix("X")
        zoomX?.visibility = View.VISIBLE
        visibility = View.VISIBLE
    }

    fun setZoomValue(ratio: Float) {
        val formatted = if (ratio >= 10f) {
            String.format("%.0f", ratio)
        } else {
            String.format("%.1f", ratio)
        }
        zoomText?.text = formatted
        zoomX?.visibility = View.VISIBLE
        visibility = View.VISIBLE
    }
}

class ZoomTickSlider @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    private var normalResId = R.drawable.camera_lens_bar_thin
    private var shortcutResId = R.drawable.camera_lens_bar_shortcut
    private var minZoom = 0.6f
    private var maxZoom = 10.0f
    var onZoomRatioSelected: ((Float) -> Unit)? = null

    init {
        if (attrs != null) {
            val ta = context.obtainStyledAttributes(
                attrs,
                intArrayOf(R.attr.normalBarResource, R.attr.shortcutBarResource)
            )
            normalResId = ta.getResourceId(0, normalResId)
            shortcutResId = ta.getResourceId(1, shortcutResId)
            ta.recycle()
        }
        setOnTouchListener { _, event ->
            if (event.actionMasked == android.view.MotionEvent.ACTION_MOVE ||
                event.actionMasked == android.view.MotionEvent.ACTION_DOWN
            ) {
                val frac = (event.x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
                val ratio = minZoom + frac * (maxZoom - minZoom)
                onZoomRatioSelected?.invoke(ratio)
                true
            } else {
                false
            }
        }
    }

    fun setRange(min: Float, max: Float) {
        minZoom = min
        maxZoom = max.coerceAtLeast(min + 0.1f)
        populateTicks(25, setOf(0, 4, 8, 12, 18, 24))
    }

    fun populateTicks(tickCount: Int, shortcutIndices: Set<Int>) {
        val container = findViewById<LinearLayout>(R.id.tick_slider_layout) ?: return
        container.removeAllViews()
        val gap = (10 * resources.displayMetrics.density).toInt()
        for (i in 0 until tickCount) {
            val bar = ImageView(context).apply {
                setImageResource(if (i in shortcutIndices) shortcutResId else normalResId)
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = gap
                    gravity = Gravity.CENTER_VERTICAL
                }
            }
            container.addView(bar)
        }
    }
}
