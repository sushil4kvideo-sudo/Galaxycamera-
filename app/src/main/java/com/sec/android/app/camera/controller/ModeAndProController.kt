package com.sec.android.app.camera.controller

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewStub
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.lottie.LottieAnimationView
import com.example.R
import com.sec.android.app.camera.data.BokehEffect
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.data.ProManualSettings
import com.sec.android.app.camera.data.ProParam
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.layer.shootingmode.ShootingModeLayerView
import com.sec.android.app.camera.shootingmode.common.nightscreenflash.NightScreenFlashView
import com.sec.android.app.camera.shootingmode.common.zoomrocker.ZoomRockerView
import com.sec.android.app.camera.shootingmode.hyperlapse.HyperLapseTrailsButton
import com.sec.android.app.camera.widget.NightCaptureCountDownTimer
import com.sec.android.app.camera.shootingmode.night.NightSelectTimeIndicator
import com.sec.android.app.camera.shootingmode.panorama.PanoramaGuide
import com.sec.android.app.camera.shootingmode.photo.zoommapui.ZoomMapView
import com.sec.android.app.camera.shootingmode.portrait.naturalblur.NaturalBlurView
import com.sec.android.app.camera.shootingmode.portrait.widget.BokehEffectList
import com.sec.android.app.camera.shootingmode.pro.histogram.HistogramView
import com.sec.android.app.camera.shootingmode.pro.manualsetting.collapsedpanel.CollapsedPanelView
import com.sec.android.app.camera.shootingmode.pro.proslidercontainer.ProSliderContainerView
import com.sec.android.app.camera.shootingmode.pro.widget.DisplayOffButton
import com.sec.android.app.camera.widget.FloatingContainerWidget
import com.sec.android.app.camera.widget.RecordingTimeIndicator
import com.sec.android.app.camera.widget.ResizableRect
import com.sec.android.app.camera.widget.StrokedTextView
import com.sec.android.app.camera.widget.dialer.Dialer
import kotlin.math.roundToLong

