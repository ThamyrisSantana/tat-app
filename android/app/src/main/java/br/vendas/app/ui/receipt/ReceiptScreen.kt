package br.vendas.app.ui.receipt

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.Customer
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.sendImageOnWhatsApp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.BrandWatermark
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.navigation.ReceiptRoute
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.Inter
import br.vendas.app.ui.theme.Sora
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class ReceiptData(val purchase: Purchase, val customer: Customer)

@HiltViewModel
class ReceiptViewModel @Inject constructor(
    repository: SalesRepository,
    settings: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val purchaseId = savedStateHandle.toRoute<ReceiptRoute>().purchaseId
    val settings = settings.settings

    val loader = AutoLoader(viewModelScope, repository.changes) {
        val snapshot = repository.snapshot()
        val purchase = snapshot.purchase(purchaseId)
        ReceiptData(purchase, snapshot.customer(purchase.customerId))
    }
}

/**
 * Shows the purchase as a receipt. The seller can send it straight to the
 * customer's WhatsApp chat, share it with any app, or save it as a PNG.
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
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Straight to the customer's chat: the seller only taps send in WhatsApp.
                    PrimaryButton(
                        text = stringResource(R.string.receipt_send_to, firstName),
                        icon = AppIcons.Chat,
                        dark = true,
                        onClick = {
                            scope.launch {
                                val bitmap = capture()
                                val uri = withContext(Dispatchers.IO) { cacheForSharing(context, bitmap, fileName(data)) }
                                sendToCustomer(context, uri, data)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton(
                            text = stringResource(R.string.receipt_send_other),
                            icon = AppIcons.Share,
                            onClick = {
                                scope.launch {
                                    val bitmap = capture()
                                    val uri = withContext(Dispatchers.IO) { cacheForSharing(context, bitmap, fileName(data)) }
                                    share(context, uri)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = stringResource(R.string.receipt_save_image),
                            icon = AppIcons.Download,
                            onClick = {
                                scope.launch {
                                    pendingBitmap = capture()
                                    saveLauncher.launch(fileName(data))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/// Fixed colors, so the image looks the same on every phone.
private val Paper = Color(0xFFFFFFFF)
private val PaperBox = Color(0xFFF4F3F8)
private val PaperInk = Color(0xFF15112B)
private val PaperSoft = Color(0xFF4A4560)
private val PaperMuted = Color(0xFF6B6680)
private val PaperLine = Color(0xFFDAD6E6)
private val PaperViolet = Color(0xFF6A3CF5)
private val PaperGreen = Color(0xFF0B7A55)

private fun paperStyle(size: Double, weight: FontWeight = FontWeight.Normal, family: FontFamily = Inter, spacing: Double = 0.0) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.35).sp,
    letterSpacing = spacing.sp,
    fontFeatureSettings = "tnum",
)

/**
 * The receipt itself: the TAT mark and the shop, the customer, the items, the
 * payment terms and a thank-you band in the brand violet.
 */
