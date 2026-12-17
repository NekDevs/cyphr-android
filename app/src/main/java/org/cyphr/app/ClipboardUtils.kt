package org.cyphr.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle

fun ClipData.markSensitiveIfSupported(): ClipData {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
        description.extras = extras
    }
    return this
}

object ClipboardAutoClear {
    const val DEFAULT_DELAY_MS = 30_000L

    private val handler = Handler(Looper.getMainLooper())
    private var pendingRunnable: Runnable? = null
    private var pendingExpectedText: String? = null

    @Synchronized
    fun copySensitiveAndScheduleClear(
        context: Context,
        label: String,
        text: String,
        delayMs: Long = DEFAULT_DELAY_MS
    ) {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text).markSensitiveIfSupported()
        cm.setPrimaryClip(clip)

        pendingRunnable?.let { handler.removeCallbacks(it) }
        pendingExpectedText = text
        val runnable = Runnable {
            synchronized(this) {
                if (pendingExpectedText == text) {
                    pendingRunnable = null
                    pendingExpectedText = null
                }
            }
            clearIfMatches(appContext, text)
        }
        pendingRunnable = runnable
        handler.postDelayed(runnable, delayMs)
    }

    fun clearIfMatches(context: Context, expectedText: String) {
        try {
            val cm = context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clip = cm.primaryClip
            val currentText = if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).text?.toString()
            } else null
            if (currentText == expectedText) {
                cm.clearPrimaryClip()
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun cancelAndClearIfActive(context: Context) {
        val expected = pendingExpectedText
        val runnable = pendingRunnable
        pendingRunnable = null
        pendingExpectedText = null
        if (runnable != null) {
            handler.removeCallbacks(runnable)
            if (expected != null) {
                clearIfMatches(context, expected)
            }
        }
    }

    @Synchronized
    fun hasPendingClear(): Boolean = pendingRunnable != null
}
