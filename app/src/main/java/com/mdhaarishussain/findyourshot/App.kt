package com.mdhaarishussain.findyourshot

import android.app.Application
import android.os.Build
import java.io.File

/** Keeps a note of the last crash on the phone, so that the person can copy it into a message. Nothing is sent anywhere. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val note = File(filesDir, CRASH)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { note.writeText("Find Your Shot ${BuildConfig.VERSION_NAME}, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n${error.stackTraceToString().take(6000)}") }
            before?.uncaughtException(thread, error)
        }
    }

    companion object { const val CRASH = "last-crash.txt" }
}
