package com.sec.android.app.camera.controller

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.data.VideoFps
import com.sec.android.app.camera.data.VideoResolution
import com.sec.android.app.camera.layer.menu.MenuLayerView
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
        fun onFilterSelected(filter: FilterPreset)
        fun onMenuClosed()
    }

    var callback: Callback? = null
    var isMenuShowing: Boolean = false
        private set

    fun closeMenu() {
        menuLayer.removeAllViews()
        menuLayer.visibility = View.GONE
        isMenuShowing = false
        callback?.onMenuClosed()
    }

    fun showMoreModes() {
        menuLayer.removeAllViews()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_shooting_mode_chooser_layout, menuLayer, false)
        menuLayer.addView(view)
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true

        val gridList = view.findViewById<MoreGridListView>(R.id.more_grid_list_view)
        val linearList = view.findViewById<MoreLinearListView>(R.id.more_linear_list_view)
        val editBtn = view.findViewById<Button>(R.id.more_top_edit_button)
        val saveBtn = view.findViewById<Button>(R.id.more_top_save_button)
        val editLayout = view.findViewById<View>(R.id.more_top_edit_mode_layout)
        val normalLayout = view.findViewById<View>(R.id.more_top_normal_mode_layout)
        val dragArea = view.findViewById<View>(R.id.grid_drag_area)

        var editMode = false
        val pinnedIds = prefs.pinnedModes.toMutableList()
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
            normalLayout?.visibility = View.GONE
            editLayout?.visibility = View.VISIBLE
            dragArea?.visibility = View.VISIBLE
            refreshLists()
        }
        saveBtn?.setOnClickListener {
            editMode = false
            prefs.pinnedModes = pinnedIds
            normalLayout?.visibility = View.VISIBLE
            editLayout?.visibility = View.GONE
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
        menuLayer.removeAllViews()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_video_resolution_chooser_menu, menuLayer, false)
        menuLayer.addView(view)
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true

        view.findViewById<ImageButton>(R.id.menu_close_button)?.setOnClickListener { closeMenu() }
        val sizeList = view.findViewById<RecyclerView>(R.id.size_list)
        val fpsList = view.findViewById<RecyclerView>(R.id.fps_list)
        val desc = view.findViewById<TextView>(R.id.video_description)

        sizeList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        fpsList?.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)

        val supportedSizes = VideoResolution.entries.filter { res ->
            profile?.videoSizes?.any { it.width >= res.width && it.height >= res.height }
                ?: (res != VideoResolution.UHD_8K)
        }
        val supportedFps = listOf(VideoFps.FPS_24, VideoFps.FPS_30, VideoFps.FPS_60).filter { f ->
            profile?.supportedFpsRanges?.any { it.upper >= f.fps } ?: (f != VideoFps.FPS_60)
        }

        fun updateSummary() {
            desc?.text = "${prefs.videoResolution.width}x${prefs.videoResolution.height} @ ${prefs.videoFps.label} fps"
        }

        sizeList?.adapter = SimplePillAdapter(
            supportedSizes.map { it.shortLabel to (it == prefs.videoResolution) }
        ) { idx ->
            prefs.videoResolution = supportedSizes[idx]
            callback?.onVideoQualityUpdated(prefs.videoResolution, prefs.videoFps)
            showVideoResolutionMenu(profile)
        }

        fpsList?.adapter = SimplePillAdapter(
            supportedFps.map { it.label to (it == prefs.videoFps) }
        ) { idx ->
            prefs.videoFps = supportedFps[idx]
            callback?.onVideoQualityUpdated(prefs.videoResolution, prefs.videoFps)
            showVideoResolutionMenu(profile)
        }
        updateSummary()
    }

    fun showFilterMenu() {
        menuLayer.removeAllViews()
        val view = LayoutInflater.from(context)
            .inflate(R.layout.menu_effects_filter_list, menuLayer, false)
        menuLayer.addView(view)
        menuLayer.visibility = View.VISIBLE
        isMenuShowing = true

        val filterRecycler = view.findViewById<FilterCenterFocusRecyclerView>(R.id.filter_list)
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