@Composable
fun Receipt(purchase: Purchase, customer: Customer, shop: ShopSettings, modifier: Modifier = Modifier) {
    val number = purchase.id.replace("-", "").take(8).uppercase()
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Paper)) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(height = 34.dp)
                Spacer(Modifier.width(8.dp))
                Text("TAT", style = paperStyle(22.0, FontWeight.Bold, Sora, -0.2), color = PaperInk, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(shop.displayName, style = paperStyle(11.0), color = PaperMuted, textAlign = TextAlign.End)
                    if (shop.phone.isNotBlank()) {
                        Text(stringResource(R.string.customer_whatsapp, PhoneNumbers.format(shop.phone)), style = paperStyle(11.0), color = PaperMuted, textAlign = TextAlign.End)
                    }
                    Text(stringResource(R.string.receipt_number, number), style = paperStyle(11.0), color = PaperMuted, textAlign = TextAlign.End)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.receipt_title), style = paperStyle(18.0, FontWeight.SemiBold, Sora), color = PaperViolet)
                Text(
                    stringResource(R.string.receipt_dates, purchase.purchaseDate.formatFull(), today().formatFull()),
                    style = paperStyle(12.0),
                    color = PaperMuted,
                )
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PaperBox).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.customer_label), style = paperStyle(11.0), color = PaperMuted)
                    Text(customer.name, style = paperStyle(14.0, FontWeight.SemiBold), color = PaperInk)
                }
                Text(PhoneNumbers.format(customer.phone), style = paperStyle(13.0), color = PaperSoft)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                purchase.items.forEach { item ->
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("${item.quantity}× ${item.productName}", style = paperStyle(13.0), color = PaperInk)
                            if (item.quantity > 1) Text(stringResource(R.string.receipt_each, item.unitPrice.format()), style = paperStyle(11.0), color = PaperMuted)
                        }
                        Text(item.subtotal.format(), style = paperStyle(13.0), color = PaperInk)
                    }
                }
            }
            Column {
                DashedLine()
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.total), style = paperStyle(13.0, FontWeight.SemiBold), color = PaperInk, modifier = Modifier.weight(1f))
                    Text(purchase.total.format(), style = paperStyle(22.0, FontWeight.Bold, Sora), color = PaperInk)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PaperBox).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    if (purchase.paymentType == PaymentType.CASH) stringResource(R.string.receipt_payment_cash) else stringResource(R.string.receipt_payment_installments, purchase.installmentCount),
                    style = paperStyle(11.0, FontWeight.SemiBold, spacing = 0.5),
                    color = PaperViolet,
                )
                if (purchase.paymentType == PaymentType.INSTALLMENTS) {
                    val today = today()
                    purchase.installments.forEach { installment ->
                        val dueLabel = if (installment.dueDate.isBefore(today)) R.string.receipt_installment_was_due else R.string.receipt_installment_due
                        PaperRow(
                            stringResource(dueLabel, installment.number, purchase.installmentCount, installment.dueDate.formatShort()),
                            if (installment.isPaid) stringResource(R.string.receipt_installment_paid, installment.amount.format()) else installment.amount.format(),
                            green = installment.isPaid,
                        )
                    }
                    if (!purchase.isCanceled) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(PaperLine))
                        PaperRow(stringResource(R.string.receipt_already_paid), purchase.paidAmount.format(), green = true, strong = true)
                        PaperRow(stringResource(R.string.status_open), purchase.openAmount.format(), strong = true)
                    }
                } else {
                    PaperRow(stringResource(R.string.receipt_amount_paid), purchase.total.format(), green = true, strong = true)
                }
            }
            if (purchase.isCanceled) {
                Text(
                    stringResource(R.string.receipt_canceled),
                    style = paperStyle(13.0, FontWeight.Bold, spacing = 0.7),
                    color = Color(0xFFB42318),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Box(Modifier.padding(top = 14.dp).fillMaxWidth().background(PaperViolet)) {
            BrandWatermark(Modifier.align(Alignment.CenterEnd).offset(x = 20.dp), size = 80.dp, alpha = 0.2f)
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.receipt_thanks), style = paperStyle(14.0, FontWeight.SemiBold, Sora), color = Color.White)
                Text(stringResource(R.string.receipt_not_fiscal), style = paperStyle(11.0), color = Color(0xFFE4DCFF))
            }
        }
    }
}

@Composable
private fun PaperRow(label: String, value: String, green: Boolean = false, strong: Boolean = false) {
    val weight = if (strong || green) FontWeight.SemiBold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = paperStyle(13.0, if (strong) FontWeight.SemiBold else FontWeight.Normal), color = if (green && strong) PaperGreen else PaperInk, modifier = Modifier.weight(1f))
        Text(value, style = paperStyle(13.0, weight), color = if (green) PaperGreen else PaperInk, textAlign = TextAlign.End)
    }
}

@Composable
private fun DashedLine(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.5.dp)) {
        drawLine(
            color = PaperLine,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
    }
}

private fun fileName(data: ReceiptData): String {
    val name = data.customer.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    return "${AppText.get(R.string.receipt_file_prefix)}-$name-${data.purchase.purchaseDate}.png"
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
 * Opens the customer's WhatsApp chat with the receipt attached. Without a
 * number, or without WhatsApp on the phone, the system share sheet opens instead.
 */
private fun sendToCustomer(context: Context, uri: Uri, data: ReceiptData) {
    val customer = data.customer
    val caption = context.getString(R.string.receipt_caption, customer.name.trim().substringBefore(' '), data.purchase.purchaseDate.formatShort())
    if (customer.phone.isNotBlank() && sendImageOnWhatsApp(context, customer.phone, uri, caption)) return
    if (customer.phone.isNotBlank()) Toast.makeText(context, context.getString(R.string.whatsapp_missing), Toast.LENGTH_SHORT).show()
    share(context, uri)
}

private fun share(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(context.getString(R.string.receipt_file_prefix), uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.receipt_share)))
}
