package com.example

import android.content.Context
import android.content.Intent
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.util.Size
import android.util.Range
import com.sec.android.app.camera.shootingmode.common.zoomrocker.ZoomRockerView
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import com.sec.android.app.camera.data.AspectRatio
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.data.ShootingMode
import com.sec.android.app.camera.controller.MoreAndMenuController
import com.sec.android.app.camera.layer.menu.MenuLayerView
import com.sec.android.app.camera.shootingmode.more.gridlist.MoreGridListView
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomLensShortcutButton
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomLensTextButton
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomTickSlider
import com.sec.android.app.camera.layer.keyscreen.zoom.widget.ZoomLensShortcutListView
import com.sec.android.app.camera.engine.CameraDiscoveryManager
import com.sec.android.app.camera.engine.CameraStreamSizeSelector
import com.sec.android.app.camera.data.VideoResolution
import com.sec.android.app.camera.setting.CameraSettingActivity
import com.sec.android.app.camera.setting.aboutpage.AboutCameraActivity
import com.sec.android.app.camera.setting.aboutpage.PermissionsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.xmlpull.v1.XmlPullParser
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SamsungCameraRobolectricTest {

    private fun buildRunningCameraActivity(): MainActivity {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(DiagnosticActivity.EXTRA_RUN_CAMERA, true)
        }
        return Robolectric.buildActivity(MainActivity::class.java, intent)
            .setup()
            .get()
    }

    private fun readLayoutStructure(layoutResId: Int): Pair<String, Set<String>> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parser = context.resources.getLayout(layoutResId)
        var rootTag = ""
        val ids = linkedSetOf<String>()
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    if (rootTag.isEmpty()) rootTag = parser.name
                    val id = parser.getAttributeResourceValue(
                        "http://schemas.android.com/apk/res/android",
                        "id",
                        0
                    )
                    if (id != 0) ids += context.resources.getResourceEntryName(id)
                }
                event = parser.next()
            }
        } finally {
            parser.close()
        }
        return rootTag to ids
    }

    @Test
    fun `camera preferences persist and reset cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = CameraPreferences(context)
        prefs.resetAll()

        assertEquals(ShootingMode.PHOTO, prefs.lastShootingMode)
        prefs.lastShootingMode = ShootingMode.PRO
        prefs.aspectRatio = AspectRatio.RATIO_9_16
        prefs.rawFileEnabled = true

        assertEquals(ShootingMode.PRO, prefs.lastShootingMode)
        assertEquals(AspectRatio.RATIO_9_16, prefs.aspectRatio)
        assertTrue(prefs.rawFileEnabled)

        prefs.resetAll()
        assertEquals(ShootingMode.PHOTO, prefs.lastShootingMode)
        assertEquals(AspectRatio.RATIO_3_4, prefs.aspectRatio)
    }

    @Test
    fun `preview size is selected from SurfaceHolder-compatible sizes using the requested ratio`() {
        val selected = CameraStreamSizeSelector.choosePreviewSize(
            listOf(Size(1920, 1080), Size(1440, 1080), Size(1280, 720)),
            4f / 3f
        )
        assertEquals(Size(1440, 1080), selected)
    }

    @Test
    fun `video viewfinder prefers the selected high resolution stream before recording`() {
        val selected = CameraStreamSizeSelector.choosePreviewSize(
            listOf(Size(1920, 1080), Size(3840, 2160), Size(1280, 720)),
            16f / 9f,
            preferredSize = Size(3840, 2160)
        )
        assertEquals(Size(3840, 2160), selected)
    }

    @Test
    fun `video stream selection prefers an advertised matching aspect ratio`() {
        val selected = CameraStreamSizeSelector.chooseVideoSize(
            listOf(Size(3840, 2160), Size(1920, 1440), Size(1920, 1080)),
            Size(VideoResolution.FHD_1080P.width, VideoResolution.FHD_1080P.height),
            4f / 3f
        )
        assertEquals(Size(1920, 1440), selected)
    }

    @Test
    fun `frame rate options must fall inside an advertised fps range`() {
        val ranges = listOf(Range(30, 60), Range(120, 120))
        assertEquals(false, CameraStreamSizeSelector.supportsFps(ranges, 24))
        assertEquals(true, CameraStreamSizeSelector.supportsFps(ranges, 30))
        assertEquals(true, CameraStreamSizeSelector.supportsFps(ranges, 60))
        assertEquals(true, CameraStreamSizeSelector.supportsFps(ranges, 120))
        assertEquals(false, CameraStreamSizeSelector.supportsFps(ranges, 240))
    }

    @Test
    fun `video stream selection returns no unsupported made up size`() {
        val selected = CameraStreamSizeSelector.chooseVideoSize(
            emptyList(),
            Size(VideoResolution.UHD_4K.width, VideoResolution.UHD_4K.height),
            16f / 9f
        )
        assertEquals(null, selected)
    }

    @Test
    fun `4K selection never silently falls back to a 1080p recorder output`() {
        val selected = CameraStreamSizeSelector.chooseVideoSize(
            listOf(Size(1920, 1080), Size(1280, 720)),
            Size(VideoResolution.UHD_4K.width, VideoResolution.UHD_4K.height),
            16f / 9f
        )
        assertEquals(null, selected)
    }

    @Test
    fun `camera discovery manager enumerates safely without throwing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val discovery = CameraDiscoveryManager(context)
        val ids = discovery.getAvailableCameraIds()
        assertNotNull(ids)
    }

    @Test
    fun `original samsung camera layouts inflate without error`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val themed = ContextThemeWrapper(base, R.style.AppCompat_ListTheme_FullScreen_Black)
        val inflater = LayoutInflater.from(themed)

        val layouts = listOf(
            R.layout.main,
            R.layout.layer_main,
            R.layout.layer_key_screen,
            R.layout.key_screen_zoom,
            R.layout.key_screen_quick_setting,
            R.layout.shooting_mode_photo,
            R.layout.shooting_mode_portrait,
            R.layout.shooting_mode_portrait_video,
            R.layout.shooting_mode_video,
            R.layout.shooting_mode_pro,
            R.layout.shooting_mode_pro_video,
            R.layout.shooting_mode_night,
            R.layout.shooting_mode_food,
            R.layout.shooting_mode_panorama,
            R.layout.shooting_mode_slow_motion,
            R.layout.shooting_mode_hyper_lapse,
            R.layout.menu_shooting_mode_chooser_layout,
            R.layout.menu_video_resolution_chooser_menu,
            R.layout.menu_effects_filter_list,
            R.layout.camera_setting_root,
            R.layout.sesl_preference,
            R.layout.sesl_preference_switch,
            R.layout.about_camera_layout,
        )

        for (resId in layouts) {
            val container = android.widget.FrameLayout(themed)
            val view = inflater.inflate(resId, container, true)
            assertNotNull("Failed to inflate layout $resId", view)
        }
    }

    @Test
    fun `zoom lens shortcut resource declares its Samsung widget root and child controls`() {
        val (root, ids) = readLayoutStructure(R.layout.key_screen_zoom_shortcut_button)
        assertTrue("Expected ZoomLensShortcutButton root, got $root", root.endsWith("ZoomLensShortcutButton"))
        assertTrue("Blur backing view is missing", "partial_blur_bg" in ids)
        assertTrue("Lens label button is missing", "button" in ids)
    }

    @Test
    fun `photo mode and intelligent scan controls inflate without Samsung device theme`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val themed = ContextThemeWrapper(base, R.style.AppCompat_ListTheme_FullScreen_Black)
        val parent = android.widget.FrameLayout(themed)

        val photoMode = LayoutInflater.from(themed).inflate(
            R.layout.shooting_mode_photo,
            parent,
            false
        )

        assertNotNull("Photo mode layout did not inflate", photoMode)
        assertNotNull("Intelligent photo controls missing", photoMode.findViewById<View>(R.id.intelligent_view))
        assertNotNull(
            "Photo scan button did not inflate with the One UI animator",
            photoMode.findViewById<View>(R.id.scan_button)
        )
    }

    @Test
    fun `settings preference rows inflate with Samsung theme attributes resolved`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val themed = ContextThemeWrapper(base, R.style.AppCompat_SettingTheme)
        val inflater = LayoutInflater.from(themed)

        listOf(R.layout.sesl_preference, R.layout.sesl_preference_switch).forEach { layout ->
            val parent = android.widget.FrameLayout(themed)
            val view = inflater.inflate(layout, parent, false)
            assertNotNull("Samsung preference row failed to inflate: $layout", view)
        }
    }

    @Test
    fun `settings choice dialog rows preserve framework widget roots and video zoom rocker structure`() {
        val (singleChoiceRoot, _) = readLayoutStructure(R.layout.sesl_select_dialog_singlechoice)
        val (multiChoiceRoot, _) = readLayoutStructure(R.layout.sesl_select_dialog_multichoice)
        assertEquals("CheckedTextView", singleChoiceRoot)
        assertEquals("CheckedTextView", multiChoiceRoot)

        val (rockerRoot, rockerIds) = readLayoutStructure(R.layout.shooting_mode_common_zoom_rocker)
        val (sliderRoot, sliderIds) = readLayoutStructure(R.layout.shooting_mode_common_zoom_rocker_slider)
        assertTrue("Zoom rocker layout root is missing", rockerRoot.endsWith("ConstraintLayout"))
        assertTrue("Zoom rocker slider host is missing", "zoom_rocker" in rockerIds)
        assertTrue("Zoom rocker slider root is missing", sliderRoot.endsWith("RelativeLayout"))
        assertTrue("Zoom slider SeekBar is missing", "slider" in sliderIds)
        assertTrue("Zoom minus control is missing", "minus_button" in sliderIds)
        assertTrue("Zoom plus control is missing", "plus_button" in sliderIds)
    }

    @Test
    fun `all settings and information activities are locked to portrait`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageManager = context.packageManager
        val activities = listOf(
            com.sec.android.app.camera.setting.CameraSettingActivity::class.java,
            com.sec.android.app.camera.setting.SubCameraSettingActivity::class.java,
            com.sec.android.app.camera.setting.WatermarkActivity::class.java,
            com.sec.android.app.camera.setting.aboutpage.AboutCameraActivity::class.java,
            com.sec.android.app.camera.setting.aboutpage.PermissionsActivity::class.java,
            com.sec.android.app.camera.setting.aboutpage.OpenSourceLicenseActivity::class.java
        )

        activities.forEach { activityClass ->
            val info = packageManager.getActivityInfo(
                android.content.ComponentName(context, activityClass),
                android.content.pm.PackageManager.GET_META_DATA
            )
            assertEquals(
                "${activityClass.simpleName} must remain portrait",
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                info.screenOrientation
            )
        }
    }

    @Test
    fun `main activity inflates all original layers and controls`() {
        val activity = buildRunningCameraActivity()
        assertNotNull(activity.findViewById<View>(R.id.camera_preview))
        assertNotNull(activity.findViewById<View>(R.id.key_screen_layer))
        assertNotNull(activity.findViewById<View>(R.id.center_button))
        assertNotNull(activity.findViewById<View>(R.id.shooting_mode_list))
        assertNotNull(activity.findViewById<View>(R.id.shooting_mode_photo_main))
    }

    @Test
    fun `settings and about activities launch cleanly`() {
        val settingAct = Robolectric.buildActivity(CameraSettingActivity::class.java).setup().get()
        assertNotNull(settingAct.findViewById<View>(R.id.toolbar))

        val watermarkAct = Robolectric.buildActivity(
            com.sec.android.app.camera.setting.WatermarkActivity::class.java
        ).setup().get()
        assertNotNull(watermarkAct.findViewById<View>(R.id.toolbar))

        val aboutAct = Robolectric.buildActivity(AboutCameraActivity::class.java).setup().get()
        assertNotNull(aboutAct.findViewById<View>(R.id.about_page_version))

        val permAct = Robolectric.buildActivity(PermissionsActivity::class.java).setup().get()
        assertNotNull(permAct.findViewById<View>(R.id.toolbar))

        val licenseAct = Robolectric.buildActivity(
            com.sec.android.app.camera.setting.aboutpage.OpenSourceLicenseActivity::class.java
        ).setup().get()
        assertNotNull(licenseAct.findViewById<View>(R.id.toolbar))
    }
    @Test
    fun `six dot entry opens the real quick settings actions row`() {
        val activity = buildRunningCameraActivity()
        val entry = activity.findViewById<View>(R.id.quick_setting_entry_button)
        val options = activity.findViewById<View>(R.id.quick_setting_main_list)
        val close = activity.findViewById<View>(R.id.quick_setting_close_button)

        assertNotNull("Six-dot quick settings entry is missing", entry)
        assertEquals("Entry must be visible while collapsed", View.VISIBLE, entry.visibility)
        entry.performClick()
        assertEquals("Quick settings actions must become visible", View.VISIBLE, options.visibility)
        assertEquals("Close control must become visible with the actions", View.VISIBLE, close.visibility)
    }

    @Test
    fun `quick settings Flash opens its native in-tray options list`() {
        val activity = buildRunningCameraActivity()
        val entry = activity.findViewById<View>(R.id.quick_setting_entry_button)
        val mainList = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.quick_setting_main_list)
        val subList = activity.findViewById<View>(R.id.quick_setting_sub_list)
        val trayBackground = activity.findViewById<View>(R.id.quick_setting_list_background)

        entry.performClick()
        assertEquals(View.VISIBLE, mainList.visibility)
        assertNotNull("Six-dot tray should retain its Samsung background", trayBackground.background)

        val adapter = mainList.adapter ?: throw AssertionError("Quick settings adapter is missing")
        val holder = adapter.createViewHolder(mainList, 0)
        adapter.bindViewHolder(holder, 1) // Flash is the second photo quick action.
        holder.itemView.performClick()

        assertEquals("Flash choices should open inside the tray", View.VISIBLE, subList.visibility)
    }

    @Test
    fun `opening Filter closes the expanded quick tray`() {
        val activity = buildRunningCameraActivity()
        val entry = activity.findViewById<View>(R.id.quick_setting_entry_button)
        val recycler = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.quick_setting_main_list)
        entry.performClick()

        val adapter = recycler.adapter ?: throw AssertionError("Quick settings adapter is missing")
        val holder = adapter.createViewHolder(recycler, 0)
        adapter.bindViewHolder(holder, 6) // Settings, flash, timer, ratio, photo size, motion, filters.
        holder.itemView.performClick()

        assertEquals("A new panel must close the quick tray", View.INVISIBLE, recycler.visibility)
        val filterContainer = activity.findViewById<View>(R.id.menu_effects_filter_list_container)
        val filterList = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.list)
        assertNotNull("Filter menu container should be inflated", filterContainer)
        assertEquals("Filter menu container should be visible", View.VISIBLE, filterContainer.visibility)
        assertNotNull("Filter menu RecyclerView should be inflated", filterList)
        assertNotNull("Filter menu RecyclerView should have an adapter", filterList.adapter)
    }

    @Test
    fun `changing video quality keeps the current floating menu root`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val menuLayer = MenuLayerView(context)
        val controller = MoreAndMenuController(menuLayer.context, menuLayer, CameraPreferences(context))
        controller.showVideoResolutionMenu(null)
        val originalRoot = menuLayer.getChildAt(0)

        val sizeList = menuLayer.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.size_list)
        val adapter = sizeList.adapter ?: throw AssertionError("Video resolution adapter is missing")
        val holder = adapter.createViewHolder(sizeList, 0)
        adapter.bindViewHolder(holder, 1)
        holder.itemView.performClick()

        assertSame("Pill selection must not recreate the menu root", originalRoot, menuLayer.getChildAt(0))
        assertEquals(1, menuLayer.childCount)
    }

    @Test
    fun `opening a second floating menu replaces the previous menu instead of stacking it`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val menuLayer = MenuLayerView(context)
        val controller = MoreAndMenuController(context, menuLayer, CameraPreferences(context))

        controller.showMoreModes()
        assertEquals(1, menuLayer.childCount)

        controller.showFilterMenu()
        assertEquals("Only one floating panel may remain active", 1, menuLayer.childCount)
        assertEquals(View.VISIBLE, menuLayer.visibility)
    }

    @Test
    fun `photo resolution menu exposes one supported default and hides video frame rate controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val menuLayer = MenuLayerView(context)
        val controller = MoreAndMenuController(context, menuLayer, CameraPreferences(context))

        controller.showPhotoResolutionMenu(null)

        assertEquals(1, menuLayer.childCount)
        assertEquals(View.VISIBLE, menuLayer.visibility)
        assertEquals(1, menuLayer.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.size_list)?.adapter?.itemCount)
        assertEquals(View.GONE, menuLayer.findViewById<View>(R.id.video_speed)?.visibility)
        assertEquals(View.GONE, menuLayer.findViewById<View>(R.id.video_speed_item)?.visibility)
    }

    @Test
    fun `More menu exposes its supported shooting modes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val menuLayer = MenuLayerView(context)
        val controller = MoreAndMenuController(context, menuLayer, CameraPreferences(context))

        controller.showMoreModes()

        val grid = menuLayer.findViewById<MoreGridListView>(R.id.more_grid_list_view)
        assertNotNull("More modes grid is missing", grid)
        assertEquals("More modes grid must be visible", View.VISIBLE, grid.visibility)
        assertEquals("All supported More modes should be present", 9, grid.adapter?.itemCount)
        val params = menuLayer.getChildAt(0).layoutParams as FrameLayout.LayoutParams
        assertEquals(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, params.gravity)
    }

    @Test
    fun `zoom row uses Samsung lens pills and the populated original tick slider`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val themed = ContextThemeWrapper(base, R.style.AppCompat_ListTheme_FullScreen_Black)
        val inflater = LayoutInflater.from(themed)
        val parent = FrameLayout(themed)

        val lensPill = inflater.inflate(R.layout.zoom_lens_text_button, parent, false)
        assertTrue("Main zoom row must use Samsung's animated lens pill", lensPill is ZoomLensTextButton)

        val shortcutItem = inflater.inflate(R.layout.key_screen_zoom_shortcut_list_item, parent, false)
        assertNotNull("Zoom slider shortcut item is missing its label button", shortcutItem.findViewById<View>(R.id.button))

        val tickSlider = inflater.inflate(R.layout.zoom_tick_slider, parent, false) as ZoomTickSlider
        tickSlider.setRange(0.6f, 10.0f)
        val tickLayout = tickSlider.findViewById<LinearLayout>(R.id.tick_slider_layout)
        assertNotNull("Original zoom tick track is missing", tickLayout)
        assertEquals("Original zoom track should populate its tick marks", 25, tickLayout.childCount)
    }

}
