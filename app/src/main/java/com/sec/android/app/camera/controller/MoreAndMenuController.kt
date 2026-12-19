package com.sec.android.app.camera.controller

import android.content.Context
import android.util.Size
import android.view.LayoutInflater
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.sec.android.app.camera.data.CameraHardwareProfile
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.data.FilterPreset
import com.sec.android.app.camera.data.PhotoResolution
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.data.VideoFps
import com.sec.android.app.camera.data.VideoResolution
import com.sec.android.app.camera.layer.menu.MenuLayerView
import com.sec.android.app.camera.engine.CameraStreamSizeSelector
import com.sec.android.app.camera.layer.menu.effects.abstraction.FilterCenterFocusRecyclerView
import com.sec.android.app.camera.shootingmode.more.gridlist.MoreGridListView
import com.sec.android.app.camera.shootingmode.more.linearlist.MoreLinearListView

class MoreAndMenuController(
    private val context: Context,
    private val menuLayer: MenuLayerView,
    private val prefs: CameraPreferences,
) {
    interface Callback {
        fun onModeChosenFromMore(mode: ShootingMode)
        fun onPinnedModesUpdated()
        fun onVideoQualityUpdated(resolution: VideoResolution, fps: VideoFps)
        fun onPhotoResolutionUpdated(resolution: PhotoResolution)
        fun onFilterSelected(filter: FilterPreset)
        fun onPanelOpening(panel: ActivePanelType)
        fun onMenuClosed()
    }

    var callback: Callback? = null
    var isMenuShowing: Boolean = false
        private set

    private var activeMenuView: View? = null

    private fun clearMenuContainer() {
        activeMenuView?.animate()?.cancel()
        menuLayer.removeAllViews()
        activeMenuView = null
    }

    private fun beginMenu() {
        callback?.onPanelOpening(ActivePanelType.MENU_LAYER)
        clearMenuContainer()
    }

    fun dismissMenuImmediately() {
        activeMenuView?.animate()?.cancel()
        menuLayer.animate().cancel()
        menuLayer.removeAllViews()
        activeMenuView = null
        menuLayer.visibility = View.GONE
        isMenuShowing = false
    }

    private fun animateMenuIn(view: View) {
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = 26f * context.resources.displayMetrics.density
        view.scaleX = 0.98f
        view.scaleY = 0.98f
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(230L)
            .setInterpolator(DecelerateInterpolator(1.35f))
            .start()
    }

    fun closeMenu() {
        if (!isMenuShowing) return
        isMenuShowing = false
        val closingView = activeMenuView ?: menuLayer.getChildAt(0)
        if (closingView == null) {
            menuLayer.visibility = View.GONE
            callback?.onMenuClosed()
            return
        }

        closingView.animate().cancel()
        closingView.animate()
            .alpha(0f)
            .translationY(18f * context.resources.displayMetrics.density)
            .scaleX(0.985f)
            .scaleY(0.985f)
            .setDuration(155L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                menuLayer.removeView(closingView)
                if (activeMenuView === closingView) activeMenuView = null
                if (menuLayer.childCount == 0) menuLayer.visibility = View.GONE
                callback?.onMenuClosed()
            }
            .start()
    }

    fun showMoreModes() {
        beginMenu()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_shooting_mode_chooser_layout, menuLayer, false)
        (view.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
            params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            view.layoutParams = params
        }
        menuLayer.addView(view)
        activeMenuView = view
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true
        animateMenuIn(view)

        val gridList = view.findViewById<MoreGridListView>(R.id.more_grid_list_view)
        val linearList = view.findViewById<MoreLinearListView>(R.id.more_linear_list_view)
        val editBtn = view.findViewById<Button>(R.id.more_top_edit_button)
        val saveBtn = view.findViewById<Button>(R.id.more_top_save_button)
        val editLayout = view.findViewById<View>(R.id.more_top_edit_mode_layout)
        val normalLayout = view.findViewById<View>(R.id.more_top_normal_mode_layout)
        val dragArea = view.findViewById<View>(R.id.grid_drag_area)

        var editMode = false
        val pinnedIds = prefs.pinnedModes.toMutableList()
        editLayout?.visibility = View.GONE
        normalLayout?.visibility = View.VISIBLE
        gridList.visibility = View.VISIBLE
        linearList.visibility = if (pinnedIds.isEmpty()) View.GONE else View.VISIBLE
        dragArea?.visibility = View.GONE
        val allMoreModes = listOf(
            ShootingMode.PRO,
            ShootingMode.PRO_VIDEO,
            ShootingMode.NIGHT,
            ShootingMode.FOOD,
            ShootingMode.PANORAMA,
            ShootingMode.SLOW_MOTION,
            ShootingMode.HYPERLAPSE,
            ShootingMode.PORTRAIT_VIDEO,
            ShootingMode.DUAL_RECORDING,
        )

        fun refreshLists() {
            val linearModes = pinnedIds.mapNotNull { id -> ShootingMode.entries.firstOrNull { it.id == id } }
            val gridModes = if (editMode) {
                allMoreModes.filter { it.id !in pinnedIds }
            } else {
                allMoreModes
            }

            gridList.visibility = View.VISIBLE
            linearList.visibility = if (pinnedIds.isEmpty()) View.GONE else View.VISIBLE
            gridList.adapter = MoreGridAdapter(gridModes) { mode ->
                if (editMode) {
                    if (mode.id !in pinnedIds) {
                        pinnedIds.add(mode.id)
                        refreshLists()
                    }
                } else {
                    closeMenu()
                    callback?.onModeChosenFromMore(mode)
                }
            }
            linearList.adapter = MoreLinearAdapter(linearModes) { mode ->
                if (editMode && pinnedIds.size > 1) {
                    pinnedIds.remove(mode.id)
                    refreshLists()
                }
            }
        }

        editBtn?.setOnClickListener {
            editMode = true
            normalLayout?.animate()?.cancel()
            normalLayout?.animate()?.alpha(0f)?.setDuration(100L)?.withEndAction {
                normalLayout?.visibility = View.GONE
                editLayout?.apply {
                    visibility = View.VISIBLE
                    alpha = 0f
                    translationY = 8f
                    animate().alpha(1f).translationY(0f).setDuration(160L)
                        .setInterpolator(DecelerateInterpolator()).start()
                }
            }?.start()
            saveBtn?.visibility = View.VISIBLE
            dragArea?.visibility = View.VISIBLE
            refreshLists()
        }
        saveBtn?.setOnClickListener {
            editMode = false
            prefs.pinnedModes = pinnedIds
            editLayout?.animate()?.cancel()
            editLayout?.animate()?.alpha(0f)?.setDuration(100L)?.withEndAction {
                editLayout?.visibility = View.GONE
                normalLayout?.apply {
                    visibility = View.VISIBLE
                    alpha = 0f
                    animate().alpha(1f).setDuration(160L)
                        .setInterpolator(DecelerateInterpolator()).start()
                }
            }?.start()
            saveBtn?.visibility = View.INVISIBLE
            dragArea?.visibility = View.GONE
            callback?.onPinnedModesUpdated()
            refreshLists()
        }
        view.setOnClickListener {
            if (!editMode) closeMenu()
        }

        refreshLists()
    }

    fun showVideoResolutionMenu(profile: CameraHardwareProfile?) {
        beginMenu()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_video_resolution_chooser_menu, menuLayer, false)
        menuLayer.addView(view)
        activeMenuView = view
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true
        animateMenuIn(view)

        view.findViewById<ImageButton>(R.id.menu_close_button)?.setOnClickListener { closeMenu() }
        val sizeList = view.findViewById<RecyclerView>(R.id.size_list)
        val fpsList = view.findViewById<RecyclerView>(R.id.fps_list)
        val desc = view.findViewById<TextView>(R.id.video_description)
        sizeList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        fpsList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)

        val supportedSizes = VideoResolution.entries.filter { resolution ->
            profile?.let {
                CameraStreamSizeSelector.chooseVideoSize(
                    it.videoSizes,
                    Size(resolution.width, resolution.height),
                    16f / 9f
                ) != null
            } ?: (resolution != VideoResolution.UHD_8K)
        }
        val supportedFps = listOf(VideoFps.FPS_24, VideoFps.FPS_30, VideoFps.FPS_60).filter { option ->
            profile?.supportedFpsRanges?.let {
                CameraStreamSizeSelector.supportsFps(it, option.fps)
            } ?: (option != VideoFps.FPS_60)
        }

        fun bindAdapters() {
            desc?.text = "${prefs.videoResolution.width}x${prefs.videoResolution.height} @ ${prefs.videoFps.label} fps"
            sizeList?.adapter = SimplePillAdapter(
                supportedSizes.map { it.shortLabel to (it == prefs.videoResolution) }
            ) { index ->
                prefs.videoResolution = supportedSizes[index]
                callback?.onVideoQualityUpdated(prefs.videoResolution, prefs.videoFps)
                bindAdapters()
            }
            fpsList?.adapter = SimplePillAdapter(
                supportedFps.map { it.label to (it == prefs.videoFps) }
            ) { index ->
                prefs.videoFps = supportedFps[index]
                callback?.onVideoQualityUpdated(prefs.videoResolution, prefs.videoFps)
                bindAdapters()
            }
        }
        bindAdapters()
        view.setOnClickListener { closeMenu() }
    }

    fun showPhotoResolutionMenu(profile: CameraHardwareProfile?) {
        beginMenu()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_video_resolution_chooser_menu, menuLayer, false)
        menuLayer.addView(view)
        activeMenuView = view
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true
        animateMenuIn(view)

        view.findViewById<ImageButton>(R.id.menu_close_button)?.setOnClickListener { closeMenu() }
        view.findViewById<TextView>(R.id.menu_title)?.apply {
            text = "Photo resolution"
            contentDescription = text
        }
        view.findViewById<TextView>(R.id.video_size)?.text = "Photo size"
        view.findViewById<View>(R.id.video_speed)?.visibility = View.GONE
        view.findViewById<View>(R.id.video_speed_item)?.visibility = View.GONE

        val sizeList = view.findViewById<RecyclerView>(R.id.size_list)
        val desc = view.findViewById<TextView>(R.id.video_description)
        sizeList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)

        val maxMegapixels = profile?.maxMegapixels ?: PhotoResolution.STANDARD.targetMegapixels
        val supported = PhotoResolution.entries.filter {
            it == PhotoResolution.STANDARD || it.targetMegapixels <= maxMegapixels
        }
        val selected = supported.firstOrNull { it == prefs.photoResolution } ?: PhotoResolution.STANDARD
        if (selected != prefs.photoResolution) prefs.photoResolution = selected

        fun label(resolution: PhotoResolution): String {
            return if (resolution == PhotoResolution.STANDARD && maxMegapixels < resolution.targetMegapixels) {
                "Max ${maxMegapixels}M"
            } else {
                resolution.label
            }
        }

        fun bindAdapter() {
            desc?.text = "Photo output: ${label(prefs.photoResolution)}"
            sizeList?.adapter = SimplePillAdapter(
                supported.map { label(it) to (it == prefs.photoResolution) }
            ) { index ->
                prefs.photoResolution = supported[index]
                callback?.onPhotoResolutionUpdated(prefs.photoResolution)
                bindAdapter()
            }
        }
        bindAdapter()
        view.setOnClickListener { closeMenu() }
    }

    fun showFilterMenu() {
        beginMenu()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_effects_filter_list, menuLayer, false)
        menuLayer.addView(view)
        activeMenuView = view
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true
        animateMenuIn(view)

        // The bundled Samsung layout keeps this container INVISIBLE until its owner opens it.
        // This controller owns the floating filter panel, so explicitly reveal the real content.
        view.findViewById<View>(R.id.menu_effects_filter_list_container)?.visibility = View.VISIBLE

        val filterRecycler = view.findViewById<FilterCenterFocusRecyclerView>(R.id.list)
            ?: findRecyclerView(view)
        filterRecycler?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        filterRecycler?.adapter = FilterAdapter(FilterPreset.entries, prefs.activeFilter) { preset ->
            prefs.activeFilter = preset
            callback?.onFilterSelected(preset)
            closeMenu()
        }
        view.setOnClickListener { closeMenu() }
    }

    private fun findRecyclerView(root: View): RecyclerView? {
        if (root is RecyclerView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findRecyclerView(root.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun iconForMode(mode: ShootingMode): Int {
        return when (mode) {
            ShootingMode.PRO -> R.drawable.widget_ic_mode_pro
            ShootingMode.PRO_VIDEO -> R.drawable.widget_ic_mode_provideo
            ShootingMode.NIGHT -> R.drawable.widget_ic_mode_night
            ShootingMode.FOOD -> R.drawable.widget_ic_mode_food
            ShootingMode.PANORAMA -> R.drawable.widget_ic_mode_panorama
            ShootingMode.SLOW_MOTION -> R.drawable.widget_ic_mode_slowmo
            ShootingMode.HYPERLAPSE -> R.drawable.widget_ic_mode_hyperlapse
            ShootingMode.PORTRAIT_VIDEO -> R.drawable.widget_ic_mode_livefocusvideo
            ShootingMode.DUAL_RECORDING -> R.drawable.widget_ic_mode_dualrec
            ShootingMode.PORTRAIT -> R.drawable.widget_ic_mode_livefocus
            ShootingMode.VIDEO -> R.drawable.widget_ic_mode_video
            ShootingMode.PHOTO, ShootingMode.MORE -> R.drawable.widget_ic_mode_photo
        }
    }

    private inner class MoreGridAdapter(
        private val modes: List<ShootingMode>,
        private val onClick: (ShootingMode) -> Unit
    ) : RecyclerView.Adapter<MoreGridAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val icon: ImageView = view.findViewById(R.id.more_grid_list_icon)
            val text: TextView = view.findViewById(R.id.more_grid_list_text)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.more_grid_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val mode = modes[position]
            val titleRes = context.resources.getIdentifier(mode.titleResName, "string", context.packageName)
            holder.text.text = if (titleRes != 0) context.getString(titleRes) else mode.id
            holder.icon.setImageResource(iconForMode(mode))
            holder.itemView.setOnClickListener { onClick(mode) }
        }

        override fun getItemCount(): Int = modes.size
    }

    private inner class MoreLinearAdapter(
        private val modes: List<ShootingMode>,
        private val onClick: (ShootingMode) -> Unit
    ) : RecyclerView.Adapter<MoreLinearAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val text: TextView = view.findViewById(R.id.linear_item_text)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.more_linear_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val mode = modes[position]
            val titleRes = context.resources.getIdentifier(mode.titleResName, "string", context.packageName)
            holder.text.text = if (titleRes != 0) context.getString(titleRes) else mode.id
            holder.itemView.setOnClickListener { onClick(mode) }
        }

        override fun getItemCount(): Int = modes.size
    }

    private inner class SimplePillAdapter(
        private val items: List<Pair<String, Boolean>>,
        private val onClick: (Int) -> Unit
    ) : RecyclerView.Adapter<SimplePillAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val label: TextView = view.findViewById(R.id.video_resolution_list_item)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.video_resolution_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val (txt, selected) = items[position]
            holder.label.text = txt
            holder.label.isSelected = selected
            holder.label.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (selected) R.color.pro_button_text_active else R.color.default_text_color
                )
            )
            holder.itemView.setOnClickListener { onClick(position) }
        }

        override fun getItemCount(): Int = items.size
    }

    private inner class FilterAdapter(
        private val filters: List<FilterPreset>,
        private val active: FilterPreset,
        private val onClick: (FilterPreset) -> Unit
    ) : RecyclerView.Adapter<FilterAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val thumb: ImageView? = view.findViewById(R.id.filter_item_thumbnail)
            val dot: ImageView? = view.findViewById(R.id.filter_dot)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.filter_menu_sub_filter_list_item, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val preset = filters[position]
            holder.thumb?.setImageResource(R.drawable.watermark_bg)
            holder.dot?.visibility = if (preset == active) View.VISIBLE else View.INVISIBLE
            holder.itemView.contentDescription = preset.label
            holder.itemView.setOnClickListener { onClick(preset) }
        }

        override fun getItemCount(): Int = filters.size
    }
}
