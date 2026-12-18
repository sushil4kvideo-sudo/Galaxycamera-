package com.example

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.TimeUnit

/**
 * Always-first launcher screen. It intentionally does not request permissions or touch Camera2.
 * MainActivity runs in a separate :camera process, so a native/Java camera-process crash returns
 * to this screen instead of taking the diagnostics UI down with it.
 */
class CrashReportActivity : AppCompatActivity() {
    private lateinit var reportText: TextView
    private lateinit var statusText: TextView
    private lateinit var copyButton: Button
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        buildDiagnosticsScreen()
    }

    override fun onResume() {
        super.onResume()
        val unexpectedExit = CrashReportStore.detectUnexpectedCameraExit(this)
        renderReport()
        if (unexpectedExit) collectRecentLogcat()
    }

    private fun buildDiagnosticsScreen() {
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(14))
            setBackgroundColor(Color.rgb(7, 9, 12))
        }

        val brand = TextView(this).apply {
            text = "GALAXY CAMERA"
            textSize = 12f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(0, 220, 205))
            gravity = Gravity.CENTER
        }

        val title = TextView(this).apply {
            text = "Startup diagnostics"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(5))
        }

        statusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            text = "Camera is not started. No permission is requested until you press RUN CAMERA."
            setPadding(dp(6), dp(4), dp(6), dp(12))
        }

        reportText = TextView(this).apply {
            textSize = 11.5f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.rgb(228, 233, 238))
            setTextIsSelectable(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(22, 26, 31))
            text = "No crash report saved yet.\n\nThis screen always opens first. Press RUN CAMERA to start the camera and grant permissions when Android asks."
        }

        val reportScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(
                reportText,
                ScrollView.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val runButton = Button(this).apply {
            text = "RUN CAMERA"
            isAllCaps = false
            textSize = 17f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.rgb(0, 224, 210))
            setOnClickListener {
                CrashReportStore.markCameraRunStarted(this@CrashReportActivity)
                try {
                    startActivity(Intent(this@CrashReportActivity, MainActivity::class.java))
                } catch (error: Throwable) {
                    if (error is ThreadDeath || error is VirtualMachineError) throw error
                    CrashReportStore.saveReport(
                        this@CrashReportActivity,
                        "CAMERA ACTIVITY COULD NOT BE STARTED\n\n${error.stackTraceToString()}"
                    )
                    CrashReportStore.clearCameraRunMarker(this@CrashReportActivity)
                    renderReport()
                }
            }
        }

        copyButton = Button(this).apply {
            text = "COPY REPORT"
            isAllCaps = false
            setOnClickListener { copyReport() }
        }

        val clearButton = Button(this).apply {
            text = "CLEAR"
            isAllCaps = false
            setOnClickListener {
                CrashReportStore.clearReport(this@CrashReportActivity)
                renderReport()
            }
        }

        val secondaryActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(copyButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(6)
            })
            addView(clearButton, LinearLayout.LayoutParams(dp(104), dp(48)))
        }

        root.addView(brand, LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(22)
        ))
        root.addView(title, LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(42)
        ))
        root.addView(statusText, LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(reportScroll, LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply {
            bottomMargin = dp(12)
        })
        root.addView(runButton, LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(54)
        ).apply {
            bottomMargin = dp(7)
        })
        root.addView(secondaryActions, LinearLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
        ))
        setContentView(root)
        renderReport()
    }

    private fun renderReport() {
        val report = CrashReportStore.readReport(this)
        if (report.isNullOrBlank()) {
            statusText.text = "READY • Camera is stopped. No permission is requested until RUN CAMERA."
            reportText.text =
                "No crash report saved yet.\n\nThis diagnostics screen always opens first. Press RUN CAMERA to start the camera. Android will ask for camera permission only after that."
            copyButton.isEnabled = false
        } else {
            statusText.text = "CRASH REPORT AVAILABLE • Copy it before running again."
            reportText.text = report
            copyButton.isEnabled = true
        }
    }

    private fun copyReport() {
        val report = CrashReportStore.readReport(this)
        if (report.isNullOrBlank()) {
            Toast.makeText(this, "No crash report to copy", Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Galaxy Camera crash report", report))
        Toast.makeText(this, "Crash report copied", Toast.LENGTH_SHORT).show()
    }

    /**
     * Native Camera/HAL deaths do not always produce a Java uncaught-exception callback.
     * Collect a short best-effort logcat excerpt only when a previous camera process vanished.
     */
    private fun collectRecentLogcat() {
        Thread({
            val excerpt = runCatching {
                val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "600"))
                val finished = process.waitFor(2, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    ""
                } else {
                    val all = process.inputStream.bufferedReader().use { it.readLines() }
                    val relevant = all.filter { line ->
                        val lower = line.lowercase()
                        lower.contains("camera") || lower.contains("fatal") ||
                            lower.contains("crash") || lower.contains("exception") ||
                            lower.contains("libc") || lower.contains("debug")
                    }.takeLast(160)
                    relevant.joinToString("\n")
                }
            }.getOrDefault("")

            if (excerpt.isNotBlank()) {
                val existing = CrashReportStore.readReport(this).orEmpty()
                if (!existing.contains("RECENT DEVICE LOGCAT")) {
                    CrashReportStore.saveReport(
                        this,
                        existing + "\n\nRECENT DEVICE LOGCAT (best effort)\n" + excerpt
                    )
                }
                mainHandler.post {
                    if (!isFinishing && !isDestroyed) renderReport()
                }
            }
        }, "GalaxyCameraLogcatReader").start()
    }
}
