package org.cyphr.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.cyphrTextFieldColors
import org.cyphr.app.ui.theme.CyphrTokens
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ReportBugScreen(
    onNavigateBack: () -> Unit
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var whatHappened by remember { mutableStateOf("") }
    var stepsToReproduce by remember { mutableStateOf("") }
    var expectedBehavior by remember { mutableStateOf("") }
    var autoInfo by remember { mutableStateOf("") }
    var isSharing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        autoInfo = withContext(Dispatchers.IO) { buildAutoInfo(context) }
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.report_title),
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
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                OutlinedTextField(
                    value = whatHappened,
                    onValueChange = { whatHappened = it },
                    label = { Text(stringResource(R.string.report_what_label)) },
                    shape = RoundedCornerShape(18.dp),
                    colors = cyphrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = stepsToReproduce,
                    onValueChange = { stepsToReproduce = it },
                    label = { Text(stringResource(R.string.report_steps_label)) },
                    shape = RoundedCornerShape(18.dp),
                    colors = cyphrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = expectedBehavior,
                    onValueChange = { expectedBehavior = it },
                    label = { Text(stringResource(R.string.report_expected_label)) },
                    shape = RoundedCornerShape(18.dp),
                    colors = cyphrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                Spacer(modifier = Modifier.height(22.dp))

                CyphrCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.report_auto_heading),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.ink
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = autoInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.report_contact_heading),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.report_contact_email),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        try {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:Cyphrorg@proton.me")
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                        } catch (_: Exception) {
                            Log.w("CyphrReport", "email intent failed")
                        }
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.report_contact_x),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                    data = Uri.parse("https://x.com/CyphrProject")
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Log.w("CyphrReport", "x intent failed")
                        }
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                @Suppress("LocalContextGetResourceValueCall")
                CyphrPrimaryPillButton(
                    text = stringResource(R.string.report_share_button),
                    isLoading = isSharing,
                    onClick = {
                        if (whatHappened.isBlank()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.report_what_required)
                                )
                            }
                            return@CyphrPrimaryPillButton
                        }
                        if (isSharing) return@CyphrPrimaryPillButton
                        isSharing = true
                        scope.launch {
                            try {
                                val report = withContext(Dispatchers.IO) {
                                    buildReport(context, whatHappened, stepsToReproduce, expectedBehavior)
                                }
                                val fileUri = withContext(Dispatchers.IO) {
                                    writeReportFile(context, report)
                                }
                                if (fileUri != null) {
                                    try {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.report_subject))
                                            putExtra(Intent.EXTRA_STREAM, fileUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.report_share_button)))
                                    } catch (_: Exception) {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.report_share_error)
                                        )
                                    }
                                } else {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.report_share_error)
                                    )
                                }
                            } finally {
                                isSharing = false
                            }
                        }
                    },
                    enabled = !isSharing,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun getAppVersion(context: Context): String {
    return try {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        "${pkgInfo.versionName ?: "?"} (${pkgInfo.longVersionCode})"
    } catch (_: Exception) { "?" }
}

private fun buildAutoInfo(context: Context): String {
    val appVersion = getAppVersion(context)
    val device = "${Build.MANUFACTURER} ${Build.MODEL}"
    val os = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"

    val biometric = if (AppSettings.isBiometricUnlockEnabled(context))
        context.getString(R.string.report_info_enabled) else context.getString(R.string.report_info_disabled)
    val onboarding = if (AppSettings.isOnboardingCompleted(context))
        context.getString(R.string.report_info_yes) else context.getString(R.string.report_info_no)

    val crashLog = try {
        val crashFile = File(context.filesDir, "crash-log.txt")
        if (crashFile.exists()) crashFile.readText().take(2000)
        else context.getString(R.string.report_info_no_crash)
    } catch (_: Exception) { context.getString(R.string.report_info_no_crash) }

    return buildString {
        appendLine(context.getString(R.string.report_info_biometric) + ": $biometric")
        appendLine(context.getString(R.string.report_info_onboarding) + ": $onboarding")
        appendLine()
        append("App: $appVersion | Device: $device | $os")
        appendLine()
        appendLine()
        appendLine("=== Crash Log ===")
        append(crashLog)
    }
}

private fun buildReport(
    context: Context,
    whatHappened: String,
    stepsToReproduce: String,
    expectedBehavior: String
): String {
    val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'"))
    val appVersion = getAppVersion(context)
    val device = "${Build.MANUFACTURER} ${Build.MODEL}"
    val os = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"

    val biometric = if (AppSettings.isBiometricUnlockEnabled(context)) "enabled" else "disabled"
    val onboarding = if (AppSettings.isOnboardingCompleted(context)) "yes" else "no"

    val crashLog = try {
        val crashFile = File(context.filesDir, "crash-log.txt")
        if (crashFile.exists()) crashFile.readText() else "No crash logs recorded"
    } catch (_: Exception) { "No crash logs recorded" }

    return buildString {
        appendLine("=== Cyphr Bug Report ===")
        appendLine("Date: $timestamp")
        appendLine()
        appendLine("=== App Info ===")
        appendLine("Version: $appVersion")
        appendLine("Device: $device")
        appendLine("OS: $os")
        appendLine()
        appendLine("=== App Settings ===")
        appendLine("Biometric Unlock: $biometric")
        appendLine("Onboarding: $onboarding")
        appendLine()
        appendLine("=== Crash Log ===")
        appendLine(crashLog)
        appendLine()
        appendLine("=== What Happened ===")
        appendLine(whatHappened.ifBlank { "(not provided)" })
        appendLine()
        appendLine("=== Steps to Reproduce ===")
        appendLine(stepsToReproduce.ifBlank { "(not provided)" })
        appendLine()
        appendLine("=== Expected Behavior ===")
        appendLine(expectedBehavior.ifBlank { "(not provided)" })
        appendLine()
        appendLine("=== Contact ===")
        appendLine("Email: Cyphrorg@proton.me")
        appendLine("X: https://x.com/CyphrProject")
    }
}

private fun writeReportFile(context: Context, report: String): Uri? {
    return try {
        val reportsDir = File(context.cacheDir, "reports")
        reportsDir.mkdirs()
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val file = File(reportsDir, "cyphr-bug-report-$timestamp.txt")
        file.writeText(report)
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    } catch (_: Exception) {
        null
    }
}
