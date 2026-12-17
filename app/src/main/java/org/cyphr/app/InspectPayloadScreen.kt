package org.cyphr.app

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.ContactKeyStore
import org.cyphr.app.crypto.CryptoFeatureFlag
import org.cyphr.app.crypto.DecodedPayload
import org.cyphr.app.crypto.ExchangeBlob
import org.cyphr.app.crypto.MessageLogStore
import org.cyphr.app.crypto.PAYLOAD_BEGIN_DELIMITER
import org.cyphr.app.crypto.PAYLOAD_END_DELIMITER
import org.cyphr.app.crypto.PayloadDecryptOutcome
import org.cyphr.app.crypto.PayloadDecryptor
import org.cyphr.app.crypto.ReplayProtectionStore
import org.cyphr.app.crypto.StoredMessage
import org.cyphr.app.crypto.CyphrConstants
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrNestedCard
import org.cyphr.app.ui.CyphrOutlinedPillButton
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.cyphrTextFieldColors
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens
import java.time.Instant
import java.util.UUID

@Composable
fun InspectPayloadScreen(onNavigateBack: () -> Unit) {
    val tokens = CyphrTokens
    var payloadInput by rememberSaveable { mutableStateOf("") }
    var contactNameInput by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var inspectResult by remember { mutableStateOf<String?>(null) }
    var inspectError by remember { mutableStateOf<String?>(null) }
    var inspectProfileLabel by remember { mutableStateOf<String?>(null) }
    var inspectSenderLabel by remember { mutableStateOf<String?>(null) }
    var inspectSenderIsWarning by remember { mutableStateOf(false) }
    var lastDecoded by remember { mutableStateOf<DecodedPayload?>(null) }
    var lastProfileUuid by remember { mutableStateOf<String?>(null) }
    var lastProfileName by remember { mutableStateOf<String?>(null) }
    var lastSenderName by remember { mutableStateOf<String?>(null) }
    var lastSenderFingerprint by remember { mutableStateOf<String?>(null) }
    var lastSenderContactUuid by remember { mutableStateOf<String?>(null) }
    var isSavedToLog by remember { mutableStateOf(false) }
    var showSaveContactDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    @Suppress("LocalContextGetResourceValueCall")
    suspend fun performInspect() {
        if (payloadInput.isBlank()) {
            inspectResult = null
            inspectError = null
            inspectProfileLabel = null
            inspectSenderLabel = null
            inspectSenderIsWarning = false
            lastDecoded = null
            return
        }

        val activeUuid = CryptoState.activeProfileUuid
        val activeKeyset = CryptoState.profileKeysetBytes
        val outcome = withContext(Dispatchers.IO) {
            PayloadDecryptor.decryptAcrossProfiles(
                context = context,
                encodedPayload = payloadInput,
                activeProfileUuid = activeUuid,
                activeKeysetBytes = activeKeyset
            )
        }

        when (outcome) {
            is PayloadDecryptOutcome.Success -> {
                isSavedToLog = false
                inspectError = null
                val decoded = outcome.decoded
                val matchedProfileName = if (outcome.usedActiveProfile) null else outcome.profileDisplayName
                lastDecoded = decoded
                lastProfileUuid = outcome.profileUuid
                lastProfileName = matchedProfileName
                lastSenderName = outcome.senderCheck.senderName
                lastSenderFingerprint = outcome.senderCheck.senderFingerprint
                lastSenderContactUuid = outcome.senderCheck.senderContactUuid

                inspectProfileLabel = matchedProfileName?.let {
                    context.getString(R.string.inspect_decrypted_with, it)
                }
                if (outcome.senderCheck.senderName != null) {
                    val qualifier = when {
                        outcome.senderCheck.keyChanged -> context.getString(R.string.inspect_unverified_key_changed)
                        outcome.senderCheck.status != "verified" -> context.getString(R.string.inspect_unverified)
                        else -> ""
                    }
                    inspectSenderLabel = context.getString(R.string.inspect_from_prefix, outcome.senderCheck.senderName, qualifier).trimEnd('\n')
                    inspectSenderIsWarning = outcome.senderCheck.keyChanged || outcome.senderCheck.status != "verified"
                } else if (outcome.senderCheck.senderFingerprint != null) {
                    inspectSenderLabel = context.getString(R.string.inspect_from_unknown, outcome.senderCheck.senderFingerprint)
                    inspectSenderIsWarning = true
                } else {
                    inspectSenderLabel = null
                    inspectSenderIsWarning = false
                }
                inspectResult = decoded.messageText.decodeToString()
            }
            PayloadDecryptOutcome.ReplayRejected -> {
                isSavedToLog = false
                lastDecoded = null
                lastProfileUuid = null
                lastProfileName = null
                lastSenderName = null
                lastSenderFingerprint = null
                lastSenderContactUuid = null
                inspectProfileLabel = null
                inspectSenderLabel = null
                inspectSenderIsWarning = false
                inspectResult = null
                inspectError = context.getString(R.string.inspect_replay_detected)
            }
            PayloadDecryptOutcome.NoProfileKeys -> {
                isSavedToLog = false
                lastDecoded = null
                lastProfileUuid = null
                lastProfileName = null
                lastSenderName = null
                lastSenderFingerprint = null
                lastSenderContactUuid = null
                inspectProfileLabel = null
                inspectSenderLabel = null
                inspectSenderIsWarning = false
                inspectResult = null
                inspectError = context.getString(R.string.inspect_no_keys)
            }
            PayloadDecryptOutcome.Failed -> {
                isSavedToLog = false
                lastDecoded = null
                lastProfileUuid = null
                lastProfileName = null
                lastSenderName = null
                lastSenderFingerprint = null
                lastSenderContactUuid = null
                inspectProfileLabel = null
                inspectSenderLabel = null
                inspectSenderIsWarning = false
                inspectResult = null
                inspectError = context.getString(R.string.inspect_decryption_failed)
            }
        }
    }

    LaunchedEffect(PendingPayload.inspectTrigger) {
        val pending = PendingPayload.inspectPayload
        if (pending != null) {
            payloadInput = pending
            PendingPayload.inspectPayload = null
            performInspect()
        }
    }

    if (showSaveContactDialog) {
        lastDecoded?.let { decoded ->
            val fp = lastSenderFingerprint
            val defaultName = if (fp != null) stringResource(R.string.contacts_name_template, fp) else ""
            val myBlobForClipboard = remember { CryptoState.getMyExchangeBlob() }
            AlertDialog(
            onDismissRequest = { showSaveContactDialog = false },
            title = { Text(stringResource(R.string.inspect_save_sender_title)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.inspect_sender_fingerprint, lastSenderFingerprint ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = contactNameInput,
                        onValueChange = { contactNameInput = it },
                        label = { Text(stringResource(R.string.contacts_display_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = contactNameInput.ifBlank { defaultName }
                    val senderKey = decoded.senderPublicKeyBytes ?: return@TextButton
                    val senderFingerprint = ExchangeBlob.fingerprint(senderKey)
                    @Suppress("LocalContextGetResourceValueCall")
                    scope.launch {
                        try {
                            val profileUuid = lastProfileUuid ?: CryptoState.activeProfileUuid
                            val contactUuid = withContext(Dispatchers.IO) {
                                val existingUuid = ContactKeyStore.findContactByFingerprint(
                                    context, profileUuid, senderFingerprint
                                )
                                val existing = existingUuid?.let {
                                    ContactKeyStore.getContact(context, profileUuid, it)
                                }
                                val targetUuid = existingUuid ?: UUID.randomUUID().toString()
                                val verificationStatus = existing?.status ?: "unverified"
                                ContactKeyStore.saveContactWithFullMetadata(
                                    context = context,
                                    profileUuid = profileUuid,
                                    contactUuid = targetUuid,
                                    displayName = name,
                                    publicKeyBytes = senderKey,
                                    algorithmTag = ExchangeBlob.ALGORITHM_TAG,
                                    keyEpoch = decoded.keyEpoch,
                                    fingerprint = senderFingerprint,
                                    verificationStatus = verificationStatus
                                )
                                ReplayProtectionStore.acceptReceivedCounter(
                                    context, profileUuid, targetUuid, decoded.replayCounter
                                )
                                targetUuid
                            }
                            lastSenderName = name
                            lastSenderContactUuid = contactUuid
                            inspectSenderLabel = context.getString(
                                R.string.inspect_from_prefix,
                                name,
                                context.getString(R.string.inspect_unverified)
                            ).trimEnd('\n')
                            inspectSenderIsWarning = true
                            showSaveContactDialog = false
                            contactNameInput = ""
                            @Suppress("LocalContextGetResourceValueCall")
                            val action = snackbarHostState.showSnackbar(
                                message = context.getString(R.string.contacts_saved_short),
                                actionLabel = myBlobForClipboard?.let { context.getString(R.string.contacts_copy_my_key) }
                            )
                            if (action == SnackbarResult.ActionPerformed && myBlobForClipboard != null) {
                                ClipboardAutoClear.copySensitiveAndScheduleClear(
                                    context = context,
                                    label = context.getString(R.string.share_label),
                                    text = myBlobForClipboard
                                )
                                snackbarHostState.showSnackbar(context.getString(R.string.contacts_my_key_copied))
                            }
                        } catch (e: Exception) {
                            @Suppress("LocalContextGetResourceValueCall")
                            snackbarHostState.showSnackbar(context.getString(R.string.contacts_save_error, e.message))
                        }
                    }
                }) {
                    Text(stringResource(R.string.inspect_save))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSaveContactDialog = false
                    contactNameInput = ""
                }) {
                    Text(stringResource(R.string.inspect_back))
                }
            }
        )
        }
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.inspect_title),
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
                value = payloadInput,
                onValueChange = { payloadInput = it },
                label = { Text(stringResource(R.string.inspect_input_label)) },
                shape = RoundedCornerShape(18.dp),
                colors = cyphrTextFieldColors(),
                trailingIcon = {
                    if (payloadInput.isNotEmpty()) {
                        IconButton(onClick = { payloadInput = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.inspect_clear)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                singleLine = false
            )

            Spacer(modifier = Modifier.height(10.dp))

            CyphrOutlinedPillButton(
                text = stringResource(R.string.inspect_paste_button),
                onClick = {
                    @Suppress("LocalContextGetResourceValueCall")
                    scope.launch {
                        try {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = clipboard?.primaryClip
                            if (clip != null && clip.itemCount > 0) {
                                val text = clip.getItemAt(0).text?.toString()?.trim()
                                if (text != null && text.startsWith(PAYLOAD_BEGIN_DELIMITER) && text.endsWith(PAYLOAD_END_DELIMITER)) {
                                    payloadInput = text
                                    performInspect()
                                    snackbarHostState.showSnackbar(context.getString(R.string.inspect_paste_success))
                                } else {
                                    snackbarHostState.showSnackbar(context.getString(R.string.inspect_no_payload))
                                }
                            } else {
                                snackbarHostState.showSnackbar(context.getString(R.string.inspect_clipboard_empty))
                            }
                        } catch (_: Exception) {
                            snackbarHostState.showSnackbar(context.getString(R.string.inspect_clipboard_error))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            CyphrPrimaryPillButton(
                text = stringResource(R.string.inspect_button),
                isLoading = isLoading,
                onClick = {
                    isLoading = true
                    scope.launch {
                        try {
                            delay(1)
                            performInspect()
                        } finally {
                            isLoading = false
                        }
                    }
                },
                enabled = CryptoFeatureFlag.isEnabled && payloadInput.isNotBlank() && !isLoading,
                modifier = Modifier.fillMaxWidth()
            )

            val errorMsg = inspectError
            AnimatedVisibility(
                visible = errorMsg != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120))
            ) {
                if (errorMsg != null) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        CyphrCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.dangerFg,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = inspectResult != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120))
            ) {
            if (inspectResult != null) {
                Column {
                Spacer(modifier = Modifier.height(14.dp))
                CyphrCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.inspect_decoded_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.ink
                            )
                            TextButton(
                                onClick = {
                                    val messageText = inspectResult
                                    if (messageText != null) {
                                        @Suppress("LocalContextGetResourceValueCall")
                                        ClipboardAutoClear.copySensitiveAndScheduleClear(
                                            context = context,
                                            label = context.getString(R.string.clipboard_cyphr_decoded),
                                            text = messageText
                                        )
                                        scope.launch {
                                            @Suppress("LocalContextGetResourceValueCall")
                                            snackbarHostState.showSnackbar(context.getString(R.string.inspect_copied))
                                        }
                                    }
                                }
                            ) {
                                Text(stringResource(R.string.inspect_copy_button))
                            }
                        }
                        if (inspectProfileLabel != null) {
                            Text(
                                text = inspectProfileLabel!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (inspectSenderLabel != null) {
                            Text(
                                text = inspectSenderLabel!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (inspectSenderIsWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        val decoded = lastDecoded
                        if (decoded != null) {
                            Text(
                                text = stringResource(R.string.log_counter, decoded.replayCounter),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        val ir = inspectResult
                        if (ir != null) {
                            SelectionContainer {
                                Text(
                                    text = ir,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        if (decoded != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (decoded.senderPublicKeyBytes != null && lastSenderName == null) {
                                    TextButton(
                                        onClick = {
                                            contactNameInput = ""
                                            showSaveContactDialog = true
                                        }
                                    ) {
                                        Text(stringResource(R.string.inspect_save_as_contact))
                                    }
                                }
                                TextButton(
                                    enabled = !isSavedToLog,
                                    onClick = {
                                        scope.launch {
                                            try {
                                                val profileUuid = lastProfileUuid ?: CryptoState.activeProfileUuid
                                                val msg = StoredMessage(
                                                    messageId = UUID.randomUUID().toString(),
                                                    profileUuid = profileUuid,
                                                    senderContactUuid = lastSenderContactUuid,
                                                    senderDisplayName = lastSenderName,
                                                    senderFingerprint = lastSenderFingerprint,
                                                    replayCounter = decoded.replayCounter,
                                                    messageText = decoded.messageText.decodeToString(),
                                                    rawPayload = payloadInput,
                                                    decryptedAt = CyphrConstants.ISO_8601.format(Instant.now()),
                                                    keyEpoch = decoded.keyEpoch
                                                )
                                                withContext(Dispatchers.IO) {
                                                    MessageLogStore.saveMessage(context, msg)
                                                }
                                                isSavedToLog = true
                                                @Suppress("LocalContextGetResourceValueCall")
                                                snackbarHostState.showSnackbar(context.getString(R.string.inspect_message_saved))
                                            } catch (e: Exception) {
                                                @Suppress("LocalContextGetResourceValueCall")
                                                snackbarHostState.showSnackbar(context.getString(R.string.transform_save_error, e.message))
                                            }
                                        }
                                    }
                                ) {
                                    Text(
                                        stringResource(
                                            if (isSavedToLog) R.string.inspect_saved else R.string.inspect_save
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.inspect_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun InspectPayloadScreenPreview() {
    CyphrTheme {
        InspectPayloadScreen(onNavigateBack = {})
    }
}
