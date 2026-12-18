package org.cyphr.app

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import android.view.inputmethod.InputMethodManager
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.accessibility.CyphrAccessibilityService
import org.cyphr.app.keyboard.CyphrKeyboardService
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToReportBug: () -> Unit = {}
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var biometricEnabled by remember { mutableStateOf(false) }
    var biometricAvailable by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var imeEnabled by remember { mutableStateOf(false) }
    var a11yEnabled by remember { mutableStateOf(false) }

    suspend fun refreshStatus() {
        biometricEnabled = withContext(Dispatchers.IO) { AppSettings.isBiometricUnlockEnabled(context) }
        biometricAvailable = isBiometricAvailable(context)
        imeEnabled = isImeEnabled(context)
        a11yEnabled = isAccessibilityServiceEnabled(context)
        loaded = true
    }

    LaunchedEffect(refreshTrigger) {
        refreshStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.settings_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        MaxWidthBox(modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
            CyphrCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_biometric_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (biometricAvailable) stringResource(R.string.settings_biometric_desc_available)
                                   else stringResource(R.string.settings_biometric_desc_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                    Spacer(modifier = Modifier.padding(start = 16.dp))
                    Switch(
                        checked = biometricEnabled && biometricAvailable,
                        onCheckedChange = { enabled ->
                            @Suppress("LocalContextGetResourceValueCall")
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        AppSettings.setBiometricUnlockEnabled(context, enabled)
                                    }
                                    val persisted = withContext(Dispatchers.IO) {
                                        AppSettings.isBiometricUnlockEnabled(context)
                                    }
                                    biometricEnabled = persisted
                                    if (persisted != enabled) {
                                        snackbarHostState.showSnackbar(context.getString(R.string.settings_biometric_update_error))
                                    }
                                } catch (e: Exception) {
                                    biometricEnabled = !enabled
                                    snackbarHostState.showSnackbar(context.getString(R.string.settings_save_error, e.message))
                                }
                            }
                        },
                        enabled = biometricAvailable && loaded
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = stringResource(R.string.settings_section_keyboard),
                style = MaterialTheme.typography.titleSmall,
                color = tokens.muted,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )

            CyphrCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.settings_keyboard_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_keyboard_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CyphrStatusPill(
                            text = if (imeEnabled) stringResource(R.string.settings_enabled_status) else stringResource(R.string.settings_disabled_status),
                            tone = if (imeEnabled) PillTone.Verified else PillTone.Danger
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        CyphrPrimaryPillButton(
                            text = stringResource(R.string.settings_enable_button),
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            CyphrCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.settings_screen_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_screen_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CyphrStatusPill(
                            text = if (a11yEnabled) stringResource(R.string.settings_enabled_status) else stringResource(R.string.settings_disabled_status),
                            tone = if (a11yEnabled) PillTone.Verified else PillTone.Danger
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        CyphrPrimaryPillButton(
                            text = stringResource(R.string.settings_enable_button),
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            val currentVersion = remember(context) { getAppVersionName(context) }
            val openReleases: () -> Unit = {
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/NekDevs/cyphr-android/releases/latest"))
                    )
                } catch (_: Exception) {
                    @Suppress("LocalContextGetResourceValueCall")
                    scope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.settings_open_url_error))
                    }
                }
            }

            CyphrCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = openReleases
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_check_updates_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_current_version, currentVersion),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                    Spacer(modifier = Modifier.padding(start = 12.dp))
                    CyphrPrimaryPillButton(
                        text = stringResource(R.string.settings_check_updates_button),
                        onClick = openReleases
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            CyphrCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToReportBug
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.report_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.report_contact_heading) + ": " + stringResource(R.string.report_contact_email),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                }
            }
            }
        }
    }
}

private fun getAppVersionName(context: android.content.Context): String {
    return try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
    } catch (_: Exception) {
        "—"
    }
}

private fun isImeEnabled(context: android.content.Context): Boolean {
    val imeId = ComponentName(context, CyphrKeyboardService::class.java).flattenToShortString()
    val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
    return imm.enabledInputMethodList.any { it.id == imeId }
}

private fun isAccessibilityServiceEnabled(context: android.content.Context): Boolean {
    val component = ComponentName(context, CyphrAccessibilityService::class.java)
    val shortId = component.flattenToShortString()
    val fullId = component.flattenToString()
    return try {
        val am = context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        am.getEnabledAccessibilityServiceList(-1).any { it.id == shortId || it.id == fullId }
    } catch (_: SecurityException) {
        false
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SettingsScreenPreview() {
    CyphrTheme { SettingsScreen(onNavigateBack = {}) }
}
