package com.sec.android.app.camera.shootingmode.pro.histogram

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R
import com.sec.android.app.camera.shootingmode.pro.widget.Histogram
import com.sec.android.app.camera.widget.findInnerViewById

class HistogramView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private var histogram: Histogram? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_pro_histogram, this, true)
        histogram = findInnerViewById(R.id.histogram)
    }

    fun updateBins(bins: IntArray) {
        histogram?.updateBins(bins)
    }
}
