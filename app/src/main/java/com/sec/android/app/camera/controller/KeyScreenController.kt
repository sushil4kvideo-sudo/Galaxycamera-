package com.sec.android.app.camera.controller

import android.content.Context
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Gravity
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.CrashReportStore
import com.sec.android.app.camera.data.AspectRatio
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.data.DiscoveredLens
import com.sec.android.app.camera.data.FlashMode
import com.sec.android.app.camera.data.LensRole
import com.sec.android.app.camera.data.PhotoResolution
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.data.TimerMode
import com.sec.android.app.camera.data.VideoFps
import com.sec.android.app.camera.data.VideoResolution
import com.sec.android.app.camera.layer.keyscreen.KeyScreenLayerView
import com.sec.android.app.camera.layer.keyscreen.centerbutton.CenterButtonView
import com.sec.android.app.camera.layer.keyscreen.indicator.IndicatorView
import com.sec.android.app.camera.layer.keyscreen.quicksetting.QuickSettingIndicatorList
import com.sec.android.app.camera.layer.keyscreen.quicksetting.QuickSettingMainList
import com.sec.android.app.camera.layer.keyscreen.quicksetting.QuickSettingView
import com.sec.android.app.camera.layer.keyscreen.shootingmodelist.ShootingModeListButton
import com.sec.android.app.camera.layer.keyscreen.shootingmodelist.ShootingModeListView
import com.sec.android.app.camera.layer.keyscreen.sidebutton.LeftButtonView
import com.sec.android.app.camera.layer.keyscreen.sidebutton.RightButtonView
import com.sec.android.app.camera.layer.keyscreen.zoom.ZoomView
import com.sec.android.app.camera.layer.keyscreen.zoom.lenslist.ZoomLensListView
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomLensShortcutListView
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomShortcutButton
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomShortcutListView
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomTextView
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomTickSlider
import com.sec.android.app.camera.widget.FloatingContainerWidget
import kotlin.math.abs

enum class QuickActionType {
    SETTINGS,
    FLASH,
    TIMER,
    ASPECT_RATIO,
    VIDEO_QUALITY,
    PHOTO_RESOLUTION,
    MOTION_PHOTO,
    FILTERS,
    SUPER_STEADY,
    HISTOGRAM,
}

data class QuickSettingItem(
    val type: QuickActionType,
    val iconRes: Int,
    val label: String,
    val active: Boolean = false,
)

