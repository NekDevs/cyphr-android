package org.cyphr.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.EncryptedStoreException
import org.cyphr.app.crypto.MessageLogStore
import org.cyphr.app.crypto.StoredMessage
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrSegmentedControl
import org.cyphr.app.ui.CyphrStatusPill
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.PillTone
import org.cyphr.app.ui.formatLocalTimestamp
import org.cyphr.app.ui.theme.CyphrTheme
import org.cyphr.app.ui.theme.CyphrTokens

@Composable
fun MessageLogScreen(onNavigateBack: () -> Unit) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var messages by remember { mutableStateOf<List<StoredMessage>>(emptyList()) }
    var filterIndex by remember { mutableIntStateOf(0) }
    var selectedMessage by remember { mutableStateOf<StoredMessage?>(null) }
    var deleteCandidate by remember { mutableStateOf<StoredMessage?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val filteredMessages = remember(messages, filterIndex) {
        when (filterIndex) {
            1 -> messages.filter { !it.isOutgoing }
            2 -> messages.filter { it.isOutgoing }
            else -> messages
        }
    }

    suspend fun loadMessages() {
        val loaded = withContext(Dispatchers.IO) {
            MessageLogStore.loadMessages(context, CryptoState.activeProfileUuid)
        }
        messages = loaded
        CryptoState.cachedMessagesCount = loaded.size
    }

    LaunchedEffect(refreshTrigger) {
        if (refreshTrigger > 0) {
            loadMessages()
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

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.log_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        MaxWidthBox(modifier = Modifier.padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                CyphrSegmentedControl(
                    options = listOf(
                        stringResource(R.string.log_filter_all),
                        stringResource(R.string.log_filter_received),
                        stringResource(R.string.log_filter_sent)
                    ),
                    selectedIndex = filterIndex,
                    onSelect = { filterIndex = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                if (filteredMessages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.height(48.dp))
                        Text(
                            text = stringResource(R.string.log_empty_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.muted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.log_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredMessages, key = { it.messageId }) { msg ->
                            MessageCard(
                                message = msg,
                                onClick = { selectedMessage = msg },
                                onDelete = { deleteCandidate = msg },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    val candidate = deleteCandidate
    if (candidate != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(stringResource(R.string.log_delete_confirm_title)) },
            text = { Text(stringResource(R.string.log_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    val target = candidate
                    deleteCandidate = null
                    @Suppress("LocalContextGetResourceValueCall")
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                MessageLogStore.deleteMessage(context, target.profileUuid, target.messageId)
                            }
                            loadMessages()
                        } catch (e: EncryptedStoreException) {
                            snackbarHostState.showSnackbar(context.getString(R.string.log_delete_error, e.message))
                        }
                    }
                }) {
                    Text(stringResource(R.string.log_delete_button), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.contact_detail_cancel))
                }
            }
        )
    }

    val sm = selectedMessage
    if (sm != null) {
        MessageDetailDialog(
            message = sm,
            onCopy = {
                @Suppress("LocalContextGetResourceValueCall")
                ClipboardAutoClear.copySensitiveAndScheduleClear(
                    context = context,
                    label = context.getString(R.string.clipboard_cyphr_decoded),
                    text = sm.messageText
                )
                selectedMessage = null
                @Suppress("LocalContextGetResourceValueCall")
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.log_copied))
                }
            },
            onDismiss = { selectedMessage = null }
        )
    }
}

@Composable
private fun MessageCard(
    message: StoredMessage,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = CyphrTokens
    CyphrCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (message.isOutgoing) stringResource(R.string.log_to_prefix, message.senderDisplayName ?: stringResource(R.string.log_unknown))
                           else (message.senderDisplayName ?: stringResource(R.string.log_unknown_sender)),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.ink,
                    modifier = Modifier.weight(1f)
                )
                CyphrStatusPill(
                    text = stringResource(if (message.isOutgoing) R.string.log_filter_sent else R.string.log_filter_received),
                    tone = if (message.isOutgoing) PillTone.Neutral else PillTone.Verified
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message.messageText.take(80).replace('\n', ' '),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = tokens.muted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatLocalTimestamp(message.decryptedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.muted
                )
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.log_delete_button), color = tokens.dangerFg)
                }
            }
        }
    }
}

@Composable
private fun MessageDetailDialog(
    message: StoredMessage,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (message.isOutgoing) stringResource(R.string.log_to_prefix, message.senderDisplayName ?: stringResource(R.string.log_unknown))
                else (message.senderDisplayName ?: stringResource(R.string.log_unknown_sender))
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (message.senderFingerprint != null) {
                    Text(
                        text = stringResource(R.string.log_fingerprint, message.senderFingerprint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.log_counter, message.replayCounter),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.log_key_epoch, message.keyEpoch),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                val formattedTime = formatLocalTimestamp(message.decryptedAt)
                Text(
                    text = if (message.isOutgoing) stringResource(R.string.log_sent_prefix, formattedTime)
                           else stringResource(R.string.log_decrypted_prefix, formattedTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SelectionContainer {
                    Text(
                        text = message.messageText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCopy) {
                Text(stringResource(R.string.log_copy_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.log_close))
            }
        }
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MessageLogScreenPreview() {
    CyphrTheme { MessageLogScreen(onNavigateBack = {}) }
}
