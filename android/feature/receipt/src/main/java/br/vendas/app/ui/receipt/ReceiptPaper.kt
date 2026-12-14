package br.vendas.app.ui.receipt

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Interest
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Purchase
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.BrandWatermark
import br.vendas.app.ui.theme.Inter
import br.vendas.app.ui.theme.Sora
import br.vendas.app.ui.theme.VendasTheme
import kotlinx.coroutines.runBlocking

// Fixed colors, so the image looks the same on every phone.
private val Paper = Color(0xFFFFFFFF)
private val PaperBox = Color(0xFFF5F5F5)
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
                if (purchase.hasInterest) {
                    val percent = Interest.formatPercent(purchase.interestBasisPoints, LocalLocale.current.platformLocale)
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PaperRow(stringResource(R.string.products_subtotal), purchase.subtotal.format())
                        PaperRow(stringResource(R.string.interest_line, percent), purchase.interest.format())
                    }
                }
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

@Preview(name = "Comprovante", showBackground = true, widthDp = 380)
@Composable
private fun ReceiptPreview() {
    val snapshot = runBlocking { DemoRepository().snapshot() }
    val purchase = snapshot.purchases.first { it.installmentCount > 1 }
    VendasTheme { Receipt(purchase, snapshot.customer(purchase.customerId), ShopSettings(name = "Loja da Demo")) }
}
