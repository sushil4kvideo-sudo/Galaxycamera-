package com.sec.android.app.camera.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

class PanoramaStitcher {

    private val slices = mutableListOf<Bitmap>()
    var isCapturing: Boolean = false
        private set

    fun start() {
        clear()
        isCapturing = true
    }

    fun addFrame(frame: Bitmap): Bitmap? {
        if (!isCapturing) return null
        val stripWidth = (frame.width / 8).coerceAtLeast(16)
        val xStart = ((frame.width - stripWidth) / 2).coerceAtLeast(0)
        val slice = Bitmap.createBitmap(frame, xStart, 0, stripWidth.coerceAtMost(frame.width), frame.height)
        slices.add(slice)
        return buildPreviewStrip()
    }

    fun finish(): Bitmap? {
        isCapturing = false
        if (slices.isEmpty()) return null
        val totalWidth = slices.sumOf { it.width }.coerceAtLeast(1)
        val height = slices.first().height.coerceAtLeast(1)
        val result = Bitmap.createBitmap(totalWidth, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        var x = 0f
        for (slice in slices) {
            canvas.drawBitmap(slice, x, 0f, paint)
            x += slice.width
        }
        clear()
        return result
    }

    fun cancel() {
        isCapturing = false
        clear()
    }

    private fun buildPreviewStrip(): Bitmap? {
        if (slices.isEmpty()) return null
        val scale = 0.25f
        val h = (slices.first().height * scale).toInt().coerceAtLeast(24)
        val w = (slices.sumOf { it.width } * scale).toInt().coerceAtLeast(24)
        val preview = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(preview)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        var x = 0f
        for (s in slices) {
            val scaledW = (s.width * scale)
            canvas.drawBitmap(
                s,
                android.graphics.Rect(0, 0, s.width, s.height),
                android.graphics.RectF(x, 0f, x + scaledW, h.toFloat()),
                paint
            )
            x += scaledW
        }
        return preview
    }

    private fun clear() {
        slices.forEach { if (!it.isRecycled) it.recycle() }
        slices.clear()
    }
}
