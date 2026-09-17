package org.cyphr.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CyphrApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val appContext = applicationContext

        appScope.launch { AppSettings.preload(appContext) }

        installCrashHandler()
    }

    private fun installCrashHandler() {
        val defaultCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val text = java.io.StringWriter().apply {
                    java.io.PrintWriter(this).use { throwable.printStackTrace(it) }
                }.toString().take(MAX_CRASH_LOG_BYTES)
                java.io.File(filesDir, "crash-log.txt").writeText(text)
            } catch (_: Exception) {
            }
            defaultCrashHandler?.uncaughtException(thread, throwable)
        }
    }

    private companion object {
        const val MAX_CRASH_LOG_BYTES = 64_000
    }
}