class KeyScreenController(
    private val context: Context,
    private val keyScreen: KeyScreenLayerView,
    private val prefs: CameraPreferences,
) {
    interface Callback {
        fun onShutterPressed()
        fun onShutterLongPressed()
        fun onStopRecordingPressed()
        fun onPauseResumeRecordingPressed()
        fun onCaptureSnapshotPressed()
        fun onSwitchCameraPressed()
        fun onGalleryPressed()
        fun onModeSelected(mode: ShootingMode)
        fun onLensSelected(lens: DiscoveredLens)
        fun onZoomChanged(zoomRatio: Float)
        fun onOpenSettingsPressed()
        fun onOpenVideoResolutionMenu()
        fun onOpenPhotoResolutionMenu()
        fun onOpenFilterMenu()
        fun onQuickSettingChanged()
    }

    var callback: Callback? = null

    val centerButton: CenterButtonView = keyScreen.findViewById(R.id.center_button)
    val leftButton: LeftButtonView = keyScreen.findViewById(R.id.left_button)
    val rightButton: RightButtonView = keyScreen.findViewById(R.id.right_button)
    val indicatorView: IndicatorView = keyScreen.findViewById(R.id.indicator)
    val shootingModeList: ShootingModeListView = keyScreen.findViewById(R.id.shooting_mode_list)

    private val quickSettingView: QuickSettingView? = keyScreen.inflateQuickSetting()
    private val zoomView: ZoomView? = keyScreen.inflateZoom()

    private var quickExpanded = false
    private var quickEntryBtn: View? = quickSettingView?.findViewById(R.id.quick_setting_entry_button)
    private var quickCloseBtn: View? = quickSettingView?.findViewById(R.id.quick_setting_close_button)
    private var quickListArea: View? = quickSettingView?.findViewById(R.id.quick_setting_list_area)
    private var quickMainList: QuickSettingMainList? = quickSettingView?.findViewById(R.id.quick_setting_main_list)
    private var quickIndicatorList: QuickSettingIndicatorList? = quickSettingView?.findViewById(R.id.quick_setting_indicator_list)
    private var quickIndicatorArea: View? = quickSettingView?.findViewById(R.id.quick_setting_indicator_list_area)

    private var zoomTextView: ZoomTextView? = zoomView?.findViewById(R.id.zoom_text_view)
    private var zoomLensList: ZoomLensListView? = zoomView?.findViewById(R.id.zoom_button_list)
    private var zoomLensLayout: View? = zoomView?.findViewById(R.id.zoom_button_list_layout)
    private var zoomSliderLayout: View? = zoomView?.findViewById(R.id.slider_layout)
    private var zoomSliderWrapper: FloatingContainerWidget? = zoomView?.findViewById(R.id.slider_wrapper_view)
    private var zoomShortcutList: ZoomShortcutListView? = zoomView?.findViewById(R.id.shortcut_list)
    private var zoomTickSlider: ZoomTickSlider? = null

    private var modeListBasePaddingLeft: Int = 0
    private var modeListBasePaddingRight: Int = 0
    private var displayedModes: List<ShootingMode> = emptyList()
    private var currentMode: ShootingMode = ShootingMode.PHOTO
    private var currentLenses: List<DiscoveredLens> = emptyList()
    private var activeCameraId: String? = null
    private var currentZoomRatio: Float = 1.0f
    private var maxZoomLimit: Float = 10.0f
    private var minZoomLimit: Float = 0.6f
    private var isZoomSliderVisible = false

    init {
        setupBottomButtons()
        setupShootingModeList()
        setupQuickSettings()
        setupZoomBar()
    }

    private fun setupBottomButtons() {
        centerButton.normalButton.setOnClickListener {
            centerButton.animateCaptureBounce()
            callback?.onShutterPressed()
        }
        centerButton.normalButton.setOnLongClickListener {
            callback?.onShutterLongPressed()
            true
        }
        centerButton.stopButton.setOnClickListener {
            callback?.onStopRecordingPressed()
        }
        centerButton.pauseButton.setOnClickListener {
            callback?.onPauseResumeRecordingPressed()
        }
        leftButton.button.setOnClickListener {
            callback?.onGalleryPressed()
        }
        rightButton.switchCameraButton.setOnClickListener {
            rightButton.animateFlip()
            callback?.onSwitchCameraPressed()
        }
        rightButton.snapshotButton.setOnClickListener {
            callback?.onCaptureSnapshotPressed()
        }
    }

    private fun setupShootingModeList() {
        shootingModeList.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        shootingModeList.clipToPadding = false
        modeListBasePaddingLeft = shootingModeList.paddingLeft
        modeListBasePaddingRight = shootingModeList.paddingRight
        val modeSpacing = (6f * context.resources.displayMetrics.density).toInt()
        shootingModeList.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(
                outRect: android.graphics.Rect,
                view: View,
                parent: RecyclerView,
                state: RecyclerView.State
            ) {
                outRect.left = modeSpacing
                outRect.right = modeSpacing
            }
        })
        shootingModeList.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            centerModeBarWhenAllItemsFit()
        }
        reloadShootingModeBar()
    }

    /**
     * The source camera UI assumes a wider viewport. With wrap-content labels the RecyclerView
     * naturally packs all modes against the left edge. Center the entire row on phone-sized
     * viewports, while preserving normal horizontal scrolling when the user pins many modes.
     */
    private fun centerModeBarWhenAllItemsFit() {
        shootingModeList.post {
            val itemCount = shootingModeList.adapter?.itemCount ?: return@post
            if (itemCount == 0) return@post

            if (shootingModeList.childCount != itemCount) {
                if (shootingModeList.paddingLeft != modeListBasePaddingLeft ||
                    shootingModeList.paddingRight != modeListBasePaddingRight
                ) {
                    shootingModeList.setPadding(
                        modeListBasePaddingLeft,
                        shootingModeList.paddingTop,
                        modeListBasePaddingRight,
                        shootingModeList.paddingBottom
                    )
                }
                return@post
            }

            var contentWidth = 0
            val layoutManager = shootingModeList.layoutManager ?: return@post
            for (index in 0 until shootingModeList.childCount) {
                val child = shootingModeList.getChildAt(index) ?: continue
                contentWidth += layoutManager.getDecoratedMeasuredWidth(child)
            }

            val availableWidth = shootingModeList.width - modeListBasePaddingLeft - modeListBasePaddingRight
            val extraSidePadding = ((availableWidth - contentWidth) / 2).coerceAtLeast(0)
            val targetLeft = modeListBasePaddingLeft + extraSidePadding
            val targetRight = modeListBasePaddingRight + extraSidePadding
            if (shootingModeList.paddingLeft != targetLeft || shootingModeList.paddingRight != targetRight) {
                shootingModeList.setPadding(
                    targetLeft,
                    shootingModeList.paddingTop,
                    targetRight,
                    shootingModeList.paddingBottom
                )
            }
        }
    }

    fun reloadShootingModeBar() {
        val pinned = prefs.pinnedModes.mapNotNull { id ->
            ShootingMode.entries.firstOrNull { it.id == id }
        }.ifEmpty {
            listOf(ShootingMode.PORTRAIT, ShootingMode.PHOTO, ShootingMode.VIDEO)
        }
        displayedModes = pinned + ShootingMode.MORE
        shootingModeList.adapter = ShootingModeBarAdapter(displayedModes) { mode ->
            callback?.onModeSelected(mode)
        }
        centerModeBarWhenAllItemsFit()
    }

    fun setSelectedMode(mode: ShootingMode) {
        currentMode = mode
        centerButton.setVideoStandby(mode.isVideoMode)
        rightButton.setRecordingMode(false)
        (shootingModeList.adapter as? ShootingModeBarAdapter)?.setSelected(mode)
        val pos = displayedModes.indexOf(mode)
        if (pos >= 0) {
            shootingModeList.smoothScrollToPosition(pos)
        }
        zoomView?.visibility = if (mode == ShootingMode.PANORAMA || mode == ShootingMode.MORE) {
            View.INVISIBLE
        } else {
            View.VISIBLE
        }
        refreshQuickSettings()
    }

    private fun setupQuickSettings() {
        quickIndicatorList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        quickMainList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)

        // The floating six-dot entry is a child of quick_setting_list_area. Keep the
        // host visible while swapping the entry and the expanded actions list.
        quickSettingView?.visibility = View.VISIBLE
        quickListArea?.visibility = View.VISIBLE
        quickMainList?.visibility = View.INVISIBLE
        quickCloseBtn?.visibility = View.INVISIBLE
        quickEntryBtn?.visibility = View.VISIBLE
        quickIndicatorArea?.visibility = View.VISIBLE

        quickEntryBtn?.setOnClickListener { setQuickPanelExpanded(true) }
        quickCloseBtn?.setOnClickListener { setQuickPanelExpanded(false) }
        refreshQuickSettings()
    }

    fun collapseQuickPanel() {
        setQuickPanelExpanded(false)
    }

    fun setQuickPanelExpanded(expanded: Boolean) {
        if (quickExpanded == expanded) return
        quickExpanded = expanded
        val offset = 22f * context.resources.displayMetrics.density
        quickListArea?.visibility = View.VISIBLE

        if (expanded) {
            quickEntryBtn?.animate()?.cancel()
            quickEntryBtn?.visibility = View.GONE
            quickMainList?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                translationX = offset
                animate().alpha(1f).translationX(0f)
                    .setDuration(210L)
                    .setInterpolator(DecelerateInterpolator(1.3f))
                    .start()
            }
            quickCloseBtn?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                scaleX = 0.82f
                scaleY = 0.82f
                animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(190L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            quickIndicatorArea?.let { area ->
                area.animate().cancel()
                area.animate().alpha(0f).setDuration(120L).withEndAction {
                    area.visibility = View.INVISIBLE
                }.start()
            }
        } else {
            quickMainList?.let { list ->
                list.animate().cancel()
                list.animate().alpha(0f).translationX(offset).setDuration(140L).withEndAction {
                    list.visibility = View.INVISIBLE
                    list.translationX = 0f
                }.start()
            }
            quickCloseBtn?.let { close ->
                close.animate().cancel()
                close.animate().alpha(0f).scaleX(0.82f).scaleY(0.82f)
                    .setDuration(130L).withEndAction {
                        close.visibility = View.INVISIBLE
                        close.alpha = 1f
                        close.scaleX = 1f
                        close.scaleY = 1f
                    }.start()
            }
            quickEntryBtn?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                scaleX = 0.82f
                scaleY = 0.82f
                animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(190L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            quickIndicatorArea?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                animate().alpha(1f).setDuration(180L).start()
            }
        }
    }

    fun refreshQuickSettings() {
        val items = buildQuickItemsForMode(currentMode)
        val adapter = QuickSettingAdapter(items) { item ->
            handleQuickAction(item.type)
        }
        quickIndicatorList?.adapter = QuickSettingAdapter(items.take(5)) { item ->
            if (item.type == QuickActionType.SETTINGS) {
                callback?.onOpenSettingsPressed()
            } else {
                handleQuickAction(item.type)
            }
        }
        quickMainList?.adapter = adapter
        updateTopIndicators()
    }

    private fun buildQuickItemsForMode(mode: ShootingMode): List<QuickSettingItem> {
        val flashIcon = when (prefs.flashMode) {
            FlashMode.OFF -> R.drawable.camera_quick_ic_flash_off
            FlashMode.AUTO -> R.drawable.camera_quick_ic_flash_auto_on
            FlashMode.ON -> R.drawable.camera_quick_ic_flash_normal_on
        }
        val timerIcon = when (prefs.timerMode) {
            TimerMode.OFF -> R.drawable.camera_quick_ic_timer_off
            TimerMode.SEC_2 -> R.drawable.camera_quick_ic_timer_2_on
            TimerMode.SEC_5 -> R.drawable.camera_quick_ic_timer_5_on
            TimerMode.SEC_10 -> R.drawable.camera_quick_ic_timer_10_on
        }
        val ratioIcon = when (prefs.aspectRatio) {
            AspectRatio.RATIO_3_4 -> R.drawable.camera_quick_ic_ratio_3v4
            AspectRatio.RATIO_9_16 -> R.drawable.camera_quick_ic_ratio_16v9
            AspectRatio.RATIO_1_1 -> R.drawable.camera_quick_ic_ratio_1v1
            AspectRatio.RATIO_FULL -> R.drawable.camera_quick_ic_ratio_full
        }
        val motionIcon = if (prefs.motionPhotoEnabled) {
            R.drawable.camera_quick_ic_motion_photo_on_on
        } else {
            R.drawable.camera_quick_ic_motion_photo_off_off
        }
        val photoResIcon = when (prefs.photoResolution) {
            PhotoResolution.STANDARD -> R.drawable.camera_quick_ic_resolution_12
            PhotoResolution.HIGH_24M -> R.drawable.camera_quick_ic_resolution_24
            PhotoResolution.HIGH_50M -> R.drawable.camera_quick_ic_resolution_50
            PhotoResolution.HIGH_200M -> R.drawable.camera_quick_ic_resolution_200
        }
        val videoResIcon = when (prefs.videoResolution) {
            VideoResolution.HD_720P -> R.drawable.camera_quick_ic_motion_hd30
            VideoResolution.FHD_1080P -> if (prefs.videoFps == VideoFps.FPS_60) R.drawable.camera_quick_ic_motion_fhd60_on else R.drawable.camera_quick_ic_motion_fhd30
            VideoResolution.UHD_4K -> if (prefs.videoFps == VideoFps.FPS_60) R.drawable.camera_quick_ic_motion_uhd60_on else R.drawable.camera_quick_ic_motion_uhd30
            VideoResolution.UHD_8K -> R.drawable.camera_quick_ic_motion_8k_30_on
        }

        val list = mutableListOf(
            QuickSettingItem(QuickActionType.SETTINGS, R.drawable.camera_quick_ic_setting, "Settings", false),
            QuickSettingItem(QuickActionType.FLASH, flashIcon, "Flash", prefs.flashMode != FlashMode.OFF),
        )
        if (!mode.isVideoMode) {
            list.add(QuickSettingItem(QuickActionType.TIMER, timerIcon, "Timer", prefs.timerMode != TimerMode.OFF))
        }
        list.add(QuickSettingItem(QuickActionType.ASPECT_RATIO, ratioIcon, prefs.aspectRatio.label, true))
        if (mode.isVideoMode) {
            list.add(QuickSettingItem(QuickActionType.VIDEO_QUALITY, videoResIcon, "${prefs.videoResolution.shortLabel} ${prefs.videoFps.label}", true))
            list.add(
                QuickSettingItem(
                    QuickActionType.SUPER_STEADY,
                    R.drawable.camera_quick_ic_uhd_on,
                    "Steady",
                    prefs.superSteadyEnabled
                )
            )
        } else {
            list.add(QuickSettingItem(QuickActionType.PHOTO_RESOLUTION, photoResIcon, prefs.photoResolution.label, true))
            list.add(QuickSettingItem(QuickActionType.MOTION_PHOTO, motionIcon, "Motion", prefs.motionPhotoEnabled))
        }
        list.add(QuickSettingItem(QuickActionType.FILTERS, R.drawable.camera_quick_ic_effect, "Filters", prefs.activeFilter.ordinal != 0))
        if (mode == ShootingMode.PRO || mode == ShootingMode.PRO_VIDEO) {
            list.add(QuickSettingItem(QuickActionType.HISTOGRAM, R.drawable.camera_pro_mode_ic_histogram_bg, "Histogram", prefs.histogramEnabled))
        }
        return list
    }

    private fun handleQuickAction(type: QuickActionType) {
        when (type) {
            QuickActionType.SETTINGS -> {
                collapseQuickPanel()
                callback?.onOpenSettingsPressed()
            }
            QuickActionType.FLASH -> {
                val next = FlashMode.entries[(prefs.flashMode.ordinal + 1) % FlashMode.entries.size]
                prefs.flashMode = next
                refreshQuickSettings()
                callback?.onQuickSettingChanged()
            }
            QuickActionType.TIMER -> {
                val next = TimerMode.entries[(prefs.timerMode.ordinal + 1) % TimerMode.entries.size]
                prefs.timerMode = next
                refreshQuickSettings()
                callback?.onQuickSettingChanged()
            }
            QuickActionType.ASPECT_RATIO -> {
                val next = AspectRatio.entries[(prefs.aspectRatio.ordinal + 1) % AspectRatio.entries.size]
                prefs.aspectRatio = next
                refreshQuickSettings()
                callback?.onQuickSettingChanged()
            }
            QuickActionType.VIDEO_QUALITY -> {
                collapseQuickPanel()
                callback?.onOpenVideoResolutionMenu()
            }
            QuickActionType.PHOTO_RESOLUTION -> {
                collapseQuickPanel()
                callback?.onOpenPhotoResolutionMenu()
            }
            QuickActionType.MOTION_PHOTO -> {
                prefs.motionPhotoEnabled = !prefs.motionPhotoEnabled
                refreshQuickSettings()
                callback?.onQuickSettingChanged()
            }
            QuickActionType.FILTERS -> {
                collapseQuickPanel()
                callback?.onOpenFilterMenu()
            }
            QuickActionType.SUPER_STEADY -> {
                prefs.superSteadyEnabled = !prefs.superSteadyEnabled
                refreshQuickSettings()
                callback?.onQuickSettingChanged()
            }
            QuickActionType.HISTOGRAM -> {
                prefs.histogramEnabled = !prefs.histogramEnabled
                refreshQuickSettings()
                callback?.onQuickSettingChanged()
            }
        }
    }

    private fun updateTopIndicators() {
        val rawText = if (prefs.rawFileEnabled && currentMode == ShootingMode.PRO) "RAW" else null
        indicatorView.setRawLabel(rawText)
        indicatorView.setHdrLabel(if (prefs.heifEnabled) "HEIF" else null)
        indicatorView.setAeAfLocked(false)
    }

    private fun setupZoomBar() {
        zoomLensList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        zoomShortcutList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        zoomSliderLayout?.apply {
            visibility = View.GONE
            alpha = 0f
        }
        zoomShortcutList?.apply {
            visibility = View.INVISIBLE
            alpha = 0f
        }

        // Inflate the bundled Samsung slider XML. A bare ZoomTickSlider(context) has
        // no tick_slider_layout child, so it cannot render the original tick marks.
        zoomSliderWrapper?.let { wrapper ->
            if (wrapper.childCount == 0) {
                val slider = LayoutInflater.from(context).inflate(
                    R.layout.zoom_tick_slider, wrapper, false
                ) as ZoomTickSlider
                slider.layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                )
                slider.onZoomRatioSelected = { z ->
                    setZoomDisplay(z)
                    callback?.onZoomChanged(z)
                }
                wrapper.addView(slider)
                zoomTickSlider = slider
            } else {
                zoomTickSlider = wrapper.getChildAt(0) as? ZoomTickSlider
            }
        }

        zoomTextView?.setOnClickListener { toggleZoomSlider(!isZoomSliderVisible) }
        zoomLensLayout?.setOnLongClickListener {
            toggleZoomSlider(true)
            true
        }
    }

    fun toggleZoomSlider(show: Boolean) {
        if (isZoomSliderVisible == show) return
        isZoomSliderVisible = show
        val offset = 12f * context.resources.displayMetrics.density

        if (show) {
            zoomSliderLayout?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                translationY = offset
                animate().alpha(1f).translationY(0f)
                    .setDuration(190L)
                    .setInterpolator(DecelerateInterpolator(1.2f))
                    .start()
            }
            zoomLensLayout?.let { lensLayout ->
                lensLayout.animate().cancel()
                lensLayout.animate().alpha(0f).setDuration(130L).withEndAction {
                    lensLayout.visibility = View.INVISIBLE
                }.start()
            }
            zoomShortcutList?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                translationY = offset * 0.65f
                animate().alpha(1f).translationY(0f)
                    .setDuration(190L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        } else {
            zoomSliderLayout?.let { sliderLayout ->
                sliderLayout.animate().cancel()
                sliderLayout.animate().alpha(0f).translationY(offset)
                    .setDuration(140L).withEndAction {
                        sliderLayout.visibility = View.GONE
                        sliderLayout.translationY = 0f
                    }.start()
            }
            zoomLensLayout?.apply {
                animate().cancel()
                visibility = View.VISIBLE
                alpha = 0f
                animate().alpha(1f).setDuration(180L).start()
            }
            zoomShortcutList?.let { shortcuts ->
                shortcuts.animate().cancel()
                shortcuts.animate().alpha(0f).translationY(offset * 0.65f)
                    .setDuration(130L).withEndAction {
                        shortcuts.visibility = View.INVISIBLE
                        shortcuts.translationY = 0f
                    }.start()
            }
        }
    }

    fun bindHardwareProfile(profile: CameraHardwareProfile) {
        activeCameraId = profile.cameraId
        minZoomLimit = profile.zoomRange.lower
        maxZoomLimit = profile.zoomRange.upper.coerceAtLeast(1.0f)
        currentLenses = profile.discoveredRearLenses
        zoomTickSlider?.setRange(minZoomLimit, maxZoomLimit)

        // Only real camera IDs / HAL-advertised sub-1x modes appear as lens pills.
        // Digital zoom ratios remain in the zoom slider and are not mislabeled as optical lenses.
        zoomLensList?.adapter = ZoomLensAdapter(currentLenses, currentZoomRatio, profile.cameraId) { lens ->
            setZoomDisplay(lens.zoomRatio)
            callback?.onLensSelected(lens)
        }

        val shortcuts = buildList {
            if (minZoomLimit < 1.0f) add(minZoomLimit)
            add(1.0f)
            if (maxZoomLimit >= 2.0f) add(2.0f)
            if (maxZoomLimit >= 3.0f) add(3.0f)
            if (maxZoomLimit >= 5.0f) add(5.0f)
            if (maxZoomLimit >= 10.0f) add(10.0f)
            if (maxZoomLimit >= 20.0f) add(20.0f)
            if (maxZoomLimit >= 30.0f) add(30.0f)
            if (maxZoomLimit >= 100.0f) add(100.0f)
        }.distinct()
        zoomShortcutList?.adapter = ZoomShortcutAdapter(shortcuts) { z ->
            setZoomDisplay(z)
            callback?.onZoomChanged(z)
        }
        setZoomDisplay(currentZoomRatio.coerceIn(minZoomLimit, maxZoomLimit))
    }

    fun setZoomDisplay(zoomRatio: Float) {
        currentZoomRatio = zoomRatio
        val text = if (zoomRatio < 10f && abs(zoomRatio - zoomRatio.toInt()) > 0.05f) {
            String.format("%.1fx", zoomRatio)
        } else {
            "${zoomRatio.toInt().coerceAtLeast(1)}x"
        }
        zoomTextView?.setZoomText(text)
        (zoomLensList?.adapter as? ZoomLensAdapter)?.updateSelectedZoom(zoomRatio, activeCameraId)
    }

    fun updateThumbnail(bitmap: Bitmap?) {
        leftButton.setThumbnail(bitmap)
    }

    fun setRecordingUi(recording: Boolean, paused: Boolean = false) {
        centerButton.setRecordingActive(recording, paused)
        rightButton.setRecordingMode(recording)
        shootingModeList.visibility = if (recording) View.INVISIBLE else View.VISIBLE
        quickSettingView?.visibility = if (recording) View.INVISIBLE else View.VISIBLE
    }

    private inner class ShootingModeBarAdapter(
        private val items: List<ShootingMode>,
        private val onClick: (ShootingMode) -> Unit
    ) : RecyclerView.Adapter<ShootingModeBarAdapter.VH>() {

        private var selectedMode: ShootingMode = ShootingMode.PHOTO

        fun setSelected(mode: ShootingMode) {
            selectedMode = mode
            notifyDataSetChanged()
        }

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val btn: ShootingModeListButton = view.findViewById(R.id.shooting_mode_item_button)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.key_screen_shooting_mode_shortcut_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val mode = items[position]
            val resId = context.resources.getIdentifier(mode.titleResName, "string", context.packageName)
            holder.btn.text = if (resId != 0) context.getString(resId).uppercase() else mode.id
            val isSelected = mode == selectedMode
            holder.btn.isSelected = isSelected
            holder.btn.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isSelected) R.color.pro_button_text_active else R.color.shooting_mode_text_color
                )
            )
            holder.btn.animate().cancel()
            holder.btn.scaleX = if (isSelected) 1.04f else 1f
            holder.btn.scaleY = if (isSelected) 1.04f else 1f
            holder.btn.animate()
                .scaleX(if (isSelected) 1.04f else 1f)
                .scaleY(if (isSelected) 1.04f else 1f)
                .setDuration(160L)
                .setInterpolator(DecelerateInterpolator())
                .start()

            // The Samsung row contains a second, full-ratio text button layered over the
            // standard label. Both are real clickable Button subclasses; wiring only the first
            // leaves taps landing on the top layer with no action, so Photo appears stuck.
            val selectMode = View.OnClickListener {
                CrashReportStore.recordEvent(context, "Mode row selected: ${mode.id}")
                onClick(mode)
            }
            holder.btn.setOnClickListener(selectMode)
            holder.itemView.findViewById<View>(R.id.shooting_mode_item_button_full)
                ?.setOnClickListener(selectMode)
            holder.itemView.setOnClickListener(selectMode)
        }

        override fun getItemCount(): Int = items.size
    }

    private inner class QuickSettingAdapter(
        private val items: List<QuickSettingItem>,
        private val onClick: (QuickSettingItem) -> Unit
    ) : RecyclerView.Adapter<QuickSettingAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val image: ImageView = view.findViewById(R.id.quick_setting_button_image)
            val label: TextView = view.findViewById(R.id.indicator_button_text)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.key_screen_quick_setting_button, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.image.setImageResource(item.iconRes)
            holder.image.isSelected = item.active
            holder.label.text = ""
            holder.itemView.contentDescription = item.label
            holder.itemView.setOnClickListener { onClick(item) }
        }

        override fun getItemCount(): Int = items.size
    }

    private inner class ZoomLensAdapter(
        private val lenses: List<DiscoveredLens>,
        private var activeZoom: Float,
        private var activeCameraId: String,
        private val onClick: (DiscoveredLens) -> Unit
    ) : RecyclerView.Adapter<ZoomLensAdapter.VH>() {

        fun updateSelectedZoom(z: Float, cameraId: String?) {
            activeZoom = z
            if (cameraId != null) activeCameraId = cameraId
            notifyDataSetChanged()
        }

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val button: com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomLensTextButton =
                view as com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomLensTextButton
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.zoom_lens_text_button, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val lens = lenses[position]
            val closestForCamera = lenses
                .filter { it.cameraId == activeCameraId }
                .minByOrNull { abs(it.zoomRatio - activeZoom) }
            val closest = lens.cameraId == activeCameraId && closestForCamera == lens
            holder.button.bind(lens.label, closest)
            holder.itemView.contentDescription = "${lens.label}x zoom"
            holder.itemView.setOnClickListener { onClick(lens) }
        }

        override fun getItemCount(): Int = lenses.size
    }

    private inner class ZoomShortcutAdapter(
        private val values: List<Float>,
        private val onClick: (Float) -> Unit
    ) : RecyclerView.Adapter<ZoomShortcutAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val button: ZoomShortcutButton = view.findViewById(R.id.zoomItem)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.key_screen_zoom_shortcut_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val v = values[position]
            val label = if (v < 1f) String.format("%.1fx", v) else "${v.toInt()}x"
            val btn = holder.button.findViewById<Button>(R.id.button)
            btn?.text = label
            btn?.setOnClickListener { onClick(v) }
        }

        override fun getItemCount(): Int = values.size
    }
}
