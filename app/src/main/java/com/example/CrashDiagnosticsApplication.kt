package com.example

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.ApplicationExitInfo
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Installs a process-wide fatal exception handler before any Activity, permission prompt,
 * camera service, or Camera2 thread is created.
 *
 * Fatal Java crashes are written synchronously to internal storage and the process is
 * redirected back to DiagnosticActivity after Android terminates the crashed process.
 * Android 11+ process-exit records are also checked for native crashes and ANRs.
 */
class CrashDiagnosticsApplication : Application() {

    private val handlingFatalCrash = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()

        installFatalCrashHandler()
        CrashReportStore.inspectPreviousProcessExit(this)
        CrashReportStore.markStage(this, "Application ready; waiting at Crash Log screen")
    }

    private fun installFatalCrashHandler() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            if (handlingFatalCrash.compareAndSet(false, true)) {
                runCatching {
                    CrashReportStore.recordFatalCrash(this, thread, error)
                }
                runCatching {
                    scheduleDiagnosticRestart()
                }
            }

            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, error)
            } else {
                Process.killProcess(Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private fun scheduleDiagnosticRestart() {
        val intent = Intent(this, DiagnosticActivity::class.java).apply {
            action = ACTION_SHOW_CRASH_REPORT
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            DIAGNOSTIC_RESTART_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // set() does not require the special exact-alarm permission. The small delay allows
        // Android to finish tearing down the crashed process before recreating the report UI.
        alarmManager.set(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + DIAGNOSTIC_RESTART_DELAY_MS,
            pendingIntent
        )
    }

    companion object {
        const val ACTION_SHOW_CRASH_REPORT = "com.aistudio.samsungcamera.portkx.SHOW_CRASH_REPORT"
        private const val DIAGNOSTIC_RESTART_REQUEST_CODE = 9076
        private const val DIAGNOSTIC_RESTART_DELAY_MS = 900L
    }
}

/**
 * Small, dependency-free crash recorder. It deliberately uses app-private storage so logging
 * works before runtime permissions are granted and does not need storage permissions.
 */
object CrashReportStore {
    private const val MAX_EVENT_LINES = 240
    private const val MAX_REPORT_CHARS = 96_000
    private const val EXIT_PREFS = "crash_diagnostics"
    private const val LAST_EXIT_TIMESTAMP = "last_exit_timestamp"

    private val lock = Any()
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)

    private fun directory(context: Context): File =
        File(context.applicationContext.filesDir, "crash-diagnostics").apply { mkdirs() }

    private fun reportFile(context: Context) = File(directory(context), "latest-crash.txt")
    private fun eventsFile(context: Context) = File(directory(context), "recent-events.txt")
    private fun stageFile(context: Context) = File(directory(context), "last-startup-stage.txt")

    private fun now(): String = synchronized(timestampFormat) { timestampFormat.format(Date()) }

    fun markStage(context: Context, stage: String) {
        synchronized(lock) {
            runCatching {
                stageFile(context).writeText("${now()} | $stage")
                appendEventLocked(context, "STAGE: $stage")
            }
        }
    }

    fun recordEvent(context: Context, event: String) {
        synchronized(lock) {
            runCatching { appendEventLocked(context, event) }
        }
    }

    private fun appendEventLocked(context: Context, event: String) {
        val file = eventsFile(context)
        val lines = if (file.exists()) {
            runCatching { file.readLines().takeLast(MAX_EVENT_LINES - 1) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        file.writeText((lines + "${now()} | $event").joinToString(separator = "\n", postfix = "\n"))
    }

    fun recordFatalCrash(context: Context, thread: Thread, error: Throwable) {
        val stack = StringWriter().also { writer ->
            error.printStackTrace(PrintWriter(writer))
        }.toString()
        writeReport(
            context = context,
            heading = "GALAXY CAMERA FATAL CRASH",
            detail = "Thread: ${thread.name} (id=${thread.id})\nException: ${error.javaClass.name}\n\n$stack"
        )
        recordEvent(context, "FATAL CRASH captured on thread ${thread.name}: ${error.javaClass.simpleName}: ${error.message}")
    }

    fun recordHandledFailure(context: Context, stage: String, error: Throwable) {
        val stack = StringWriter().also { writer ->
            error.printStackTrace(PrintWriter(writer))
        }.toString()
        writeReport(
            context = context,
            heading = "GALAXY CAMERA STARTUP / CAMERA FAILURE",
            detail = "Stage: $stage\nException: ${error.javaClass.name}\n\n$stack"
        )
        recordEvent(context, "Handled failure at $stage: ${error.javaClass.simpleName}: ${error.message}")
    }

    fun recordSystemExit(context: Context, timestamp: Long, reason: Int, description: String, processName: String, status: Int) {
        val recentJavaReport = reportFile(context)
        if (recentJavaReport.exists() && System.currentTimeMillis() - recentJavaReport.lastModified() < 120_000L) {
            recordEvent(context, "Android confirmed recent process exit (reason=$reason, status=$status, $description)")
            return
        }
        writeReport(
            context = context,
            heading = "GALAXY CAMERA PROCESS EXIT / POSSIBLE NATIVE CRASH",
            detail = "Process: $processName\nExit timestamp: ${Date(timestamp)}\nExit reason: ${exitReasonName(reason)} ($reason)\nStatus: $status\nDescription: $description\n\nNo Java exception stack was available. Android reported that the previous process exited abnormally."
        )
    }

    private fun exitReasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "JAVA_CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
        else -> "REASON_$reason"
    }

    private fun writeReport(context: Context, heading: String, detail: String) {
        synchronized(lock) {
            runCatching {
                val stage = runCatching { stageFile(context).readText() }.getOrDefault("Unknown")
                val events = runCatching { eventsFile(context).readText() }.getOrDefault("No app events recorded.")
                val version = runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
                }.getOrDefault("unknown")
                val report = buildString {
                    appendLine(heading)
                    appendLine("Time: ${now()}")
                    appendLine("App version: $version")
                    appendLine("Package: ${context.packageName}")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
                    appendLine("Android: ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}")
                    appendLine("Build fingerprint: ${Build.FINGERPRINT}")
                    appendLine("Last startup stage: $stage")
                    appendLine()
                    appendLine("=== FAILURE DETAILS ===")
                    appendLine(detail)
                    appendLine()
                    appendLine("=== RECENT APP EVENTS ===")
                    appendLine(events)
                }.take(MAX_REPORT_CHARS)

                val destination = reportFile(context)
                val temporary = File(directory(context), "latest-crash.tmp")
                FileOutputStream(temporary).use { stream ->
                    stream.write(report.toByteArray(Charsets.UTF_8))
                    stream.fd.sync()
                }
                if (!temporary.renameTo(destination)) {
                    destination.writeText(report)
                    temporary.delete()
                }
            }
        }
    }

    fun inspectPreviousProcessExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            // Camera runs in a dedicated process. Ignore normal exits from the
            // diagnostics/launcher process and only report a prior :camera process exit.
            val cameraProcessName = context.packageName + ":camera"
            val newest = activityManager.getHistoricalProcessExitReasons(context.packageName, 0, 16)
                .filter { it.processName == cameraProcessName }
                .maxByOrNull { it.timestamp } ?: return
            val preferences = context.getSharedPreferences(EXIT_PREFS, Context.MODE_PRIVATE)
            val previousTimestamp = preferences.getLong(LAST_EXIT_TIMESTAMP, 0L)
            if (newest.timestamp <= previousTimestamp) return

            preferences.edit().putLong(LAST_EXIT_TIMESTAMP, newest.timestamp).commit()
            val abnormal = newest.reason == ApplicationExitInfo.REASON_CRASH ||
                newest.reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                newest.reason == ApplicationExitInfo.REASON_ANR ||
                newest.reason == ApplicationExitInfo.REASON_INITIALIZATION_FAILURE
            if (abnormal) {
                recordSystemExit(
                    context = context,
                    timestamp = newest.timestamp,
                    reason = newest.reason,
                    description = newest.description ?: "No exit description supplied by Android",
                    processName = newest.processName ?: context.packageName,
                    status = newest.status
                )
            } else {
                recordEvent(
                    context,
                    "Previous process exit: reason=${newest.reason}, status=${newest.status}, ${newest.description}"
                )
            }
        }.onFailure {
            recordEvent(context, "Could not inspect previous Android process-exit information: ${it.message}")
        }
    }

    fun readReport(context: Context): String {
        synchronized(lock) {
            val savedReport = runCatching { reportFile(context).takeIf { it.exists() }?.readText() }.getOrNull()
            val events = runCatching { eventsFile(context).takeIf { it.exists() }?.readText() }.getOrNull()
            return buildString {
                if (savedReport.isNullOrBlank()) {
                    appendLine("NO FATAL CRASH REPORT RECORDED")
                    appendLine()
                    appendLine("The crash monitor is armed before the camera permission request.")
                    appendLine("Press RUN CAMERA to launch the camera. Any uncaught Java crash will be saved here and the app will return to this screen.")
                    appendLine()
                } else {
                    appendLine(savedReport)
                }
                if (events.isNullOrBlank().not()) {
                    appendLine()
                    appendLine("=== LATEST APP EVENTS ===")
                    appendLine(events)
                }
            }.take(MAX_REPORT_CHARS)
        }
    }

    fun hasCrashReport(context: Context): Boolean =
        runCatching { reportFile(context).exists() && reportFile(context).length() > 0L }.getOrDefault(false)
}
