package org.cyphr.app

import android.content.Intent
import android.util.Log
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.zxing.BarcodeFormat
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import org.cyphr.app.ui.CyphrCard
import org.cyphr.app.ui.CyphrOutlinedPillButton
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.CyphrTopBar
import org.cyphr.app.ui.MaxWidthBox
import org.cyphr.app.ui.theme.CyphrTokens

@Composable
fun QrCodeScreen(
    blob: String,
    onNavigateBack: () -> Unit
) {
    val tokens = CyphrTokens
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val qrBitmap: Bitmap? = produceState<Bitmap?>(initialValue = null, blob) {
        value = withContext(Dispatchers.Default) {
            try {
                generateQrBitmap(blob, 1024)
            } catch (_: WriterException) {
                null
            }
        }
    }.value

    Scaffold(
        containerColor = tokens.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CyphrTopBar(
                title = stringResource(R.string.qr_code_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        MaxWidthBox(maxWidth = 500.dp, modifier = Modifier.padding(innerPadding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Spacer(modifier = Modifier.height(8.dp))

            CyphrCard(modifier = Modifier.fillMaxWidth()) {
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.qr_code_image_desc),
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.qr_code_generate_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.dangerFg
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            CyphrPrimaryPillButton(
                text = stringResource(R.string.qr_code_copy_button),
                onClick = {
                    @Suppress("LocalContextGetResourceValueCall")
                    ClipboardAutoClear.copySensitiveAndScheduleClear(
                        context = context,
                        label = context.getString(R.string.share_label),
                        text = blob
                    )
                    scope.launch {
                        @Suppress("LocalContextGetResourceValueCall")
                        snackbarHostState.showSnackbar(context.getString(R.string.qr_code_copied))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            CyphrOutlinedPillButton(
                text = stringResource(R.string.qr_code_share_via),
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, blob)
                        }
                        @Suppress("LocalContextGetResourceValueCall")
                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_sheet_title)))
                    } catch (_: Exception) { Log.w("CyphrQrCode", "share intent failed") }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.qr_code_data_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = blob,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            }
        }
    }
}

@Suppress("UseKtx")
fun generateQrBitmap(content: String, size: Int): Bitmap {
    val writer = QRCodeWriter()
    val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bitmap.setPixel(x, y, if (bitMatrix[x, y]) -0x1000000 else -0x1)
        }
    }
    return bitmap
}
