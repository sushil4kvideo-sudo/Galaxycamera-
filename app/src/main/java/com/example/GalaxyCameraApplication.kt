package com.example

import android.app.Application

class GalaxyCameraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Install before any Activity (including the camera Activity) is created.
        CrashReportStore.install(this)
    }
}
