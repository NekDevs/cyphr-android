package org.cyphr.app

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrNestedCard
import org.cyphr.app.ui.CyphrOutlinedPillButton
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.cyphrTextFieldColors
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens
import java.util.UUID

@Composable
fun ContactsListScreen(
    onNavigateBack: () -> Unit,
    onContactTap: (String) -> Unit,
    onNavigateToScanQr: () -> Unit = {}
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var contacts by remember { mutableStateOf<List<ContactKeyMeta>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }

    var blobInput by rememberSaveable { mutableStateOf("") }
    var parsedBlob by remember { mutableStateOf<ExchangeBlob.ParsedBlob?>(null) }
    var parseError by remember { mutableStateOf<String?>(null) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var existingContact by remember { mutableStateOf<ContactKeyMeta?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(refresh) {
        if (refresh > 0) {
            val loadedContacts = withContext(Dispatchers.IO) {
                ContactKeyStore.listContactKeys(context, CryptoState.activeProfileUuid)
            }
            contacts = loadedContacts
            CryptoState.cachedContactsCount = loadedContacts.size
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(PendingPayload.contactTrigger) {
        val pending = PendingPayload.contactBlob
        if (pending != null) {
            blobInput = pending
            PendingPayload.contactBlob = null
        }
    }

    @Suppress("LocalContextGetResourceValueCall")
    LaunchedEffect(blobInput) {
        val trimmed = blobInput.trim()
        if (trimmed.isNotEmpty()) {
            val result = ExchangeBlob.parse(trimmed)
            if (result != null) {
                parsedBlob = result
                parseError = null
                val fp = ExchangeBlob.fingerprint(result.publicKeyBytes)
                displayName = context.getString(R.string.contacts_name_template, fp.take(4))
                val existingContactUuid = withContext(Dispatchers.IO) {
                    ContactKeyStore.findContactByFingerprint(context, CryptoState.activeProfileUuid, fp)
                }
                existingContact = if (existingContactUuid != null) {
                    withContext(Dispatchers.IO) {
                        ContactKeyStore.getContact(context, CryptoState.activeProfileUuid, existingContactUuid)
                    }
                } else null
            } else {
                parsedBlob = null
                parseError = context.getString(R.string.contacts_invalid_key)
            }
        } else {
            parsedBlob = null
            parseError = null
        }
    }

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.contacts_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        MaxWidthBox(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp)
            ) {
                item {
                    CyphrCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = stringResource(R.string.contacts_add_heading),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.ink
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = blobInput,
                                onValueChange = { blobInput = it },
                                label = { Text(stringResource(R.string.contacts_paste_key)) },
                                shape = RoundedCornerShape(18.dp),
                                colors = cyphrTextFieldColors(),
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                singleLine = false
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CyphrPrimaryPillButton(
                                    text = stringResource(R.string.contacts_scan_qr),
                                    onClick = onNavigateToScanQr,
                                    modifier = Modifier.weight(1f)
                                )
                                CyphrOutlinedPillButton(
                                    text = stringResource(R.string.contacts_paste_button),
                                    onClick = {
                                        @Suppress("LocalContextGetResourceValueCall")
                                        scope.launch {
                                            try {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                val clip = clipboard?.primaryClip
                                                val text = if (clip != null && clip.itemCount > 0) {
                                                    clip.getItemAt(0).text?.toString()?.trim()
                                                } else null
                                                if (!text.isNullOrEmpty()) {
                                                    blobInput = text
                                                } else {
                                                    snackbarHostState.showSnackbar(context.getString(R.string.inspect_clipboard_empty))
                                                }
                                            } catch (_: Exception) {
                                                snackbarHostState.showSnackbar(context.getString(R.string.inspect_clipboard_error))
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            val pe = parseError
                            if (pe != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = pe,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.dangerFg
                                )
                            }

                            val blob = parsedBlob
                            if (blob != null) {
                                val fp = ExchangeBlob.fingerprint(blob.publicKeyBytes)
                                val short = ExchangeBlob.shortFingerprint(blob.publicKeyBytes)

                                Spacer(modifier = Modifier.height(12.dp))

                                val ec = existingContact
                                if (ec != null) {
                                    CyphrNestedCard(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            CyphrStatusPill(
                                                text = stringResource(R.string.contacts_already_exists),
                                                tone = PillTone.Warning
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = stringResource(R.string.contacts_key_matches, ec.displayName),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.ink
                                            )
                                        }
                                    }
                                }

                                CyphrNestedCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = short,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = FontFamily.Monospace,
                                            color = tokens.ink
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val chunkedFp = remember(fp) { fp.chunked(4).joinToString(" ") }
                                        Text(
                                            text = chunkedFp,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = tokens.muted
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.contacts_epoch_label, blob.keyEpoch),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.muted
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text(stringResource(R.string.contacts_display_name_label)) },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = cyphrTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                CyphrPrimaryPillButton(
                                    text = stringResource(R.string.contacts_save_button),
                                    onClick = {
                                    @Suppress("LocalContextGetResourceValueCall")
                                    scope.launch {
                                        try {
                                            val (contactUuid, verificationStatus, existingName) = withContext(Dispatchers.IO) {
                                                val existingUuid = ContactKeyStore.findContactByFingerprint(
                                                    context, CryptoState.activeProfileUuid, fp
                                                )
                                                val existing = existingUuid?.let {
                                                    ContactKeyStore.getContact(context, CryptoState.activeProfileUuid, it)
                                                }
                                                Triple(
                                                    existingUuid ?: UUID.randomUUID().toString(),
                                                    existing?.status ?: "unverified",
                                                    existing?.displayName
                                                )
                                            }
                                            @Suppress("LocalContextGetResourceValueCall")
                                            val name = displayName.ifBlank {
                                                existingName ?: context.getString(R.string.contacts_name_template, fp.take(4))
                                            }
                                            withContext(Dispatchers.IO) {
                                                ContactKeyStore.saveContactWithFullMetadata(
                                                    context = context,
                                                    profileUuid = CryptoState.activeProfileUuid,
                                                    contactUuid = contactUuid,
                                                    displayName = name,
                                                    publicKeyBytes = blob.publicKeyBytes,
                                                    algorithmTag = blob.algorithmTag,
                                                    keyEpoch = blob.keyEpoch,
                                                    fingerprint = fp,
                                                    verificationStatus = verificationStatus
                                                )
                                            }
                                            val myBlob = withContext(Dispatchers.IO) {
                                                CryptoState.getMyExchangeBlob()
                                            }
                                            blobInput = ""
                                            parsedBlob = null
                                            refresh++
                                            val action = snackbarHostState.showSnackbar(
                                                message = context.getString(R.string.contacts_saved_short),
                                                actionLabel = myBlob?.let { context.getString(R.string.contacts_copy_my_key) }
                                            )
                                            if (action == SnackbarResult.ActionPerformed && myBlob != null) {
                                                ClipboardAutoClear.copySensitiveAndScheduleClear(
                                                    context = context,
                                                    label = context.getString(R.string.share_label),
                                                    text = myBlob
                                                )
                                                snackbarHostState.showSnackbar(context.getString(R.string.contacts_my_key_copied))
                                            }
                                        } catch (e: Exception) {
                                            snackbarHostState.showSnackbar(context.getString(R.string.contacts_save_error, e.message))
                                        }
                                    }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (contacts.isEmpty()) {
                        Text(
                            text = stringResource(R.string.contacts_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (contacts.isNotEmpty()) {
                    items(contacts, key = { it.contactUuid }) { contact ->
                        CyphrCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            onClick = { onContactTap(contact.contactUuid) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.ink
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = contact.shortFingerprint,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = tokens.muted
                                    )
                                }
                                val statusLabel = when (contact.status) {
                                    "verified" -> stringResource(R.string.contacts_status_verified)
                                    "revoked" -> stringResource(R.string.contacts_status_revoked)
                                    else -> stringResource(R.string.contacts_status_unverified)
                                }
                                val statusTone = when (contact.status) {
                                    "verified" -> PillTone.Verified
                                    "revoked" -> PillTone.Danger
                                    else -> PillTone.Warning
                                }
                                CyphrStatusPill(
                                    text = statusLabel,
                                    tone = statusTone
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ContactsListScreenPreview() {
    CyphrTheme { ContactsListScreen(onNavigateBack = {}, onContactTap = {}, onNavigateToScanQr = {}) }
}
