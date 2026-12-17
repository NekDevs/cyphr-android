package org.cyphr.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.TIRAMISU])
class ClipboardUtilsTest {

    private lateinit var context: Context
    private lateinit var clipboard: ClipboardManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.clearPrimaryClip()
    }

    @After
    fun tearDown() {
        ClipboardAutoClear.cancelAndClearIfActive(context)
        clipboard.clearPrimaryClip()
    }

    @Test
    fun markSensitiveIfSupportedReturnsSameClipData() {
        val label = "test"
        val text = "sensitive content"
        val clip = ClipData.newPlainText(label, text)
        val result = clip.markSensitiveIfSupported()
        assertSame(clip, result)
    }

    @Test
    fun markSensitiveIfSupportedSetsSensitiveFlag() {
        val clip = ClipData.newPlainText("test", "secret")
        clip.markSensitiveIfSupported()
        val extras = clip.description.extras
        assertNotNull(extras)
        assertTrue(extras!!.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
    }

    @Test
    fun copySensitiveAndScheduleClearClearsMatchingClipboardAfterDelay() {
        ClipboardAutoClear.copySensitiveAndScheduleClear(
            context = context,
            label = "Cyphr",
            text = "secret plaintext",
            delayMs = 1_000L
        )
        assertEquals("secret plaintext", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertTrue(ClipboardAutoClear.hasPendingClear())

        shadowOf(Looper.getMainLooper()).idleFor(1_100L, TimeUnit.MILLISECONDS)

        assertFalse(ClipboardAutoClear.hasPendingClear())
        assertNull(clipboard.primaryClip)
    }

    @Test
    fun copySensitiveAndScheduleClearPreservesNewerUnrelatedClip() {
        ClipboardAutoClear.copySensitiveAndScheduleClear(
            context = context,
            label = "Cyphr",
            text = "secret plaintext",
            delayMs = 1_000L
        )
        clipboard.setPrimaryClip(ClipData.newPlainText("other", "unrelated user copy"))

        shadowOf(Looper.getMainLooper()).idleFor(1_100L, TimeUnit.MILLISECONDS)

        assertEquals("unrelated user copy", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun cancelAndClearIfActiveClearsMatchingClipImmediately() {
        ClipboardAutoClear.copySensitiveAndScheduleClear(
            context = context,
            label = "Cyphr",
            text = "secret plaintext",
            delayMs = 30_000L
        )
        ClipboardAutoClear.cancelAndClearIfActive(context)

        assertFalse(ClipboardAutoClear.hasPendingClear())
        assertNull(clipboard.primaryClip)
    }
}
