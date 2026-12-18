package com.sec.android.app.camera.layer.keyscreen

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewStub
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.R
import com.sec.android.app.camera.layer.keyscreen.quicksetting.QuickSettingView
import com.sec.android.app.camera.layer.keyscreen.zoom.ZoomView

class KeyScreenLayerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    init {
        LayoutInflater.from(context).inflate(R.layout.layer_key_screen, this, true)
    }

    fun inflateQuickSetting(): QuickSettingView? {
        return (findViewById<ViewStub>(R.id.quick_setting_stub)?.inflate() as? QuickSettingView)
    }

    fun inflateZoom(): ZoomView? {
        return (findViewById<ViewStub>(R.id.key_screen_zoom_stub)?.inflate() as? ZoomView)
    }
}
