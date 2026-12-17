package org.cyphr.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.util.Log
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Collections
import java.time.Instant
import java.util.LinkedHashMap
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.ClipboardAutoClear
import org.cyphr.app.R
import org.cyphr.app.crypto.CryptoFeatureFlag
import org.cyphr.app.crypto.MessageLogStore
import org.cyphr.app.crypto.PAYLOAD_BEGIN_DELIMITER
import org.cyphr.app.crypto.PAYLOAD_END_DELIMITER
import org.cyphr.app.crypto.PayloadDecryptOutcome
import org.cyphr.app.crypto.PayloadDecryptor
import org.cyphr.app.crypto.StoredMessage
import org.cyphr.app.crypto.CyphrConstants

class CyphrAccessibilityService : AccessibilityService() {

    private companion object {
        private const val TAG = "CyphrAccessibility"
        private const val SCAN_COOLDOWN_MS = 500L
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var lastScanTimestamp = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val shownPayloads: MutableSet<String> = Collections.newSetFromMap(
        Collections.synchronizedMap(object : LinkedHashMap<String, Boolean>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                return size > 100
            }
        })
    )
    private val failedPayloads: MutableSet<String> = Collections.newSetFromMap(
        Collections.synchronizedMap(object : LinkedHashMap<String, Boolean>() {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                return size > 100
            }
        })
    )
    private var overlayView: View? = null
    private var lastPayload: String? = null
    private var lastShownResult: DecryptResult? = null
    private var timedOutResult: DecryptResult? = null
    private var pendingDismissRunnable: Runnable? = null
    private var scanJob: kotlinx.coroutines.Job? = null

    private val PAYLOAD_REGEX = Regex(
        "${PAYLOAD_BEGIN_DELIMITER}[A-Za-z0-9_-]+${PAYLOAD_END_DELIMITER}"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!CryptoFeatureFlag.isEnabled) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                scanForPayloads()
            }
            else -> {}
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        ClipboardAutoClear.cancelAndClearIfActive(this)
        scope.cancel()
        dismissOverlay()
        super.onDestroy()
    }

    private fun scanForPayloads() {
        val now = System.currentTimeMillis()
        if (now - lastScanTimestamp < SCAN_COOLDOWN_MS) return
        lastScanTimestamp = now
        if (scanJob?.isActive == true) return

        val root = rootInActiveWindow ?: return
        val candidates = ArrayList<ScanResult>()
        try {
            collectPayloadsRecursive(root, candidates, HashSet())
        } finally {
            root.recycle()
        }

        val pending = candidates.filter {
            it.payloadText !in shownPayloads && it.payloadText !in failedPayloads
        }
        val cachedTimedOut = timedOutResult
        if (cachedTimedOut != null && pending.any { it.payloadText == cachedTimedOut.payloadText }) {
            timedOutResult = null
            shownPayloads.add(cachedTimedOut.payloadText)
            lastPayload = cachedTimedOut.payloadText
            showBottomBar(cachedTimedOut)
            return
        }
        if (pending.isNotEmpty()) {
            tryDecryptCandidates(pending)
        }
    }

    private fun collectPayloadsRecursive(
        node: AccessibilityNodeInfo,
        results: MutableList<ScanResult>,
        seen: MutableSet<String>
    ) {
        if (node.isPassword) return

        val text = node.text?.toString() ?: node.contentDescription?.toString() ?: ""
        if (text.isNotEmpty()) {
            for (match in PAYLOAD_REGEX.findAll(text)) {
                val payload = match.value
                if (seen.add(payload)) {
                    val bounds = Rect()
                    node.getBoundsInScreen(bounds)
                    results.add(ScanResult(payloadText = payload, bounds = bounds))
                }
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try {
                collectPayloadsRecursive(child, results, seen)
            } finally {
                child.recycle()
            }
        }
    }

    private fun tryDecryptCandidates(candidates: List<ScanResult>) {
        scanJob = scope.launch {
            val ctx = this@CyphrAccessibilityService
            val result = withContext(Dispatchers.IO) {
                for (candidate in candidates) {
                    if (candidate.payloadText in shownPayloads || candidate.payloadText in failedPayloads) {
                        continue
                    }
                    when (val outcome = PayloadDecryptor.decryptAcrossProfiles(ctx, candidate.payloadText)) {
                        is PayloadDecryptOutcome.Success -> {
                            shownPayloads.add(candidate.payloadText)
                            val decoded = outcome.decoded
                            val timestamp = CyphrConstants.ISO_8601.format(Instant.now())
                            val storedMsg = StoredMessage(
                                messageId = UUID.randomUUID().toString(),
                                profileUuid = outcome.profileUuid,
                                senderContactUuid = outcome.senderCheck.senderContactUuid,
                                senderDisplayName = outcome.senderCheck.senderName,
                                senderFingerprint = outcome.senderCheck.senderFingerprint,
                                replayCounter = decoded.replayCounter,
                                messageText = decoded.messageText.decodeToString(),
                                rawPayload = candidate.payloadText,
                                decryptedAt = timestamp,
                                keyEpoch = decoded.keyEpoch
                            )
                            try {
                                MessageLogStore.saveMessage(ctx, storedMsg)
                            } catch (e: Exception) {
                                Log.w(TAG, "MessageLog save failed: ${e::class.simpleName}")
                            }

                            return@withContext DecryptResult(
                                messageText = decoded.messageText.decodeToString(),
                                senderName = outcome.senderCheck.senderName,
                                profileName = outcome.profileDisplayName ?: outcome.profileUuid,
                                payloadText = candidate.payloadText,
                                bounds = candidate.bounds
                            )
                        }
                        PayloadDecryptOutcome.ReplayRejected,
                        PayloadDecryptOutcome.NoProfileKeys,
                        PayloadDecryptOutcome.Failed -> {
                            failedPayloads.add(candidate.payloadText)
                        }
                    }
                }
                null
            }

            if (result != null) {
                lastPayload = result.payloadText
                Log.d(TAG, "Decrypt succeeded, showing bottom bar")
                showBottomBar(result)
            } else {
                Log.w(TAG, "Decrypt returned null, no bar shown")
            }
        }
    }

    private fun dpf(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private fun showBottomBar(result: DecryptResult) {
        dismissOverlay()

        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        val backdropColor = if (isDark) 0x99000000.toInt() else 0x88000000.toInt()
        val barBg = if (isDark) 0xFF1E1E1E.toInt() else 0xFFFFFFFF.toInt()
        val senderColor = if (isDark) 0xFF90CAF9.toInt() else 0xFF1976D2.toInt()
        val textColor = if (isDark) 0xFFE0E0E0.toInt() else 0xFF212121.toInt()
        val captionColor = if (isDark) 0xFF9E9E9E.toInt() else 0xFF757575.toInt()
        val buttonColor = if (isDark) 0xFF90CAF9.toInt() else 0xFF1976D2.toInt()
        val dividerColor = if (isDark) 0xFF333333.toInt() else 0xFFE0E0E0.toInt()

        val barDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(barBg)
            val r = dpf(16f)
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpf(16f).toInt(), dpf(12f).toInt(), dpf(16f).toInt(), dpf(8f).toInt())
            background = barDrawable
            clipToOutline = true
            elevation = dpf(8f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setOutlineAmbientShadowColor(0x40000000.toInt())
                setOutlineSpotShadowColor(0x40000000.toInt())
            }
            setOnClickListener {}
        }

        val senderText = if (result.senderName != null) {
            getString(R.string.overlay_from, result.senderName)
        } else {
            getString(R.string.overlay_from_unknown)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        headerRow.addView(TextView(this).apply {
            text = getString(R.string.overlay_sender_header, senderText)
            setTextColor(senderColor)
            textSize = 13f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = getString(R.string.overlay_copy)
            setTextColor(buttonColor)
            textSize = 12f
            setOnClickListener {
                ClipboardAutoClear.copySensitiveAndScheduleClear(
                    context = this@CyphrAccessibilityService,
                    label = "Cyphr decrypted",
                    text = result.messageText
                )
            }
        })
        headerRow.addView(Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = "\u2716"
            setTextColor(captionColor)
            textSize = 14f
            setOnClickListener { dismissOverlay(userInitiated = true) }
        })
        bar.addView(headerRow)

        val dividerLine = View(this).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpf(0.5f).toInt()
            ).also { it.topMargin = dpf(6f).toInt(); it.bottomMargin = dpf(6f).toInt() }
        }
        bar.addView(dividerLine)

        val maxMsgHeight = dpf(180f).toInt()
        val msgScroll = object : ScrollView(this) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(
                    widthMeasureSpec,
                    MeasureSpec.makeMeasureSpec(maxMsgHeight, MeasureSpec.AT_MOST)
                )
            }
        }
        msgScroll.addView(TextView(this).apply {
            text = result.messageText
            setTextColor(textColor)
            textSize = 15f
            setLineSpacing(dpf(3f), 1f)
        })
        bar.addView(msgScroll)

        val displayPayload = if (result.payloadText.length > 55) {
            result.payloadText.take(52) + "\u2026"
        } else {
            result.payloadText
        }
        bar.addView(TextView(this).apply {
            text = getString(R.string.overlay_payload, displayPayload)
            setTextColor(captionColor)
            textSize = 11f
            setPadding(0, dpf(4f).toInt(), 0, 0)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backdropColor)
            setOnClickListener { dismissOverlay(userInitiated = true) }
        }
        outer.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        })
        outer.addView(bar)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try {
            pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
            wm.addView(outer, params)
            overlayView = outer
            lastShownResult = result
            timedOutResult = null

            val dismissRunnable = Runnable { dismissOverlay(timedOut = true) }
            pendingDismissRunnable = dismissRunnable
            mainHandler.postDelayed(dismissRunnable, 30_000L)
        } catch (e: Exception) {
            Log.w(TAG, "Bottom bar show failed: ${e::class.simpleName}")
        }
    }

    private fun dismissOverlay(userInitiated: Boolean = false, timedOut: Boolean = false) {
        pendingDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingDismissRunnable = null
        overlayView?.let { view ->
            try {
                val wm = getSystemService(WINDOW_SERVICE) as? WindowManager ?: return@let
                wm.removeView(view)
            } catch (e: Exception) {
                Log.w(TAG, "Overlay dismiss failed: ${e::class.simpleName}")
            }
        }
        overlayView = null
        if (userInitiated) {
            lastPayload = null
            lastShownResult = null
            timedOutResult = null
            shownPayloads.clear()
        } else if (timedOut && lastPayload != null) {
            shownPayloads.remove(lastPayload)
            timedOutResult = lastShownResult
            lastPayload = null
            lastShownResult = null
        }
    }

    private data class ScanResult(
        val payloadText: String,
        val bounds: Rect
    )

    private data class DecryptResult(
        val messageText: String,
        val senderName: String?,
        val profileName: String,
        val payloadText: String,
        val bounds: Rect
    )
}
