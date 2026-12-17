package org.cyphr.app

import android.content.ComponentName
import android.service.quicksettings.TileService
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.ContactKeyMeta
import org.cyphr.app.crypto.ContactKeyStore
import org.cyphr.app.crypto.ExchangeBlob
import org.cyphr.app.tiles.QuickSettingsTileService
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrCircleIconButton
import org.cyphr.app.ui.CyphrKeyValueRow
import org.cyphr.app.ui.CyphrNestedCard
import org.cyphr.app.ui.CyphrOutlinedPillButton
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.cyphrTextFieldColors
import org.cyphr.app.ui.formatFingerprintGrid
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens

@Composable
fun ContactDetailScreen(
    contactUuid: String,
    onNavigateBack: () -> Unit
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var contact by remember { mutableStateOf<ContactKeyMeta?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showUpdateField by remember { mutableStateOf(false) }
    var updateBlobInput by remember { mutableStateOf("") }
    var parsedUpdateBlob by remember { mutableStateOf<ExchangeBlob.ParsedBlob?>(null) }
    var updateParseError by remember { mutableStateOf<String?>(null) }
    var rawKey by remember { mutableStateOf<ByteArray?>(null) }
    var contactFp by remember { mutableStateOf<String?>(null) }
    var storedFp by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current

    suspend fun loadContact() {
        val c = withContext(Dispatchers.IO) {
            ContactKeyStore.getContact(context, CryptoState.activeProfileUuid, contactUuid)
        }
        contact = c
        if (c != null) {
            val rk = withContext(Dispatchers.IO) {
                ContactKeyStore.loadContactPublicKey(context, CryptoState.activeProfileUuid, contactUuid)
            }
            rawKey = rk
            contactFp = rk?.let { ExchangeBlob.fingerprint(it) }
            val meta = withContext(Dispatchers.IO) {
                ContactKeyStore.loadContactMetadata(context, CryptoState.activeProfileUuid, contactUuid)
            }
            storedFp = meta?.optString("publicKeyFingerprint", "")
        }
    }

    LaunchedEffect(contactUuid, refreshTrigger) {
        if (refreshTrigger > 0) {
            loadContact()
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.contact_detail_delete_title)) },
            text = { Text(stringResource(R.string.contact_detail_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    @Suppress("LocalContextGetResourceValueCall")
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                ContactKeyStore.deleteContactKey(context, CryptoState.activeProfileUuid, contactUuid)
                                if (AppSettings.getSelectedContactUuid(context) == contactUuid) {
                                    AppSettings.setSelectedContactUuid(context, null, null)
                                }
                            }
                            try {
                                TileService.requestListeningState(
                                    context,
                                    ComponentName(context, QuickSettingsTileService::class.java)
                                )
                            } catch (_: Exception) {
                            }
                            showDeleteConfirm = false
                            onNavigateBack()
                        } catch (e: Exception) {
                            showDeleteConfirm = false
                            snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_delete_error, e.message))
                        }
                    }
                }) {
                    Text(stringResource(R.string.contact_detail_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.contact_detail_cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.contact_detail_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(stringResource(R.string.contact_detail_rename_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        val trimmed = renameText.trim()
                        if (trimmed.isEmpty()) return@TextButton
                        @Suppress("LocalContextGetResourceValueCall")
                        scope.launch {
                            try {
                                val ok = withContext(Dispatchers.IO) {
                                    val saved = ContactKeyStore.renameContact(
                                        context, CryptoState.activeProfileUuid, contactUuid, trimmed
                                    )
                                    if (saved && AppSettings.getSelectedContactUuid(context) == contactUuid) {
                                        AppSettings.setSelectedContactUuid(context, contactUuid, trimmed)
                                    }
                                    saved
                                }
                                if (ok) {
                                    contact = withContext(Dispatchers.IO) {
                                        ContactKeyStore.getContact(context, CryptoState.activeProfileUuid, contactUuid)
                                    }
                                    try {
                                        TileService.requestListeningState(
                                            context,
                                            ComponentName(context, QuickSettingsTileService::class.java)
                                        )
                                    } catch (_: Exception) {
                                    }
                                    showRenameDialog = false
                                    snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_renamed))
                                }
                            } catch (e: Exception) {
                                showRenameDialog = false
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.contact_detail_rename_error, e.message)
                                )
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.contact_detail_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.contact_detail_cancel))
                }
            }
        )
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = contact?.displayName ?: stringResource(R.string.contact_detail_title_fallback),
                onNavigateBack = onNavigateBack,
                actions = {
                    val current = contact
                    if (current != null) {
                        CyphrCircleIconButton(
                            icon = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.contact_detail_rename_action),
                            onClick = {
                                renameText = current.displayName
                                showRenameDialog = true
                            }
                        )
                    }
                }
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
            val c = contact
            if (c == null) {
                CyphrCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.contact_detail_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.muted,
                        modifier = Modifier.padding(18.dp)
                    )
                }
                return@Column
            }

            val statusLabel = when (c.status) {
                "verified" -> stringResource(R.string.contacts_status_verified)
                "revoked" -> stringResource(R.string.contacts_status_revoked)
                else -> stringResource(R.string.contacts_status_unverified)
            }
            val statusTone = when {
                c.keyChanged || c.status == "revoked" -> PillTone.Danger
                c.status == "verified" -> PillTone.Verified
                else -> PillTone.Warning
            }
            val shortFp = rawKey?.let { ExchangeBlob.shortFingerprint(it) }

            CyphrCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = c.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = tokens.ink
                            )
                            if (shortFp != null) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = shortFp,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = tokens.muted
                                )
                            }
                        }
                        CyphrStatusPill(text = statusLabel, tone = statusTone)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.contact_detail_details_heading),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.muted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            if (shortFp != null) {
                                CyphrKeyValueRow(
                                    label = stringResource(R.string.identity_short_fingerprint),
                                    value = shortFp
                                )
                                HorizontalDivider(color = tokens.border)
                            }
                            CyphrKeyValueRow(
                                label = stringResource(R.string.label_key_epoch),
                                value = c.keyEpoch.toString()
                            )
                            HorizontalDivider(color = tokens.border)
                            CyphrKeyValueRow(
                                label = stringResource(R.string.label_contact_id),
                                value = "${c.contactUuid.take(8)}…"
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

            if (c.keyChanged) {
                Spacer(modifier = Modifier.height(12.dp))
                CyphrCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        CyphrStatusPill(
                            text = stringResource(R.string.contact_detail_key_changed),
                            tone = PillTone.Danger
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.contact_detail_key_changed_desc) +
                                    if (c.status == "verified") " " + stringResource(R.string.contact_detail_verify_first) else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.dangerFg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            CyphrOutlinedPillButton(
                text = if (showUpdateField) stringResource(R.string.contact_detail_cancel_update) else stringResource(R.string.contact_detail_import_new_key),
                onClick = { showUpdateField = !showUpdateField },
                modifier = Modifier.fillMaxWidth()
            )

            AnimatedVisibility(
                visible = showUpdateField,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = updateBlobInput,
                    onValueChange = {
                        updateBlobInput = it
                        parsedUpdateBlob = null
                        updateParseError = null
                    },
                    label = { Text(stringResource(R.string.contact_detail_paste_new_key)) },
                    shape = RoundedCornerShape(18.dp),
                    colors = cyphrTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    singleLine = false
                )

                Spacer(modifier = Modifier.height(10.dp))

                CyphrPrimaryPillButton(
                    text = stringResource(R.string.contact_detail_parse),
                    onClick = {
                        val result = ExchangeBlob.parse(updateBlobInput.trim())
                        if (result != null) {
                            parsedUpdateBlob = result
                            updateParseError = null
                        } else {
                            parsedUpdateBlob = null
                            @Suppress("LocalContextGetResourceValueCall")
                            updateParseError = context.getString(R.string.contact_detail_invalid_key)
                        }
                    },
                    enabled = updateBlobInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )

                val upe = updateParseError
                if (upe != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = upe,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.dangerFg
                    )
                }

                val pub = parsedUpdateBlob
                if (pub != null) {
                    val blob = pub
                    val newFp = remember(blob) { ExchangeBlob.fingerprint(blob.publicKeyBytes) }
                    val newShort = remember(blob) { ExchangeBlob.shortFingerprint(blob.publicKeyBytes) }

                    Spacer(modifier = Modifier.height(12.dp))

                    CyphrCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.contact_detail_new_fingerprint),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = newShort,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                color = tokens.ink
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val chunkedNewFp = remember(newFp) { newFp.chunked(4).joinToString(" ") }
                            Text(
                                text = chunkedNewFp,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = tokens.muted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.contact_detail_key_epoch, blob.keyEpoch),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.muted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    CyphrPrimaryPillButton(
                        text = stringResource(R.string.contact_detail_update_button),
                        onClick = {
                            @Suppress("LocalContextGetResourceValueCall")
                            scope.launch {
                                try {
                                    val success = withContext(Dispatchers.IO) {
                                        ContactKeyStore.updateContactFromBlob(
                                            context = context,
                                            profileUuid = CryptoState.activeProfileUuid,
                                            contactUuid = contactUuid,
                                            publicKeyBytes = blob.publicKeyBytes,
                                            algorithmTag = blob.algorithmTag,
                                            keyEpoch = blob.keyEpoch
                                        )
                                    }
                                    if (success) {
                                        contact = withContext(Dispatchers.IO) {
                                            ContactKeyStore.getContact(context, CryptoState.activeProfileUuid, contactUuid)
                                        }
                                        showUpdateField = false
                                        updateBlobInput = ""
                                        parsedUpdateBlob = null
                                        snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_updated))
                                    } else {
                                        snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_update_failed))
                                    }
                                } catch (e: Exception) {
                                    snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_update_error, e.message))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val cfp = contactFp
            if (cfp != null) {
                val activeUuid = CryptoState.activeProfileUuid
                val myFp = remember(activeUuid) { CryptoState.getMyFingerprint() }

                Text(
                    text = stringResource(R.string.contact_detail_compare_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.contact_detail_compare_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
                Spacer(modifier = Modifier.height(12.dp))

                CyphrCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.contact_detail_their_fingerprint),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.muted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val chunkedCfp = remember(cfp) { formatFingerprintGrid(cfp) }
                                Text(
                                    text = chunkedCfp,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = tokens.ink,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (myFp != null) {
                    CyphrCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.contact_detail_your_fingerprint),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.muted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val chunkedMyFp = remember(myFp) { formatFingerprintGrid(myFp) }
                                    Text(
                                        text = chunkedMyFp,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = tokens.ink,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (c.status != "verified") {
                CyphrPrimaryPillButton(
                    text = stringResource(R.string.contact_detail_mark_verified),
                    onClick = {
                        @Suppress("LocalContextGetResourceValueCall")
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    ContactKeyStore.updateContactVerificationStatus(
                                        context, CryptoState.activeProfileUuid, contactUuid, "verified"
                                    )
                                }
                                contact = withContext(Dispatchers.IO) {
                                    ContactKeyStore.getContact(context, CryptoState.activeProfileUuid, contactUuid)
                                }
                                snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_marked_verified))
                            } catch (e: Exception) {
                                snackbarHostState.showSnackbar(context.getString(R.string.contact_detail_verify_error, e.message))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.contact_detail_verify_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            CyphrOutlinedPillButton(
                text = stringResource(R.string.contact_detail_delete_button),
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                contentColor = tokens.dangerFg
            )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ContactDetailScreenPreview() {
    CyphrTheme { ContactDetailScreen(contactUuid = "test", onNavigateBack = {}) }
}
