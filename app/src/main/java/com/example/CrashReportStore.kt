package com.example

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Crash data is stored in app-private files so it survives a fatal camera-process exit.
 * The camera UI runs in :camera; the launcher/diagnostics screen stays in the main process.
 */
object CrashReportStore {
    private const val REPORT_FILE = "galaxy_camera_last_crash.txt"
    private const val RUN_MARKER_FILE = "galaxy_camera_run.marker"
    private val installed = AtomicBoolean(false)

    fun install(context: Context) {
        val appContext = context.applicationContext
        if (!installed.compareAndSet(false, true)) return

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                saveReport(appContext, buildCrashReport(appContext, thread, error))
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                Process.killProcess(Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private fun buildCrashReport(context: Context, thread: Thread, error: Throwable): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date())
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ApplicationProcessName.current()
        } else {
            context.packageName
        }
        return buildString {
            appendLine("GALAXY CAMERA — FATAL CRASH REPORT")
            appendLine("Time: $stamp")
            appendLine("Package: ${context.packageName}")
            appendLine("Process: $processName")
            appendLine("Thread: ${thread.name} (id=${thread.id})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Build: ${Build.DISPLAY}")
            appendLine()
            appendLine("EXCEPTION")
            appendLine(error.stackTraceToString())
            var cause = error.cause
            var depth = 0
            while (cause != null && cause !== error && depth < 12) {
                appendLine()
                appendLine("CAUSE #${depth + 1}: ${cause.javaClass.name}: ${cause.message}")
                appendLine(cause.stackTraceToString())
                cause = cause.cause
                depth++
            }
            error.suppressed.forEachIndexed { index, suppressed ->
                appendLine()
                appendLine("SUPPRESSED #${index + 1}: ${suppressed.stackTraceToString()}")
            }
        }
    }

    fun saveReport(context: Context, report: String) {
        val target = File(context.applicationContext.filesDir, REPORT_FILE)
        writeAtomically(target, report)
    }

    fun readReport(context: Context): String? {
        val target = File(context.applicationContext.filesDir, REPORT_FILE)
        return runCatching { if (target.isFile) target.readText() else null }.getOrNull()
    }

    fun clearReport(context: Context) {
        runCatching { File(context.applicationContext.filesDir, REPORT_FILE).delete() }
    }

    fun markCameraRunStarted(context: Context) {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ApplicationProcessName.current()
        } else {
            context.packageName + ":camera"
        }
        val marker = "${Process.myPid()}|${System.currentTimeMillis()}|$processName"
        writeAtomically(File(context.applicationContext.filesDir, RUN_MARKER_FILE), marker)
    }

    fun clearCameraRunMarker(context: Context) {
        runCatching { File(context.applicationContext.filesDir, RUN_MARKER_FILE).delete() }
    }

    /**
     * Called when the diagnostics Activity returns to the foreground.
     * If the isolated camera process disappeared without closing its run marker, preserve
     * any Java crash report; otherwise create a useful report for native/HAL/process death.
     */
    fun detectUnexpectedCameraExit(context: Context): Boolean {
        val markerFile = File(context.applicationContext.filesDir, RUN_MARKER_FILE)
        if (!markerFile.isFile) return false

        val parts = runCatching { markerFile.readText().trim().split("|") }.getOrNull()
        val expectedPid = parts?.getOrNull(0)?.toIntOrNull()
        val startedAt = parts?.getOrNull(1)?.toLongOrNull() ?: 0L
        val expectedProcess = context.packageName + ":camera"

        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val processStillRunning = runCatching {
            manager?.runningAppProcesses?.any { process ->
                process.processName == expectedProcess &&
                    (expectedPid == null || process.pid == expectedPid)
            } == true
        }.getOrDefault(false)

        if (processStillRunning) return false

        val reportFile = File(context.applicationContext.filesDir, REPORT_FILE)
        val javaCrashAlreadySaved = reportFile.isFile && reportFile.lastModified() >= startedAt
        if (!javaCrashAlreadySaved) {
            val whenText = if (startedAt > 0L) {
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(startedAt))
            } else {
                "unknown"
            }
            saveReport(
                context,
                buildString {
                    appendLine("GALAXY CAMERA — CAMERA PROCESS EXITED")
                    appendLine("Last Run Started: $whenText")
                    appendLine("Expected Process: $expectedProcess")
                    appendLine("Expected PID: ${expectedPid ?: "unknown"}")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                    appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine()
                    appendLine("The isolated camera process ended without a normal Activity shutdown.")
                    appendLine("This can indicate a native crash, camera HAL/vendor failure, low-memory kill,")
                    appendLine("or a force-stop. No Java stack trace was delivered to the app.")
                    appendLine()
                    appendLine("Tap COPY REPORT to share this report. Recent device logs may contain the")
                    appendLine("native/CameraService reason if Android makes those lines available to this app.")
                }
            )
        }
        clearCameraRunMarker(context)
        return true
    }

    private fun writeAtomically(target: File, text: String) {
        runCatching {
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, target.name + ".tmp")
            FileOutputStream(temp).use { output ->
                output.write(text.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }.onFailure {
            android.util.Log.e("GalaxyCameraCrashStore", "Could not persist crash data", it)
        }
    }

    private object ApplicationProcessName {
        fun current(): String {
            return runCatching {
                val processNameClass = Class.forName("android.app.Application")
                val method = processNameClass.getDeclaredMethod("getProcessName")
                method.invoke(null) as? String
            }.getOrNull() ?: "unknown"
        }
    }
}
