package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Interest
import br.vendas.app.domain.Money
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ControlShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import kotlinx.coroutines.runBlocking

/** Violet card: who bought, when and how, the total and one bar per installment. */
@Composable
internal fun Summary(detail: PurchaseDetail) {
    val purchase = detail.purchase
    val today = today()
    val colors = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.inverseCard).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(detail.customer.name, style = MaterialTheme.typography.titleSmall, color = colors.onInverseCard)
                val paymentText = if (purchase.paymentType == PaymentType.CASH) {
                    stringResource(R.string.purchase_cash_suffix)
                } else {
                    stringResource(R.string.purchase_installments_x, purchase.installmentCount)
                }
                val viaWhatsApp = stringResource(R.string.purchase_via_whatsapp)
                Text(
                    buildString {
                        append(purchase.purchaseDate.formatShort())
                        append(paymentText)
                        if (purchase.source == PurchaseSource.WHATSAPP) append(viaWhatsApp)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onInverseMuted,
                )
            }
            Text(purchase.total.format(), style = MaterialTheme.typography.headlineSmall, color = colors.onInverseCard)
        }
        if (purchase.installments.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                purchase.installments.forEach { installment ->
                    val color = when {
                        installment.isPaid -> colors.successSolid
                        installment.isOverdue(today) && !purchase.isCanceled -> colors.gold
                        else -> colors.onInverseTrack
                    }
                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
                }
            }
        }
        val paidCount = purchase.installments.count { it.isPaid }
        Text(
            when {
                purchase.isCanceled -> purchase.canceledAt?.let { stringResource(R.string.purchase_canceled_on, it.formatFull()) }
                    ?: stringResource(R.string.purchase_canceled)
                purchase.openAmount == Money.ZERO ->
                    stringResource(if (purchase.paymentType == PaymentType.CASH) R.string.purchase_paid_cash else R.string.purchase_all_paid)
                else -> stringResource(R.string.purchase_progress, paidCount, purchase.installmentCount, purchase.openAmount.format())
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.onInverseMuted,
        )
    }
}

@Composable
internal fun Items(detail: PurchaseDetail) {
    val purchase = detail.purchase
    val colors = AppTheme.colors
    Panel {
        Text(stringResource(R.string.purchase_items), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = colors.muted)
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            purchase.items.forEach { item ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${item.quantity}× ${item.productName}", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = colors.ink, modifier = Modifier.weight(1f))
                    Text(item.subtotal.format(), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = colors.ink)
                }
            }
            RowDivider()
            if (purchase.hasInterest) {
                val percent = Interest.formatPercent(purchase.interestBasisPoints, LocalLocale.current.platformLocale)
                Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.products_subtotal), style = MaterialTheme.typography.bodyMedium, color = colors.muted, modifier = Modifier.weight(1f))
                    Text(purchase.subtotal.format(), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.interest_line, percent), style = MaterialTheme.typography.bodyMedium, color = colors.muted, modifier = Modifier.weight(1f))
                    Text(purchase.interest.format(), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.total), style = MaterialTheme.typography.titleSmall, color = colors.ink, modifier = Modifier.weight(1f))
                Text(purchase.total.format(), style = MaterialTheme.typography.titleSmall, color = colors.ink)
            }
        }
        purchase.notes?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
internal fun InstallmentRow(installment: Installment, count: Int, enabled: Boolean, onPay: () -> Unit) {
    val colors = AppTheme.colors
    val overdue = installment.isOverdue(today())
    val (chipBg, chipFg, statusColor) = when {
        installment.isPaid -> Triple(colors.successBg, colors.successText, colors.successText)
        overdue -> Triple(colors.dangerBg, colors.dangerText, colors.dangerText)
        else -> Triple(colors.sunken, colors.inkSoft, colors.muted)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(chipBg), contentAlignment = Alignment.Center) {
            Text("${installment.number}/$count", style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = chipFg)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // An open installment shows what is still owed; a partial payment is spelled out below it.
            Text(
                (if (installment.isPaid) installment.amount else installment.remaining).format(),
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
            )
            val due = when {
                installment.isPaid -> stringResource(R.string.installment_paid_was_due, installment.dueDate.formatShort())
                overdue -> stringResource(R.string.installment_late_due, installment.dueDate.formatShort())
                else -> stringResource(R.string.installment_due, installment.dueDate.formatShort())
            }
            Text(
                if (installment.isPartiallyPaid) {
                    stringResource(
                        R.string.two_parts,
                        stringResource(R.string.installment_paid_of, installment.paidAmount.format(), installment.amount.format()),
                        due,
                    )
                } else {
                    due
                },
                style = MaterialTheme.typography.bodySmall,
                color = statusColor,
            )
        }
        if (!installment.isPaid) {
            Row(
                Modifier
                    .heightIn(min = 40.dp)
                    .clip(ControlShape)
                    .background(if (enabled) colors.infoBg else colors.sunken)
                    .clickable(role = Role.Button, enabled = enabled, onClick = onPay)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(AppIcons.Check, contentDescription = null, tint = colors.infoText, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.installment_mark_paid), style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = colors.infoText)
            }
        }
    }
}

/** A sale in installments with something still open, from the demo data the app shows without Supabase. */
private fun previewDetail(): PurchaseDetail {
    val snapshot = runBlocking { DemoRepository().snapshot() }
    val purchase = snapshot.purchases.first { it.installmentCount > 1 && it.openAmount > Money.ZERO && !it.isCanceled }
    return PurchaseDetail(purchase, snapshot.customer(purchase.customerId), snapshot.paymentsOfPurchase(purchase.id), snapshot)
}

@Preview(name = "Resumo e itens", showBackground = true)
@Composable
private fun SummaryAndItemsPreview() {
    val detail = previewDetail()
    VendasTheme {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Summary(detail)
            Items(detail)
        }
    }
}

@Preview(name = "Parcelas", showBackground = true)
@Composable
private fun InstallmentRowsPreview() {
    val purchase = previewDetail().purchase
    VendasTheme {
        Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
            purchase.installments.forEach { InstallmentRow(it, purchase.installmentCount, enabled = true, onPay = {}) }
        }
    }
}
