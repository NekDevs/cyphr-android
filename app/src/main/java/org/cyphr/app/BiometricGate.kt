package org.cyphr.app

import android.content.Context
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.theme.CyphrTokens
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

@Composable
fun BiometricGate(
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var attempt by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPromptShowing by remember { mutableStateOf(false) }
    var lifecycleState by remember { mutableStateOf(Lifecycle.State.INITIALIZED) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        lifecycleState = lifecycleOwner.lifecycle.currentState
        val observer = LifecycleEventObserver { _, _ ->
            lifecycleState = lifecycleOwner.lifecycle.currentState
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    @Suppress("LocalContextGetResourceValueCall")
    LaunchedEffect(attempt, isStarted) {
        val currentActivity = activity
        if (currentActivity == null || currentActivity.isFinishing || currentActivity.isDestroyed) return@LaunchedEffect
        if (!isStarted) return@LaunchedEffect
        if (isPromptShowing) return@LaunchedEffect

        if (attempt > 0) delay(300)
        isPromptShowing = true
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(currentActivity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                isPromptShowing = false
                onUnlocked()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                isPromptShowing = false
                errorMessage = when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> null
                    BiometricPrompt.ERROR_LOCKOUT -> context.getString(R.string.biometric_lockout)
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> context.getString(R.string.biometric_locked_permanent)
                    else -> errString.toString()
                }
            }
            override fun onAuthenticationFailed() {
            }
        })
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.biometric_prompt_title))
            .setSubtitle(context.getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        try {
            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Log.w("CyphrBio", "BiometricGate authenticate failed: ${e.message}")
            isPromptShowing = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.biometric_locked_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.biometric_locked_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        val em = errorMessage
        if (em != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = em,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            contentAlignment = Alignment.Center
        ) {
            CyphrPrimaryPillButton(
                text = stringResource(R.string.biometric_retry),
                onClick = {
                    attempt++
                    errorMessage = null
                }
            )
        }
    }
}

fun isBiometricAvailable(context: Context): Boolean {
    return try {
        val manager = BiometricManager.from(context)
        manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    } catch (_: Exception) {
        Log.w("CyphrBio", "isBiometricAvailable failed")
        false
    }
}

@Composable
fun BiometricAuthTrigger(
    trigger: Boolean,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current

    var attempt by remember { mutableIntStateOf(0) }
    var wasTriggered by remember { mutableStateOf(false) }
    var isPromptShowing by remember { mutableStateOf(false) }
    var lifecycleState by remember { mutableStateOf(Lifecycle.State.INITIALIZED) }

    DisposableEffect(lifecycleOwner) {
        lifecycleState = lifecycleOwner.lifecycle.currentState
        val observer = LifecycleEventObserver { _, _ ->
            lifecycleState = lifecycleOwner.lifecycle.currentState
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(trigger) {
        if (trigger && !wasTriggered) {
            attempt++
            wasTriggered = true
        }
        if (!trigger) {
            wasTriggered = false
            isPromptShowing = false
        }
    }

    val isStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    LaunchedEffect(attempt, isStarted) {
        if (attempt <= 0) return@LaunchedEffect
        val currentActivity = activity
        if (currentActivity == null || currentActivity.isFinishing || currentActivity.isDestroyed) return@LaunchedEffect
        if (!isStarted) return@LaunchedEffect
        if (isPromptShowing) return@LaunchedEffect

        isPromptShowing = true
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(currentActivity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                isPromptShowing = false
                onSuccess()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                isPromptShowing = false
                onError(
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) null
                    else errString.toString()
                )
            }
            override fun onAuthenticationFailed() {}
        })
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        try {
            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Log.w("CyphrBio", "BiometricAuthTrigger authenticate failed: ${e.message}")
            isPromptShowing = false
        }
    }
}
