package com.sec.android.app.camera.setting.aboutpage

import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.example.R
import com.sec.android.app.camera.setting.configureOneUiToolbar
import com.sec.android.app.camera.widget.BodyContainedButton

class AboutCameraActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.about_camera_layout)
        configureOneUiToolbar(R.id.toolbar, R.id.app_bar, getString(R.string.Title_About_Camera))

        val container = findViewById<FrameLayout>(R.id.fragment_container_layout)
        val content = LayoutInflater.from(this).inflate(R.layout.about_page_layout, container, false)
        container.addView(content)

        val versionText = content.findViewById<TextView>(R.id.about_page_version)
        val pkgVersion = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "14.1.00.51"
        versionText?.text = "Version $pkgVersion (GPL-3.0 Kotlin Port)"

        content.findViewById<BodyContainedButton>(R.id.about_page_button_open_source)?.setOnClickListener {
            startActivity(Intent(this, OpenSourceLicenseActivity::class.java))
        }
    }
}

class PermissionsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.app_permissions_activity)
        val toolbar = findViewById<Toolbar?>(R.id.toolbar)
        toolbar?.let {
            setSupportActionBar(it)
            supportActionBar?.setDisplayHomeAsUpEnabled(true)
            it.setNavigationOnClickListener { finish() }
        }
    }
}

class OpenSourceLicenseActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.about_page_opensource_activity)
        configureOneUiToolbar(R.id.toolbar, R.id.app_bar, getString(R.string.about_page_open_source_licences))

        val container = findViewById<FrameLayout>(R.id.fragment_container_layout)
        val content = LayoutInflater.from(this).inflate(R.layout.about_page_opensource_fragment, container, false)
        container.addView(content)

        val webView = content.findViewById<WebView>(R.id.licenceweb)
        val noticeText = runCatching {
            assets.open("NOTICE").bufferedReader().use { it.readText() }
        }.getOrElse { "GNU General Public License v3.0" }
        val html = "<html><body style='background:#121212;color:#E0E0E0;font-family:sans-serif;padding:16px;white-space:pre-wrap;'>" +
            TextUtils.htmlEncode(noticeText) + "</body></html>"
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }
}
