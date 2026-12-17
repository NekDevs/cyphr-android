package org.cyphr.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.ContactKeyMeta
import org.cyphr.app.crypto.ContactKeyStore
import org.cyphr.app.crypto.CryptoFeatureFlag
import org.cyphr.app.crypto.MessageLogStore
import org.cyphr.app.crypto.PayloadEncoder
import org.cyphr.app.crypto.ProfileKeyManager
import org.cyphr.app.crypto.ReplayProtectionStore
import org.cyphr.app.crypto.StoredMessage
import java.time.Instant
import java.util.UUID
import org.cyphr.app.crypto.CyphrConstants
import org.cyphr.app.crypto.ProfileKeyManager.ProfileInfo
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrNestedCard
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.cyphrTextFieldColors
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransformTextScreen(onNavigateBack: () -> Unit) {
    val tokens = CyphrTokens
    var textInput by rememberSaveable { mutableStateOf("") }
    var transformResult by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var contacts by remember { mutableStateOf<List<ContactKeyMeta>>(emptyList()) }
    var selectedContact by remember { mutableStateOf<ContactKeyMeta?>(null) }
    var senderEpoch by remember { mutableIntStateOf(1) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var activeProfile by remember { mutableStateOf<ProfileInfo?>(null) }
    var showRecipientSheet by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(refreshTrigger) {
        val loaded = withContext(Dispatchers.IO) {
            ContactKeyStore.listContactKeys(context, CryptoState.activeProfileUuid)
        }
        contacts = loaded
        selectedContact = loaded.find { it.contactUuid == selectedContact?.contactUuid }
            ?: loaded.firstOrNull()
        val meta = withContext(Dispatchers.IO) {
            ProfileKeyManager.loadProfileMetadata(context, CryptoState.activeProfileUuid)
        }
        senderEpoch = meta?.optInt("keyEpoch", 1) ?: 1
        activeProfile = withContext(Dispatchers.IO) {
            CryptoState.listProfiles().find { it.uuid == CryptoState.activeProfileUuid }
        }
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

    if (showRecipientSheet && contacts.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRecipientSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.transform_choose_recipient),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                contacts.forEach { contact ->
                    val isSelected = selectedContact?.contactUuid == contact.contactUuid
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clickable {
                                selectedContact = contact
                                scope.launch {
                                    sheetState.hide()
                                    showRecipientSheet = false
                                }
                            },
                        colors = if (isSelected) CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ) else CardDefaults.outlinedCardColors()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = contact.displayName,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (contact.keyChanged) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.transform_key_changed),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Text(
                                    text = contact.shortFingerprint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (contact.status == "verified")
                                    stringResource(R.string.contacts_status_verified)
                                else
                                    stringResource(R.string.contacts_status_unverified),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (contact.status == "verified")
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.transform_title),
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
                value = textInput,
                onValueChange = { textInput = it },
                label = { Text(stringResource(R.string.transform_input_label)) },
                shape = RoundedCornerShape(18.dp),
                colors = cyphrTextFieldColors(),
                trailingIcon = {
                    if (textInput.isNotEmpty()) {
                        IconButton(onClick = { textInput = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringResource(R.string.transform_clear)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                singleLine = false
            )

            Spacer(modifier = Modifier.height(8.dp))

            val byteSize = remember(textInput) { textInput.toByteArray().size }
            val isOverLimit = byteSize > PayloadEncoder.MAX_MESSAGE_SIZE_BYTES
            if (isOverLimit) {
                Text(
                    text = stringResource(
                        R.string.transform_size_error,
                        PayloadEncoder.MAX_MESSAGE_SIZE_BYTES,
                        byteSize
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (byteSize > PayloadEncoder.PAYLOAD_SIZE_WARN_BYTES) {
                Text(
                    text = stringResource(R.string.transform_size_warning, byteSize),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val profile = activeProfile
            if (profile != null) {
                CyphrCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.transform_profile_label, profile.displayName),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.ink,
                                modifier = Modifier.weight(1f)
                            )
                            CyphrStatusPill(
                                text = if (profile.uuid == "default") stringResource(R.string.transform_profile_default) else stringResource(R.string.transform_profile_custom),
                                tone = PillTone.Neutral
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.transform_key_epoch, profile.keyEpoch),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.muted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            CyphrCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = if (contacts.isNotEmpty()) ({ showRecipientSheet = true }) else null
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.transform_recipient),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        val sc = selectedContact
                        if (sc != null) {
                            val statusColor = if (sc.status == "verified")
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                            Text(
                                text = if (sc.status == "verified") stringResource(R.string.contacts_status_verified) else stringResource(R.string.contacts_status_unverified),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                        if (contacts.size > 1) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = stringResource(R.string.transform_change_recipient),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    val sc = selectedContact
                    if (contacts.isEmpty() || sc == null) {
                        Text(
                            text = stringResource(R.string.transform_no_contacts),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = sc.displayName,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    if (sc.keyChanged) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.transform_key_changed),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Text(
                                    text = sc.shortFingerprint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (contacts.size > 1) {
                                Text(
                                    text = stringResource(R.string.transform_change_recipient),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            @Suppress("LocalContextGetResourceValueCall")
            CyphrPrimaryPillButton(
                text = stringResource(R.string.transform_button),
                isLoading = isLoading,
                onClick = {
                    if (isOverLimit) return@CyphrPrimaryPillButton
                    isLoading = true
                    scope.launch {
                        try {
                            val outcome: Pair<String?, String?> = try {
                                withContext(Dispatchers.IO) {
                                    val plaintextBytes = textInput.toByteArray()
                                    if (plaintextBytes.size > PayloadEncoder.MAX_MESSAGE_SIZE_BYTES) {
                                        return@withContext null to context.getString(
                                            R.string.transform_size_error,
                                            PayloadEncoder.MAX_MESSAGE_SIZE_BYTES,
                                            plaintextBytes.size
                                        )
                                    }
                                    val recipientUuid = selectedContact?.contactUuid
                                    val recipientKey = if (recipientUuid != null) {
                                        ContactKeyStore.loadContactPublicKey(
                                            context, CryptoState.activeProfileUuid, recipientUuid
                                        )
                                    } else null

                                    if (recipientKey != null && recipientUuid != null) {
                                        val replayCounter = ReplayProtectionStore.allocateSendCounter(
                                            context, CryptoState.activeProfileUuid, recipientUuid
                                        )

                                        val result = PayloadEncoder.encodePayload(
                                            plaintextMessage = plaintextBytes,
                                            senderKeyEpoch = senderEpoch,
                                            recipientPublicKeyBytes = recipientKey,
                                            senderPublicKeyBytes = CryptoState.profilePublicKeyBytes,
                                            replayCounter = replayCounter
                                        )

                                        if (result != null) {
                                            val contactMeta = ContactKeyStore.getContact(
                                                context, CryptoState.activeProfileUuid, recipientUuid
                                            )
                                            val sentMsg = StoredMessage(
                                                messageId = UUID.randomUUID().toString(),
                                                profileUuid = CryptoState.activeProfileUuid,
                                                senderContactUuid = recipientUuid,
                                                senderDisplayName = contactMeta?.displayName,
                                                senderFingerprint = contactMeta?.shortFingerprint,
                                                replayCounter = replayCounter,
                                                messageText = textInput,
                                                rawPayload = result,
                                                decryptedAt = CyphrConstants.ISO_8601.format(Instant.now()),
                                                keyEpoch = senderEpoch,
                                                isOutgoing = true
                                            )
                                            MessageLogStore.saveMessage(context, sentMsg)
                                            result to null
                                        } else {
                                            null to context.getString(R.string.transform_encryption_failed)
                                        }
                                    } else {
                                        val err = if (contacts.isEmpty()) {
                                            context.getString(R.string.transform_no_contacts_available)
                                        } else {
                                            context.getString(R.string.transform_no_key)
                                        }
                                        null to err
                                    }
                                }
                            } catch (e: Exception) {
                                null to context.getString(R.string.transform_storage_error, e.message)
                            }
                            transformResult = outcome.first
                            outcome.second?.let { snackbarHostState.showSnackbar(it) }
                        } finally {
                            isLoading = false
                        }
                    }
                },
                enabled = CryptoFeatureFlag.isEnabled && textInput.isNotBlank() && selectedContact != null && !isLoading && !isOverLimit,
                modifier = Modifier.fillMaxWidth()
            )

            val result = transformResult
            AnimatedVisibility(
                visible = result != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120))
            ) {
                if (result != null) {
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
                                        text = stringResource(R.string.transform_result_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.ink
                                    )
                                    TextButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(
                                                ClipData.newPlainText("Cyphr payload", result).markSensitiveIfSupported()
                                            )
                                            @Suppress("LocalContextGetResourceValueCall")
                                            scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.transform_copied)) }
                                        }
                                    ) {
                                        Text(stringResource(R.string.transform_copy_button))
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = result,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.ink,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.transform_hint),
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
fun TransformTextScreenPreview() {
    CyphrTheme {
        TransformTextScreen(onNavigateBack = {})
    }
}