class ModeAndProController(
    private val context: Context,
    private val shootingModeLayer: ShootingModeLayerView,
    private val prefs: CameraPreferences,
) {
    interface Callback {
        fun onProSettingsUpdated(settings: ProManualSettings)
        fun onZoomUpdated(zoomRatio: Float)
        fun onBokehChanged(effect: BokehEffect, strength: Int)
        fun onNightModeMaxChanged(isMax: Boolean)
        fun onDisplayOffToggled(dimmed: Boolean)
        fun onToast(message: String)
        fun onPanelOpening(panel: ActivePanelType)
    }

    var callback: Callback? = null

    private var currentMode: ShootingMode = ShootingMode.PHOTO
    private var currentModeView: View? = null
    private var currentProfile: CameraHardwareProfile? = null

    private var recordingIndicator: RecordingTimeIndicator? = null
    private var histogramView: HistogramView? = null
    private var collapsedPanel: CollapsedPanelView? = null
    private var proSliderContainer: ProSliderContainerView? = null
    private var zoomMapView: ZoomMapView? = null
    private var panoramaGuide: PanoramaGuide? = null
    private var nightCountdown: NightCaptureCountDownTimer? = null
    private var nightFlashView: NightScreenFlashView? = null
    private var zoomRocker: ZoomRockerView? = null
    private var naturalBlurView: NaturalBlurView? = null

    private var proSettings = ProManualSettings()
    private var selectedProParam: ProParam? = null
    private var displayDimmed = false
    private var portraitDialerWrapper: FloatingContainerWidget? = null
    private var portraitDialerOpen: Boolean = false

    val hasOpenPanels: Boolean get() = selectedProParam != null || portraitDialerOpen

    fun closeAllPanels() {
        selectedProParam = null
        hideAllProSliders()
        portraitDialerOpen = false
        portraitDialerWrapper?.visibility = View.INVISIBLE
        if (currentMode == ShootingMode.PRO || currentMode == ShootingMode.PRO_VIDEO) {
            refreshProCollapsedPanel()
        }
    }

    fun showMode(mode: ShootingMode, profile: CameraHardwareProfile?) {
        currentMode = mode
        currentProfile = profile
        selectedProParam = null
        portraitDialerOpen = false
        portraitDialerWrapper = null
        shootingModeLayer.removeAllViews()
        recordingIndicator = null
        histogramView = null
        collapsedPanel = null
        proSliderContainer = null
        zoomMapView = null
        panoramaGuide = null
        nightCountdown = null
        nightFlashView = null
        zoomRocker = null
        naturalBlurView = null

        val layoutRes = when (mode) {
            ShootingMode.PHOTO -> R.layout.shooting_mode_photo
            ShootingMode.PORTRAIT -> R.layout.shooting_mode_portrait
            ShootingMode.PORTRAIT_VIDEO -> R.layout.shooting_mode_portrait_video
            ShootingMode.VIDEO -> R.layout.shooting_mode_video
            ShootingMode.PRO -> R.layout.shooting_mode_pro
            ShootingMode.PRO_VIDEO -> R.layout.shooting_mode_pro_video
            ShootingMode.NIGHT -> R.layout.shooting_mode_night
            ShootingMode.FOOD -> R.layout.shooting_mode_food
            ShootingMode.PANORAMA -> R.layout.shooting_mode_panorama
            ShootingMode.SLOW_MOTION -> R.layout.shooting_mode_slow_motion
            ShootingMode.HYPERLAPSE -> R.layout.shooting_mode_hyper_lapse
            ShootingMode.DUAL_RECORDING -> R.layout.shooting_mode_multi_recording
            ShootingMode.MORE -> return
        }

        // Do not silently keep the previous Photo layer if a selected mode's XML fails
        // to inflate. Let MainActivity capture the real error on its Crash Log screen.
        val view = LayoutInflater.from(context).inflate(layoutRes, shootingModeLayer, false)

        shootingModeLayer.addView(view)
        currentModeView = view
        bindModeSpecificViews(mode, view)
    }

    private fun bindModeSpecificViews(mode: ShootingMode, root: View) {
        recordingIndicator = root.findViewById(R.id.recording_time_indicator)
        zoomMapView = root.findViewById(R.id.zoom_map)
        nightFlashView = root.findViewById(R.id.night_screen_flash)
        nightCountdown = root.findViewById<NightCaptureCountDownTimer>(R.id.count_down_timer)

        zoomRocker = root.findViewById<ZoomRockerView>(R.id.zoom_rocker)?.apply {
            setOnZoomStepListener { z -> callback?.onZoomUpdated(z) }
        }

        when (mode) {
            ShootingMode.PORTRAIT, ShootingMode.PORTRAIT_VIDEO -> bindPortrait(root)
            ShootingMode.PRO, ShootingMode.PRO_VIDEO -> bindProMode(root)
            ShootingMode.NIGHT -> bindNightMode(root)
            ShootingMode.PANORAMA -> bindPanoramaMode(root)
            ShootingMode.FOOD -> bindFoodMode(root)
            ShootingMode.HYPERLAPSE -> {
                root.findViewById<HyperLapseTrailsButton>(R.id.trail_button)?.apply {
                    visibility = View.VISIBLE
                    setOnClickListener {
                        setTrailsSelected(!isSelected)
                    }
                }
            }
            ShootingMode.DUAL_RECORDING -> {
                if (currentProfile?.supportsConcurrentMultiCamera == false) {
                    callback?.onToast("Dual Recording uses single-camera fallback on this device HAL")
                }
            }
            else -> Unit
        }
    }

    private fun bindPortrait(root: View) {
        naturalBlurView = root.findViewById(R.id.natural_blur_view)
        val effectList = root.findViewById<BokehEffectList>(R.id.bokeh_effect_list)
        val effectTitle = root.findViewById<TextView>(R.id.effect_title)
        val effectBtn = root.findViewById<ImageButton>(R.id.effect_button)
        val dialerWrapper = root.findViewById<FloatingContainerWidget>(R.id.effect_dialer_wrapper)
        portraitDialerWrapper = dialerWrapper
        portraitDialerOpen = false

        effectList?.visibility = View.VISIBLE
        effectList?.adapter = BokehAdapter(BokehEffect.entries) { selected ->
            prefs.bokehEffect = selected
            effectTitle?.text = selected.label
            effectTitle?.visibility = View.VISIBLE
            callback?.onBokehChanged(selected, prefs.bokehStrength)
        }

        effectBtn?.setOnClickListener {
            portraitDialerOpen = !portraitDialerOpen
            if (portraitDialerOpen) callback?.onPanelOpening(ActivePanelType.PORTRAIT_DIALER)
            dialerWrapper?.visibility = if (portraitDialerOpen) View.VISIBLE else View.INVISIBLE
        }

        dialerWrapper?.let { wrapper ->
            if (wrapper.childCount == 0) {
                val dialer = Dialer(context).apply {
                    initialize(
                        title = "Effect",
                        labels = (0..7).map { "$it" },
                        initialIndex = prefs.bokehStrength
                    ) { value, _ ->
                        prefs.bokehStrength = value.coerceIn(0, 7)
                        callback?.onBokehChanged(prefs.bokehEffect, prefs.bokehStrength)
                    }
                }
                wrapper.addView(dialer)
            }
        }
    }

    private fun bindProMode(root: View) {
        histogramView = root.findViewById<HistogramView>(R.id.histogram)?.apply {
            visibility = if (prefs.histogramEnabled) View.VISIBLE else View.INVISIBLE
        }
        collapsedPanel = root.findViewById<CollapsedPanelView>(R.id.collapsed_panel)?.apply {
            visibility = View.VISIBLE
        }
        proSliderContainer = root.findViewById<ViewStub>(R.id.pro_slider_container_stub)?.inflate() as? ProSliderContainerView
            ?: root.findViewById(R.id.pro_slider_container_stub)

        root.findViewById<DisplayOffButton>(R.id.display_off_button)?.apply {
            visibility = View.VISIBLE
            setOnDisplayOffClickListener {
                displayDimmed = !displayDimmed
                callback?.onDisplayOffToggled(displayDimmed)
            }
        }

        setupProSliders()
        refreshProCollapsedPanel()
    }

    private fun setupProSliders() {
        val container = proSliderContainer ?: return
        val exposureSlider = container.findViewById<FloatingContainerWidget>(R.id.exposure_slider)
        val shutterSlider = container.findViewById<FloatingContainerWidget>(R.id.shutter_speed_slider)
        val isoSlider = container.findViewById<FloatingContainerWidget>(R.id.iso_slider)
        val focusSlider = container.findViewById<FloatingContainerWidget>(R.id.focus_slider)
        val wbSlider = container.findViewById<FloatingContainerWidget>(R.id.wb_slider)

        val isoList = listOf(50, 100, 160, 200, 400, 800, 1600, 3200)
        val shutterListNs = listOf(
            250_000L, 500_000L, 1_000_000L, 2_000_000L, 4_000_000L,
            8_333_333L, 16_666_666L, 33_333_333L, 100_000_000L, 500_000_000L, 1_000_000_000L
        )

        attachSeekBar(isoSlider, isoList.size) { index ->
            proSettings = if (index == 0) proSettings.copy(iso = null) else proSettings.copy(iso = isoList[index - 1])
            refreshProCollapsedPanel()
            callback?.onProSettingsUpdated(proSettings)
        }
        attachSeekBar(shutterSlider, shutterListNs.size) { index ->
            proSettings = if (index == 0) proSettings.copy(shutterSpeedNs = null)
            else proSettings.copy(shutterSpeedNs = shutterListNs[index - 1])
            refreshProCollapsedPanel()
            callback?.onProSettingsUpdated(proSettings)
        }
        attachSeekBar(exposureSlider, 40) { index ->
            val ev = index - 20
            proSettings = proSettings.copy(evStep = ev)
            refreshProCollapsedPanel()
            callback?.onProSettingsUpdated(proSettings)
        }
        attachSeekBar(focusSlider, 20) { index ->
            val maxDist = currentProfile?.minFocusDistance ?: 10f
            val dist = if (index == 0) null else (index / 20f) * maxDist
            proSettings = proSettings.copy(focusDistance = dist)
            refreshProCollapsedPanel()
            callback?.onProSettingsUpdated(proSettings)
        }
        attachSeekBar(wbSlider, 16) { index ->
            val kelvin = if (index == 0) null else 2300 + ((index - 1) * 500)
            proSettings = proSettings.copy(wbKelvin = kelvin)
            refreshProCollapsedPanel()
            callback?.onProSettingsUpdated(proSettings)
        }
    }

    private fun attachSeekBar(wrapper: FloatingContainerWidget?, maxSteps: Int, onChange: (Int) -> Unit) {
        if (wrapper == null) return
        if (wrapper.childCount == 0) {
            val sb = SeekBar(context).apply {
                max = maxSteps
                progress = 0
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) onChange(progress)
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                })
            }
            wrapper.addView(sb)
        }
    }

    private fun refreshProCollapsedPanel() {
        val items = listOf(
            ProParam.ISO to (proSettings.iso?.toString() ?: "AUTO"),
            ProParam.SPEED to formatShutter(proSettings.shutterSpeedNs),
            ProParam.EV to String.format("%+.1f", proSettings.evStep * (currentProfile?.aeCompensationStep ?: 0.1f)),
            ProParam.FOCUS to if (proSettings.focusDistance == null) "AUTO" else "MF",
            ProParam.WB to (proSettings.wbKelvin?.let { "${it}K" } ?: "AUTO"),
            ProParam.RESET to "RESET",
        )
        collapsedPanel?.adapter = ProCollapsedAdapter(items, selectedProParam) { param ->
            if (param == ProParam.RESET) {
                proSettings = ProManualSettings()
                selectedProParam = null
                hideAllProSliders()
                refreshProCollapsedPanel()
                callback?.onProSettingsUpdated(proSettings)
            } else {
                selectedProParam = if (selectedProParam == param) null else param
                showProSliderFor(selectedProParam)
                refreshProCollapsedPanel()
            }
        }
    }

    private fun hideAllProSliders() {
        val c = proSliderContainer ?: return
        c.findViewById<View>(R.id.exposure_slider)?.visibility = View.INVISIBLE
        c.findViewById<View>(R.id.shutter_speed_slider)?.visibility = View.INVISIBLE
        c.findViewById<View>(R.id.iso_slider)?.visibility = View.INVISIBLE
        c.findViewById<View>(R.id.focus_slider)?.visibility = View.INVISIBLE
        c.findViewById<View>(R.id.wb_slider)?.visibility = View.INVISIBLE
    }

    private fun showProSliderFor(param: ProParam?) {
        hideAllProSliders()
        val c = proSliderContainer ?: return
        val targetId = when (param) {
            ProParam.EV -> R.id.exposure_slider
            ProParam.SPEED -> R.id.shutter_speed_slider
            ProParam.ISO -> R.id.iso_slider
            ProParam.FOCUS -> R.id.focus_slider
            ProParam.WB -> R.id.wb_slider
            else -> return
        }
        callback?.onPanelOpening(ActivePanelType.PRO_SLIDER)
        c.findViewById<View>(targetId)?.visibility = View.VISIBLE
    }

    private fun formatShutter(ns: Long?): String {
        if (ns == null) return "AUTO"
        if (ns >= 1_000_000_000L) return "${(ns / 1_000_000_000.0).roundToLong()}s"
        val denom = (1_000_000_000.0 / ns.coerceAtLeast(1L)).roundToLong()
        return "1/$denom"
    }

    private fun bindNightMode(root: View) {
        val selectIndicator = root.findViewById<NightSelectTimeIndicator>(R.id.night_select_time_indicator)
        selectIndicator?.visibility = View.VISIBLE
        selectIndicator?.selectMax(prefs.nightMaxCapture)
        selectIndicator?.setOnModeSelectedListener { isMax ->
            prefs.nightMaxCapture = isMax
            callback?.onNightModeMaxChanged(isMax)
        }
    }

    private fun bindPanoramaMode(root: View) {
        panoramaGuide = root.findViewById<PanoramaGuide>(R.id.panorama_guide)?.apply {
            visibility = View.VISIBLE
            guideBackground?.visibility = View.VISIBLE
            guideRect?.visibility = View.VISIBLE
        }
    }

    private fun bindFoodMode(root: View) {
        root.findViewById<ResizableRect>(R.id.effect_guide)?.visibility = View.VISIBLE
    }

    fun onHistogramBins(bins: IntArray) {
        if (prefs.histogramEnabled && (currentMode == ShootingMode.PRO || currentMode == ShootingMode.PRO_VIDEO)) {
            histogramView?.visibility = View.VISIBLE
            histogramView?.updateBins(bins)
        } else {
            histogramView?.visibility = View.INVISIBLE
        }
    }

    fun onFacesDetected(faces: List<RectF>) {
        naturalBlurView?.rectView?.setSubjectRect(faces.firstOrNull())
    }

    fun onZoomChanged(zoomRatio: Float, frame: Bitmap? = null) {
        zoomRocker?.setZoomValue(zoomRatio)
        if (currentMode == ShootingMode.PHOTO && zoomRatio >= 10f) {
            zoomMapView?.visibility = View.VISIBLE
            zoomMapView?.updatePreviewFrame(frame, zoomRatio)
        } else {
            zoomMapView?.visibility = View.INVISIBLE
        }
    }

    fun startRecordingTimer() {
        recordingIndicator?.start()
    }

    fun pauseRecordingTimer() {
        recordingIndicator?.pause()
    }

    fun resumeRecordingTimer() {
        recordingIndicator?.resume()
    }

    fun stopRecordingTimer() {
        recordingIndicator?.stop()
    }

    fun updatePanoramaStrip(bitmap: Bitmap?) {
        panoramaGuide?.updatePreviewStrip(bitmap)
    }

    fun flashNightCapture(seconds: Int) {
        nightFlashView?.showFlash()
        nightCountdown?.showSeconds(seconds)
    }

    fun hideNightCountdown() {
        nightCountdown?.hide()
    }

    private inner class ProCollapsedAdapter(
        private val items: List<Pair<ProParam, String>>,
        private val selected: ProParam?,
        private val onClick: (ProParam) -> Unit
    ) : RecyclerView.Adapter<ProCollapsedAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val title: StrokedTextView = view.findViewById(R.id.collapsed_item_title)
            val value: StrokedTextView = view.findViewById(R.id.collapsed_item_value)
            val resetIcon: View = view.findViewById(R.id.collapsed_reset_item)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.shooting_mode_pro_collapsed_panel_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val (param, valText) = items[position]
            val isReset = param == ProParam.RESET
            holder.resetIcon.visibility = if (isReset) View.VISIBLE else View.GONE
            holder.title.visibility = if (isReset) View.GONE else View.VISIBLE
            holder.value.visibility = if (isReset) View.GONE else View.VISIBLE
            holder.title.text = param.label
            holder.value.text = valText
            val isSel = param == selected
            val color = ContextCompat.getColor(
                context,
                if (isSel) R.color.pro_button_text_active else R.color.default_text_color
            )
            holder.title.setTextColor(color)
            holder.value.setTextColor(color)
            holder.itemView.setOnClickListener { onClick(param) }
        }

        override fun getItemCount(): Int = items.size
    }

    private inner class BokehAdapter(
        private val effects: List<BokehEffect>,
        private val onClick: (BokehEffect) -> Unit
    ) : RecyclerView.Adapter<BokehAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val anim: LottieAnimationView = view.findViewById(R.id.bokeh_effect_button)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.shooting_mode_portrait_bokeh_effect_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val effect = effects[position]
            val rawId = context.resources.getIdentifier(effect.rawResName, "raw", context.packageName)
            if (rawId != 0) {
                holder.anim.setAnimation(rawId)
            }
            holder.itemView.contentDescription = effect.label
            holder.itemView.setOnClickListener { onClick(effect) }
        }

        override fun getItemCount(): Int = effects.size
    }
}
