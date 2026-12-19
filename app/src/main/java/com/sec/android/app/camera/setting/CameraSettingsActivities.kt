package com.sec.android.app.camera.setting

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.SwitchPreferenceCompat
import com.example.R
import com.google.android.material.appbar.AppBarLayout
import com.sec.android.app.camera.data.CameraPreferences
import com.sec.android.app.camera.setting.aboutpage.AboutCameraActivity
import com.sec.android.app.camera.setting.aboutpage.PermissionsActivity

internal fun AppCompatActivity.configureOneUiToolbar(
    toolbarId: Int,
    appBarId: Int,
    titleText: String
) {
    val appBar = findViewById<AppBarLayout?>(appBarId)
    appBar?.let {
        it.layoutParams = it.layoutParams.apply {
            height = (96 * resources.displayMetrics.density).toInt()
        }
        it.setExpanded(false, false)
    }
    val toolbar = findViewById<Toolbar?>(toolbarId)
    toolbar?.let {
        it.title = titleText
        setSupportActionBar(it)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = titleText
        it.setNavigationOnClickListener { finish() }
    }
}

class CameraSettingActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.camera_setting_root)
        configureOneUiToolbar(R.id.toolbar, R.id.app_bar, getString(R.string.settings))
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.listContainer, MainSettingsFragment())
                .commit()
        }
    }

    class MainSettingsFragment : PreferenceFragmentCompat() {
        private lateinit var prefs: CameraPreferences

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            preferenceManager.sharedPreferencesName = "samsung_camera_prefs"
            preferenceManager.sharedPreferencesMode = MODE_PRIVATE
            setPreferencesFromResource(R.xml.setting, rootKey)
            prefs = CameraPreferences(requireContext())
            bindPreferences()
        }

        private fun bindPreferences() {
            findPreference<Preference>(getString(R.string.key_scan))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.scan, getString(R.string.Title_scan))
                true
            }
            findPreference<Preference>(getString(R.string.key_advanced_intelligent_options))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.advanced_intelligent_options, getString(R.string.Title_Auto_Photo_Enhancer))
                true
            }
            findPreference<Preference>(getString(R.string.key_save_options))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.save_options, getString(R.string.Title_Photo_format))
                true
            }
            findPreference<Preference>(getString(R.string.key_video_format))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.advanced_recording_options_categorized, getString(R.string.Title_video_format))
                true
            }
            findPreference<Preference>(getString(R.string.key_audio))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.audio, getString(R.string.Title_audio))
                true
            }
            findPreference<Preference>(getString(R.string.key_shooting_method))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.shooting_method, getString(R.string.Title_ShootingMethod))
                true
            }
            findPreference<Preference>(getString(R.string.key_settings_to_keep))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.settings_to_keep, getString(R.string.Title_SettingsToKeep))
                true
            }
            findPreference<Preference>(getString(R.string.key_features))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.custom_camera, getString(R.string.Title_features))
                true
            }
            findPreference<Preference>(getString(R.string.key_how_to_use))?.setOnPreferenceClickListener {
                openSubScreen(R.xml.how_to_use, getString(R.string.Title_how_to_use))
                true
            }
            findPreference<Preference>(getString(R.string.key_watermark))?.setOnPreferenceClickListener {
                startActivity(Intent(requireContext(), WatermarkActivity::class.java))
                true
            }
            findPreference<Preference>(getString(R.string.key_permissions))?.setOnPreferenceClickListener {
                startActivity(Intent(requireContext(), PermissionsActivity::class.java))
                true
            }
            findPreference<Preference>(getString(R.string.key_about_camera))?.setOnPreferenceClickListener {
                startActivity(Intent(requireContext(), AboutCameraActivity::class.java))
                true
            }
            findPreference<Preference>(getString(R.string.key_reset_settings))?.setOnPreferenceClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle(R.string.reset_title)
                    .setMessage(R.string.reset_message)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        prefs.resetAll()
                        preferenceScreen.removeAll()
                        setPreferencesFromResource(R.xml.setting, null)
                        bindPreferences()
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
                true
            }

            syncSwitch(R.string.key_guide_line, prefs.guideLinesEnabled) { prefs.guideLinesEnabled = it }
            syncSwitch(R.string.key_motion_photo, prefs.motionPhotoEnabled) { prefs.motionPhotoEnabled = it }
            syncSwitch(R.string.key_picture_format, prefs.rawFileEnabled) { prefs.rawFileEnabled = it }
            syncSwitch(R.string.key_location_tag, prefs.locationTagEnabled) { prefs.locationTagEnabled = it }
            syncSwitch(R.string.key_save_as_flipped, prefs.saveAsFlipped) { prefs.saveAsFlipped = it }
            syncSwitch(R.string.key_shutter_sound, prefs.shutterSoundEnabled) { prefs.shutterSoundEnabled = it }
            syncSwitch(R.string.key_touch_vibrations, prefs.touchVibrationsEnabled) { prefs.touchVibrationsEnabled = it }
            syncSwitch(R.string.key_video_stabilisation, prefs.videoStabilizationEnabled) { prefs.videoStabilizationEnabled = it }
            syncSwitch(R.string.key_qr_code_detection, prefs.qrDetectionEnabled) { prefs.qrDetectionEnabled = it }
            syncSwitch(R.string.key_composition_guide, prefs.compositionGuideEnabled) { prefs.compositionGuideEnabled = it }
        }

        private fun syncSwitch(keyRes: Int, initial: Boolean, onUpdate: (Boolean) -> Unit) {
            val pref = findPreference<SwitchPreferenceCompat>(getString(keyRes)) ?: return
            pref.isChecked = initial
            pref.setOnPreferenceChangeListener { _, newValue ->
                onUpdate(newValue as? Boolean ?: false)
                true
            }
        }

        private fun openSubScreen(xmlRes: Int, title: String) {
            val intent = Intent(requireContext(), SubCameraSettingActivity::class.java).apply {
                putExtra(SubCameraSettingActivity.EXTRA_XML_RES, xmlRes)
                putExtra(SubCameraSettingActivity.EXTRA_TITLE, title)
            }
            startActivity(intent)
        }
    }
}

class SubCameraSettingActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_XML_RES = "extra_xml_res"
        const val EXTRA_TITLE = "extra_title"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.sub_camera_setting)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.settings)
        val xmlRes = intent.getIntExtra(EXTRA_XML_RES, R.xml.save_options)
        configureOneUiToolbar(R.id.toolbar, R.id.app_bar, title)
        if (savedInstanceState == null) {
            val fragment = SubPreferenceFragment().apply {
                arguments = Bundle().apply { putInt(EXTRA_XML_RES, xmlRes) }
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container_layout, fragment)
                .commit()
        }
    }

    class SubPreferenceFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            preferenceManager.sharedPreferencesName = "samsung_camera_prefs"
            preferenceManager.sharedPreferencesMode = MODE_PRIVATE
            val xmlRes = arguments?.getInt(EXTRA_XML_RES) ?: R.xml.save_options
            setPreferencesFromResource(xmlRes, rootKey)
            enablePreferencePersistence(preferenceScreen)
            bindSubScreenActions(xmlRes)
        }

        private fun bindSubScreenActions(xmlRes: Int) {
            when (xmlRes) {
                R.xml.advanced_recording_options_categorized -> {
                    findPreference<Preference>(getString(R.string.key_log_video))?.setOnPreferenceClickListener {
                        openPreferenceScreen(R.xml.log, getString(R.string.Title_log_video))
                        true
                    }
                    findPreference<Preference>(getString(R.string.key_apv))?.setOnPreferenceClickListener {
                        openPreferenceScreen(R.xml.apv, getString(R.string.Title_Apv))
                        true
                    }
                }
                R.xml.log -> bindExclusiveChoices(
                    R.string.key_pro_video_mode_only,
                    R.string.key_video_and_pro_video_modes
                )
                R.xml.apv -> {
                    bindExclusiveChoices(R.string.key_capture_type_hdr, R.string.key_capture_type_log)
                    bindExclusiveChoices(R.string.key_profile_hq, R.string.key_profile_lq)
                }
            }
        }

        private fun bindExclusiveChoices(firstKey: Int, secondKey: Int) {
            val first = findPreference<CheckBoxPreference>(getString(firstKey)) ?: return
            val second = findPreference<CheckBoxPreference>(getString(secondKey)) ?: return
            first.setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) second.isChecked = false
                true
            }
            second.setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) first.isChecked = false
                true
            }
        }

        private fun openPreferenceScreen(xmlRes: Int, title: String) {
            startActivity(Intent(requireContext(), SubCameraSettingActivity::class.java).apply {
                putExtra(SubCameraSettingActivity.EXTRA_XML_RES, xmlRes)
                putExtra(SubCameraSettingActivity.EXTRA_TITLE, title)
            })
        }
    }
}

