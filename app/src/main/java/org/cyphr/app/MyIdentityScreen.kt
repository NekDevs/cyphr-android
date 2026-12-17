package org.cyphr.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.ProfileKeyManager
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrKeyValueRow
import org.cyphr.app.ui.CyphrNestedCard
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.formatFingerprintGrid
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens

@Composable
fun MyIdentityScreen(
    onNavigateBack: () -> Unit,
    onNavigateToQrCode: (String) -> Unit = {}
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activeUuid = CryptoState.activeProfileUuid
    val activeName = CryptoState.activeProfileName
    val myFingerprint = remember(activeUuid) { CryptoState.getMyFingerprint() }
    val myShortFingerprint = remember(activeUuid) { CryptoState.getMyShortFingerprint() }
    val myBlob = remember(activeUuid) { CryptoState.getMyExchangeBlob() }
    val keyEpoch = CryptoState.profileKeyEpoch
    var recentlyRotated by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        recentlyRotated = withContext(Dispatchers.IO) {
            ProfileKeyManager.isKeyRecentlyRotated(context, CryptoState.activeProfileUuid)
        }
    }

    var showAuthPrompt by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    BiometricAuthTrigger(
        trigger = showAuthPrompt,
        title = stringResource(R.string.identity_biometric_title),
        subtitle = stringResource(R.string.identity_biometric_subtitle),
        onSuccess = {
            showAuthPrompt = false
            showShareSheet = true
        },
        onError = {
            showAuthPrompt = false
        }
    )

    if (showShareSheet && myBlob != null) {
        SharePublicKeySheet(
            blob = myBlob,
            onDismiss = { showShareSheet = false },
            onShowQrCode = {
                showShareSheet = false
                onNavigateToQrCode(myBlob)
            }
        )
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.identity_title),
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
                if (myFingerprint == null || myShortFingerprint == null || myBlob == null) {
                    CyphrCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.identity_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                    return@Column
                }

                if (recentlyRotated) {
                    CyphrCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            CyphrStatusPill(
                                text = stringResource(R.string.identity_key_recently_rotated),
                                tone = PillTone.Warning
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.identity_rotated_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.muted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Header Card
                CyphrCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.ink
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.identity_fingerprint_heading),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.muted
                                )
                            }
                            CyphrStatusPill(
                                text = "Epoch $keyEpoch",
                                tone = PillTone.Neutral
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                CyphrKeyValueRow(
                                    label = stringResource(R.string.identity_short_fingerprint),
                                    value = myShortFingerprint
                                )
                                HorizontalDivider(color = tokens.border)
                                CyphrKeyValueRow(
                                    label = stringResource(R.string.label_key_epoch),
                                    value = keyEpoch.toString()
                                )
                                HorizontalDivider(color = tokens.border)
                                CyphrKeyValueRow(
                                    label = stringResource(R.string.label_algorithm),
                                    value = "HPKE X25519"
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Full Fingerprint Card
                CyphrCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.identity_full_fingerprint),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.muted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                            val chunkedFingerprint = remember(myFingerprint) {
                                formatFingerprintGrid(myFingerprint)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chunkedFingerprint,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = tokens.ink,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                CyphrPrimaryPillButton(
                    text = stringResource(R.string.identity_share_button),
                    onClick = {
                        scope.launch {
                            val bioEnabled = withContext(Dispatchers.IO) {
                                AppSettings.isBiometricUnlockEnabled(context)
                            }
                            if (bioEnabled) {
                                showAuthPrompt = true
                            } else {
                                showShareSheet = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.identity_share_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MyIdentityScreenPreview() {
    CyphrTheme { MyIdentityScreen(onNavigateBack = {}) }
}
