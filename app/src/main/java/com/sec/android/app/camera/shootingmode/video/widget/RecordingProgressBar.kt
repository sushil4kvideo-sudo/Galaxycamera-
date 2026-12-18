package com.sec.android.app.camera.shootingmode.video.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.ProgressBar
import android.widget.RelativeLayout
import android.widget.TextView
import com.example.R

class RecordingProgressBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    private val progressBar: ProgressBar?
    private val curSizeText: TextView?
    private val maxSizeText: TextView?

    init {
        LayoutInflater.from(context).inflate(R.layout.shooting_mode_video_widget_recording_progress_bar, this, true)
        progressBar = findViewById(R.id.recording_progress_bar)
        curSizeText = findViewById(R.id.cur_recording_size)
        maxSizeText = findViewById(R.id.max_recording_size)
    }

    fun updateProgress(progress: Int, curLabel: String, maxLabel: String) {
        progressBar?.progress = progress.coerceIn(0, 100)
        curSizeText?.text = curLabel
        maxSizeText?.text = maxLabel
    }
}