private fun enablePreferencePersistence(group: PreferenceGroup) {
    for (index in 0 until group.preferenceCount) {
        val preference = group.getPreference(index)
        if (preference !is PreferenceCategory && !preference.key.isNullOrBlank()) {
            preference.isPersistent = true
        }
        if (preference is PreferenceGroup) enablePreferencePersistence(preference)
    }
}

class WatermarkActivity : AppCompatActivity() {
    private lateinit var prefs: CameraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.watermark_layout)
        prefs = CameraPreferences(this)
        configureOneUiToolbar(R.id.toolbar, R.id.app_bar, getString(R.string.Title_Watermark))

        val switchBar = findViewById<androidx.appcompat.widget.SeslSwitchBar?>(R.id.mater_switch_widget)
        switchBar?.isChecked = prefs.watermarkEnabled
        switchBar?.setOnSwitchChangeListener { isChecked ->
            prefs.watermarkEnabled = isChecked
        }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.watermark_image_fragment_container, WatermarkPreviewFragment())
                .replace(R.id.fragment_container_layout, WatermarkFragment())
                .commit()
        }
    }

    class WatermarkPreviewFragment : androidx.fragment.app.Fragment() {
        override fun onCreateView(
            inflater: LayoutInflater,
            container: android.view.ViewGroup?,
            savedInstanceState: Bundle?
        ): android.view.View {
            val prefs = CameraPreferences(requireContext())
            val overlay = inflater.inflate(R.layout.watermark_image_fragment_overlay, container, false)
            overlay.findViewById<ImageView>(R.id.image)?.setImageResource(R.drawable.watermark_bg)
            overlay.findViewById<TextView>(R.id.model_text)?.text = prefs.watermarkModelText
            return overlay
        }
    }

    class WatermarkFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            preferenceManager.sharedPreferencesName = "samsung_camera_prefs"
            preferenceManager.sharedPreferencesMode = MODE_PRIVATE
            setPreferencesFromResource(R.xml.watermark, rootKey)
            val prefs = CameraPreferences(requireContext())
            findPreference<Preference>(getString(R.string.key_watermark_date))?.setOnPreferenceChangeListener { _, v ->
                prefs.watermarkDateEnabled = (v as? Boolean) ?: true
                true
            }
            findPreference<Preference>(getString(R.string.key_watermark_time))?.setOnPreferenceChangeListener { _, v ->
                prefs.watermarkTimeEnabled = (v as? Boolean) ?: false
                true
            }
            findPreference<Preference>(getString(R.string.key_watermark_model_name))?.setOnPreferenceChangeListener { _, v ->
                prefs.watermarkModelText = (v as? String)?.ifBlank { prefs.watermarkModelText } ?: prefs.watermarkModelText
                true
            }
        }
    }
}

class WatermarkTypeFragment : androidx.fragment.app.Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        val view = inflater.inflate(R.layout.watermark_style_preference, container, false)
        val leftRadio = view.findViewById<android.widget.RadioButton>(R.id.style_left_checkbox)
        val centerRadio = view.findViewById<android.widget.RadioButton>(R.id.style_center_checkbox)
        leftRadio?.isChecked = true
        centerRadio?.isChecked = false
        view.findViewById<android.view.View>(R.id.style_left_container)?.setOnClickListener {
            leftRadio?.isChecked = true
            centerRadio?.isChecked = false
        }
        view.findViewById<android.view.View>(R.id.style_center_container)?.setOnClickListener {
            leftRadio?.isChecked = false
            centerRadio?.isChecked = true
        }
        return view
    }
}
