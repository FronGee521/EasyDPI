package dev.easydpi.app

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import android.util.Log
import dev.easydpi.app.network.EngineRuntime
import java.io.File
import java.util.Date

class EasyDpiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        EngineRuntime.attach(filesDir)
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                File(filesDir, "crash.txt").writeText("${Date()} thread=${thread.name}\n${Log.getStackTraceString(e)}")
            }
            old?.uncaughtException(thread, e)
        }
        if (Build.VERSION.SDK_INT >= 30) runCatching {
            val names = mapOf(1 to "EXIT_SELF", 2 to "SIGNALED", 3 to "LOW_MEMORY", 4 to "CRASH", 5 to "CRASH_NATIVE",
                6 to "ANR", 10 to "USER_REQUESTED", 11 to "USER_STOPPED", 13 to "OTHER")
            getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(packageName, 0, 3)
                .forEach { EngineRuntime.addPrevious("exit> ${names[it.reason] ?: it.reason} ${it.description ?: ""}") }
        }
    }
}
