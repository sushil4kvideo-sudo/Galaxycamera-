package com.sec.android.app.camera.layer

import android.content.Context
import android.util.AttributeSet
import android.view.ViewStub
import android.widget.FrameLayout
import com.example.R
import com.sec.android.app.camera.layer.dimscreen.DimScreenLayerView
import com.sec.android.app.camera.layer.keyscreen.KeyScreenLayerView
import com.sec.android.app.camera.layer.menu.MenuLayerView
import com.sec.android.app.camera.layer.popup.PopupLayerView
import com.sec.android.app.camera.layer.previewanimation.PreviewAnimationLayerView
import com.sec.android.app.camera.layer.previewoverlay.PreviewOverlayLayerView
import com.sec.android.app.camera.layer.shootingmode.ShootingModeLayerView
import com.sec.android.app.camera.layer.shootingmodeoverlay.ShootingModeOverlayLayerView

class LayerManagerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    lateinit var keyScreenLayer: KeyScreenLayerView
        private set
    lateinit var previewAnimationLayer: PreviewAnimationLayerView
        private set
    lateinit var previewOverlayLayer: PreviewOverlayLayerView
        private set
    lateinit var shootingModeLayer: ShootingModeLayerView
        private set
    lateinit var menuLayer: MenuLayerView
        private set
    lateinit var shootingModeOverlayLayer: ShootingModeOverlayLayerView
        private set
    lateinit var popupLayer: PopupLayerView
        private set
    lateinit var dimScreenLayer: DimScreenLayerView
        private set

    fun inflateSubLayers() {
        keyScreenLayer = findViewById(R.id.key_screen_layer)
        previewAnimationLayer = findViewById(R.id.preview_animation_layer)
        previewOverlayLayer = (findViewById<ViewStub>(R.id.preview_overlay_layer_stub)?.inflate()
            ?: findViewById(R.id.preview_overlay_layer_stub)) as PreviewOverlayLayerView
        shootingModeLayer = (findViewById<ViewStub>(R.id.shooting_mode_layer_stub)?.inflate()
            ?: findViewById(R.id.shooting_mode_layer)) as ShootingModeLayerView
        menuLayer = (findViewById<ViewStub>(R.id.menu_layer_stub)?.inflate()
            ?: findViewById(R.id.menu_layer_stub)) as MenuLayerView
        shootingModeOverlayLayer = (findViewById<ViewStub>(R.id.shooting_mode_overlay_layer_stub)?.inflate()
            ?: findViewById(R.id.layer_shooting_mode_overlay)) as ShootingModeOverlayLayerView
        popupLayer = (findViewById<ViewStub>(R.id.popup_layer_stub)?.inflate()
            ?: findViewById(R.id.popup_layer_main)) as PopupLayerView
        dimScreenLayer = (findViewById<ViewStub>(R.id.dim_screen_layer_stub)?.inflate()
            ?: findViewById(R.id.dim_screen_layer_stub)) as DimScreenLayerView
    }
}
