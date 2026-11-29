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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.Customer
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.BrandShapes
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.navigation.ReceiptRoute
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.Caveat
import br.vendas.app.ui.theme.Manrope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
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

/** Shows the purchase as a receipt and lets the user save it as a PNG or share it. */
@Composable
fun ReceiptScreen(onBack: () -> Unit, viewModel: ReceiptViewModel = hiltViewModel()) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    val shop by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var pendingBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bitmap = pendingBitmap
        pendingBitmap = null
        if (uri != null && bitmap != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { writePng(context, bitmap, uri) }
                Toast.makeText(context, if (ok) "Comprovante salvo." else "Não foi possível salvar.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    suspend fun capture(): Bitmap = layer.toImageBitmap().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Comprovante", subtitle = "Baixe ou compartilhe a imagem", onBack = onBack)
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
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryButton(
                        text = "Baixar",
                        icon = AppIcons.Download,
                        onClick = {
                            scope.launch {
                                pendingBitmap = capture()
                                saveLauncher.launch(fileName(data))
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = "Compartilhar",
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
                }
            }
        }
    }
}

// Fixed paper colors, so the image looks the same on every phone.
private val Paper = Color(0xFFFCF8F1)
private val PaperBox = Color(0xFFF1E8D9)
private val PaperInk = Color(0xFF3B2C26)
private val PaperMuted = Color(0xFF6B5A52)
private val PaperLine = Color(0xFFD8CCBA)
private val PaperGreen = Color(0xFF294E43)
private val LONG_DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))

private fun paperStyle(size: Double, weight: FontWeight = FontWeight.Medium, spacing: Double = 0.0) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.4).sp,
    letterSpacing = spacing.sp,
    fontFeatureSettings = "tnum",
)

/**
 * The receipt itself, in the TAT look: brand logo, the shop's name, the customer,
 * the items, the payment terms and a thank-you note in handwriting.
 */
@Composable
fun Receipt(purchase: Purchase, customer: Customer, shop: ShopSettings, modifier: Modifier = Modifier) {
    val number = purchase.id.replace("-", "").take(8).uppercase()
    Column(modifier.fillMaxWidth().background(Color(0xFFF6F0E6))) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(Paper),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                    BrandLogo(height = 50.dp, withTagline = true)
                }
                Text(
                    "COMPROVANTE DE COMPRA",
                    style = paperStyle(14.0, FontWeight.ExtraBold, 0.7),
                    color = PaperGreen,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                PaperText("${shop.displayName} · ${purchase.purchaseDate.format(LONG_DATE)}", center = true)
                if (shop.phone.isNotBlank()) {
                    PaperText("WhatsApp ${PhoneNumbers.format(shop.phone)}", center = true, muted = true)
                }

                PaperBox(Modifier.padding(top = 8.dp)) {
                    Text("Cliente", style = paperStyle(11.5), color = PaperMuted)
                    Text(customer.name, style = paperStyle(13.0, FontWeight.SemiBold), color = PaperInk)
                    Text(PhoneNumbers.format(customer.phone), style = paperStyle(13.0), color = PaperInk)
                    Text("Nº $number · emitido em ${today().formatFull()}", style = paperStyle(11.5), color = PaperMuted)
                }

                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp)) {
                    Text("PRODUTO", style = paperStyle(11.5, FontWeight.ExtraBold, 0.5), color = PaperInk, modifier = Modifier.weight(1f))
                    Text("VALOR", style = paperStyle(11.5, FontWeight.ExtraBold, 0.5), color = PaperInk)
                }
                purchase.items.forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${item.quantity}× ${item.productName}", style = paperStyle(12.5), color = PaperInk)
                            if (item.quantity > 1) Text("${item.unitPrice.format()} cada", style = paperStyle(11.5), color = PaperMuted)
                        }
                        Text(item.subtotal.format(), style = paperStyle(12.5), color = PaperInk)
                    }
                }
                DashedLine(Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("TOTAL", style = paperStyle(13.0, FontWeight.ExtraBold), color = PaperInk, modifier = Modifier.weight(1f))
                    Text(purchase.total.format(), style = paperStyle(19.0, FontWeight.ExtraBold), color = PaperGreen)
                }

                PaperBox(Modifier.padding(top = 8.dp)) {
                    Text("CONDIÇÕES DE PAGAMENTO", style = paperStyle(11.5, FontWeight.ExtraBold, 0.5), color = PaperGreen)
                    if (purchase.paymentType == PaymentType.CASH) {
                        PaperRow("Pagamento", "À vista")
                    } else {
                        PaperRow("Pagamento", "Parcelado em ${purchase.installmentCount}x")
                        PaperRow("Valor da parcela", purchase.installmentAmount?.format().orEmpty())
                        purchase.installments.forEach { installment ->
                            PaperRow(
                                "${installment.number}/${purchase.installmentCount} · vence ${installment.dueDate.formatFull()}",
                                installment.amount.format(),
                            )
                        }
                        if (!purchase.isCanceled) {
                            PaperRow("Já pago", purchase.paidAmount.format(), strong = true)
                            PaperRow("Em aberto", purchase.openAmount.format())
                        }
                    }
                }
                if (purchase.isCanceled) {
                    Text(
                        "COMPRA CANCELADA",
                        style = paperStyle(13.0, FontWeight.ExtraBold, 0.7),
                        color = Color(0xFFA3402A),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }

                Text(
                    "Obrigada pela confiança! Volte sempre!",
                    style = TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 26.sp),
                    color = PaperGreen,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp),
                )
                PaperText("Este comprovante não é documento fiscal.", center = true, muted = true)
            }
            BrandShapes(Modifier.padding(top = 8.dp))
        }
        ZigZagEdge()
    }
}

/** A recessed rounded box on the paper. */
@Composable
private fun PaperBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PaperBox).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = content,
    )
}

@Composable
private fun PaperRow(label: String, value: String, strong: Boolean = false) {
    val weight = if (strong) FontWeight.Bold else FontWeight.Medium
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = paperStyle(12.5, weight), color = if (strong) PaperGreen else PaperInk, modifier = Modifier.weight(1f))
        Text(value, style = paperStyle(12.5, weight), color = if (strong) PaperGreen else PaperInk, textAlign = TextAlign.End)
    }
}

@Composable
private fun PaperText(text: String, center: Boolean = false, muted: Boolean = false) {
    Text(
        text,
        style = paperStyle(12.5),
        color = if (muted) PaperMuted else PaperInk,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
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

/** Torn-paper bottom edge. */
@Composable
private fun ZigZagEdge() {
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val tooth = 14.dp.toPx()
        val path = Path().apply {
            moveTo(0f, 0f)
            var x = 0f
            while (x < size.width) {
                lineTo(x + tooth / 2, size.height)
                lineTo((x + tooth).coerceAtMost(size.width), 0f)
                x += tooth
            }
            close()
        }
        drawPath(path, Paper)
    }
}

private fun fileName(data: ReceiptData): String {
    val name = data.customer.name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    return "comprovante-$name-${data.purchase.purchaseDate}.png"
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

private fun share(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("comprovante", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartilhar comprovante"))
}
