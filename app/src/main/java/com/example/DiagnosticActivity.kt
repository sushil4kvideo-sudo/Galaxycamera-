package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * This is intentionally the launcher Activity. It has no camera preview, Camera2 object,
 * runtime-permission request, or camera-specific view inflation.
 */
class DiagnosticActivity : Activity() {

    companion object {
        const val EXTRA_RUN_CAMERA = "com.aistudio.samsungcamera.portkx.EXTRA_RUN_CAMERA_FROM_DIAGNOSTICS"
    }

    private lateinit var reportView: TextView
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReportStore.recordEvent(this, "Crash Log screen opened")
        showDiagnosticScreen()
    }

    override fun onResume() {
        super.onResume()
        // A native Camera/HAL process death may not invoke the Java uncaught-exception handler.
        // Query Android's process-exit history whenever the diagnostic screen becomes visible.
        CrashReportStore.inspectPreviousProcessExit(this)
        CrashReportStore.recordEvent(this, "Crash Log screen resumed")
        if (::reportView.isInitialized) refreshReport()
    }

    private fun showDiagnosticScreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density + 0.5f).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(7, 9, 11))
            setPadding(dp(20), dp(24), dp(20), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        val brand = TextView(this).apply {
            text = "GALAXY CAMERA"
            textSize = 13f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(0, 220, 205))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        root.addView(brand)

        val title = TextView(this).apply {
            text = "Crash Log & Recovery"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(5))
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Camera permissions are not requested until you press RUN CAMERA."
            textSize = 14f
            setTextColor(Color.rgb(180, 190, 196))
            setPadding(0, 0, 0, dp(14))
        }
        root.addView(subtitle)

        statusView = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(0, 220, 205))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.rgb(19, 47, 48))
        }
        root.addView(statusView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })

        val sectionTitle = TextView(this).apply {
            text = "LATEST CRASH REPORT"
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(Color.rgb(160, 172, 180))
            setPadding(dp(2), dp(4), dp(2), dp(8))
        }
        root.addView(sectionTitle)

        reportView = TextView(this).apply {
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(224, 230, 234))
            setTextIsSelectable(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setTextIsSelectable(true)
            setBackgroundColor(Color.rgb(18, 21, 24))
            setLineSpacing(dp(2).toFloat(), 1f)
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            clipToPadding = false
            addView(reportView)
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val copyButton = Button(this).apply {
            text = "COPY REPORT"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(62, 70, 76))
            setOnClickListener { copyReport() }
        }
        val runButton = Button(this).apply {
            text = "RUN CAMERA"
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.BLACK)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(0, 224, 209))
            setOnClickListener { runCamera() }
        }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
            addView(copyButton, LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                rightMargin = dp(6)
            })
            addView(runButton, LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                leftMargin = dp(6)
            })
        }
        root.addView(buttons)
        setContentView(root)
        refreshReport()
    }

    private fun refreshReport() {
        val hasReport = CrashReportStore.hasCrashReport(this)
        statusView.text = if (hasReport) {
            "PREVIOUS CRASH DETECTED  •  REPORT SAVED"
        } else {
            "MONITOR ARMED  •  NO FATAL CRASH RECORDED YET"
        }
        reportView.text = CrashReportStore.readReport(this)
    }

    private fun copyReport() {
        val report = CrashReportStore.readReport(this)
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Galaxy Camera crash report", report))
        Toast.makeText(this, "Crash report copied", Toast.LENGTH_SHORT).show()
        CrashReportStore.recordEvent(this, "Crash report copied to clipboard")
    }

    private fun runCamera() {
        CrashReportStore.recordEvent(this, "RUN CAMERA pressed; handing off to isolated camera process")
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(EXTRA_RUN_CAMERA, true)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(intent)
            // Keep this permission-free diagnostics Activity underneath the camera Activity.
            // If the :camera process dies, Android reveals this screen and the latest exit reason
            // is collected in onResume().
        } catch (error: Throwable) {
            if (error is ThreadDeath || error is VirtualMachineError) throw error
            CrashReportStore.recordHandledFailure(this, "Launching camera Activity", error)
            refreshReport()
        }
    }
}
