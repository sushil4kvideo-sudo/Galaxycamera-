package com.sec.android.app.camera.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.sec.android.app.camera.data.CameraPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WatermarkRenderer(private val context: Context) {

    private val titleTypeface: Typeface by lazy {
        runCatching {
            Typeface.createFromAsset(context.assets, "fonts/samsung_sharp_sans_bold.ttf")
        }.getOrElse { Typeface.DEFAULT_BOLD }
    }

    private val subtitleTypeface: Typeface by lazy {
        runCatching {
            Typeface.createFromAsset(context.assets, "fonts/roboto_bold.ttf")
        }.getOrElse { Typeface.DEFAULT }
    }

    fun applyIfEnabled(source: Bitmap, prefs: CameraPreferences): Bitmap {
        if (!prefs.watermarkEnabled) return source
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val minDim = minOf(out.width, out.height).toFloat()
        val margin = minDim * 0.038f
        val mainSize = minDim * 0.026f
        val subSize = minDim * 0.018f

        val lines = buildList {
            if (prefs.watermarkModelEnabled && prefs.watermarkModelText.isNotBlank()) {
                add(prefs.watermarkModelText)
            }
            val dateParts = buildList {
                if (prefs.watermarkDateEnabled) {
                    add(SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date()))
                }
                if (prefs.watermarkTimeEnabled) {
                    add(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                }
            }
            if (dateParts.isNotEmpty()) {
                add(dateParts.joinToString("  "))
            }
        }
        if (lines.isEmpty()) return out

        val align = when (prefs.watermarkAlignment) {
            1 -> Paint.Align.CENTER
            2 -> Paint.Align.RIGHT
            else -> Paint.Align.LEFT
        }
        val anchorX = when (prefs.watermarkAlignment) {
            1 -> out.width / 2f
            2 -> out.width - margin
            else -> margin
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = mainSize
            typeface = titleTypeface
            textAlign = align
            setShadowLayer(4f, 0f, 2f, Color.argb(160, 0, 0, 0))
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = subSize
            typeface = subtitleTypeface
            textAlign = align
            setShadowLayer(3f, 0f, 1.5f, Color.argb(150, 0, 0, 0))
        }

        var y = out.height - margin
        if (lines.size == 2) {
            canvas.drawText(lines[1], anchorX, y, subPaint)
            y -= subSize * 1.45f
            canvas.drawText(lines[0], anchorX, y, titlePaint)
        } else {
            canvas.drawText(lines[0], anchorX, y, titlePaint)
        }
        return out
    }
}
