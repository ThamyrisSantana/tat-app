package br.vendas.app.ui.receipt

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.sendImageOnWhatsApp
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Shows the purchase as a receipt. The seller can send it straight to the
 * customer's WhatsApp chat, share it with any app, or save it as a PNG.
 * Opened from "Cobrar", it goes to the chat by itself as soon as it is drawn,
 * with a text listing what is still open; the seller only taps send in WhatsApp.
 */
@Composable
fun ReceiptScreen(onBack: () -> Unit, viewModel: ReceiptViewModel = hiltViewModel()) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    val shop by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var pendingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val savedText = stringResource(R.string.receipt_saved)
    val saveFailedText = stringResource(R.string.receipt_save_failed)
    val filePrefix = stringResource(R.string.receipt_file_prefix)
    // Saved with the screen, so coming back from WhatsApp does not send it again.
    var autoSent by rememberSaveable { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bitmap = pendingBitmap
        pendingBitmap = null
        if (uri != null && bitmap != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { writePng(context, bitmap, uri) }
                Toast.makeText(context, if (ok) savedText else saveFailedText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    suspend fun capture(): Bitmap = layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)

    Column(Modifier.fillMaxSize().background(Color(0xFFE9E7F1))) {
        ScreenHeader(stringResource(R.string.receipt), onBack = onBack)
        LoadStateContent(state, onRetry = viewModel.loader::retry) { data ->
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Box(
                        Modifier.drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                    ) {
                        Receipt(data.purchase, data.customer, shop)
                    }
                }
                val firstName = data.customer.name.trim().substringBefore(' ')
                val today = today()
                suspend fun sendToChat() {
                    val bitmap = capture()
                    val uri = withContext(Dispatchers.IO) { cacheForSharing(context, bitmap, fileName(data, filePrefix)) }
                    sendToCustomer(context, uri, data.customer.phone, viewModel.caption(data, today))
                }
                LaunchedEffect(Unit) {
                    if (viewModel.charge && !autoSent) {
                        // Wait until the receipt has been drawn into the layer, then open the chat.
                        withFrameNanos { }
                        withFrameNanos { }
                        sendToChat()
                        autoSent = true
                    }
                }
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Straight to the customer's chat: the seller only taps send in WhatsApp.
                    PrimaryButton(
                        text = stringResource(if (viewModel.charge) R.string.receipt_charge_to else R.string.receipt_send_to, firstName),
                        icon = AppIcons.Chat,
                        dark = true,
                        onClick = { scope.launch { sendToChat() } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton(
                            text = stringResource(R.string.receipt_send_other),
                            icon = AppIcons.Share,
                            onClick = {
                                scope.launch {
                                    val bitmap = capture()
                                    val uri = withContext(Dispatchers.IO) { cacheForSharing(context, bitmap, fileName(data, filePrefix)) }
                                    share(context, uri)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        // Short label so it fits on one line; TalkBack still says what is saved.
                        val saveDescription = stringResource(R.string.receipt_save_image_description)
                        SecondaryButton(
                            text = stringResource(R.string.receipt_save_image),
                            icon = AppIcons.Download,
                            onClick = {
                                scope.launch {
                                    pendingBitmap = capture()
                                    saveLauncher.launch(fileName(data, filePrefix))
                                }
                            },
                            modifier = Modifier.weight(1f).semantics { contentDescription = saveDescription },
                        )
                    }
                }
            }
        }
    }
}

private fun fileName(data: ReceiptData, prefix: String): String {
    val name = data.customer.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    return "$prefix-$name-${data.purchase.purchaseDate}.png"
}

private fun writePng(context: Context, bitmap: Bitmap, uri: Uri): Boolean =
    context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false

/** Writes the image to the app's cache and returns a content URI other apps can read. */
private fun cacheForSharing(context: Context, bitmap: Bitmap, name: String): Uri {
    val folder = File(context.cacheDir, "receipts").apply { mkdirs() }
    folder.listFiles()?.forEach { it.delete() }
    val file = File(folder, name)
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/**
 * Opens the customer's WhatsApp chat with the receipt attached and [caption]
 * as its text. Without a number, or without WhatsApp on the phone, the system
 * share sheet opens instead, with the same text.
 */
private fun sendToCustomer(context: Context, uri: Uri, phone: String, caption: String) {
    if (phone.isNotBlank() && sendImageOnWhatsApp(context, phone, uri, caption)) return
    if (phone.isNotBlank()) Toast.makeText(context, context.getString(R.string.whatsapp_missing), Toast.LENGTH_SHORT).show()
    share(context, uri, caption)
}

private fun share(context: Context, uri: Uri, caption: String? = null) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        if (caption != null) putExtra(Intent.EXTRA_TEXT, caption)
        clipData = ClipData.newRawUri(context.getString(R.string.receipt_file_prefix), uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.receipt_share)))
}
