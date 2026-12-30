package br.vendas.app.ui.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.SHOP_ZONE
import br.vendas.app.domain.totalBought
import br.vendas.app.domain.totalPaid
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.ProgressLine
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.payments.PaymentContext
import br.vendas.app.ui.payments.paymentCoverageText
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme
import kotlinx.coroutines.runBlocking
import java.time.LocalDate

/**
 * White card at the top of the customer screen, after the owner's design: "Total devido" with the
 * amount and a status chip (Em dia / Em atraso), a bar of what was paid of everything bought, and
 * grey rows for how long and how much is late and for the next due date. Notes go last.
 */
@Composable
internal fun SummaryCard(detail: CustomerDetail) {
    val colors = AppTheme.colors
    val balance = detail.balance
    val mutedText = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.card).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.total_owed), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                Text(balance.openAmount.format(), style = MaterialTheme.typography.headlineLarge, color = colors.ink)
            }
            Spacer(Modifier.width(8.dp))
            if (balance.isOverdue) {
                StatusPill(stringResource(R.string.overdue), Tone.DANGER, icon = AppIcons.Warning)
            } else {
                StatusPill(stringResource(R.string.on_time), Tone.SUCCESS, icon = AppIcons.Check)
            }
        }
        if (detail.totalBought > Money.ZERO) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressLine(
                    fraction = detail.totalPaid.cents.toFloat() / detail.totalBought.cents,
                    color = colors.successSolid,
                    height = 8.dp,
                )
                val paid = detail.totalPaid.format()
                val line = stringResource(R.string.customer_total_paid, paid, detail.totalBought.format())
                Text(
                    buildAnnotatedString {
                        append(line)
                        val at = line.indexOf(paid)
                        if (at >= 0) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.ink), at, at + paid.length)
                    },
                    style = mutedText,
                    color = colors.muted,
                )
            }
        }
        if (balance.isOverdue) {
            val days = balance.daysOverdue(today()).toInt()
            SummaryRow(
                icon = AppIcons.Warning,
                label = pluralStringResource(R.plurals.overdue_days, days, days),
                value = balance.overdueAmount.format(),
                background = colors.dangerBg,
                foreground = colors.dangerText,
            )
        }
        SummaryRow(
            icon = AppIcons.Calendar,
            label = stringResource(R.string.next_due_date),
            value = balance.nextDueDate?.formatShort() ?: "—",
            background = colors.sunken,
            foreground = colors.ink,
            iconTint = colors.brandDark,
        )
        detail.customer.notes?.let {
            Text(
                stringResource(R.string.notes_prefix, it),
                style = mutedText,
                color = colors.inkSoft,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A rounded tinted row inside the summary card: icon, label on the left, value in bold on the right. */
@Composable
private fun SummaryRow(icon: ImageVector, label: String, value: String, background: Color, foreground: Color, iconTint: Color = foreground) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(background).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = foreground, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleSmall, color = foreground)
    }
}

/** "Vestido + 1 item" */
internal fun Purchase.summary(text: AppText): String {
    val first = items.firstOrNull() ?: return text.get(R.string.purchase_fallback)
    val others = items.size - 1
    val name = if (first.quantity > 1) "${first.quantity}x ${first.productName}" else first.productName
    return if (others == 0) name else text.get(R.string.purchase_summary_more, name, text.plural(R.plurals.items_count, others))
}

/** Open installments first (late ones in red), then the paid ones. */
@Composable
internal fun InstallmentsTab(purchases: List<Purchase>, onOpen: (String) -> Unit) {
    val today = today()
    val appText = rememberAppText()
    val all = purchases.filterNot { it.isCanceled }.flatMap { purchase -> purchase.installments.map { purchase to it } }
    val open = all.filterNot { it.second.isPaid }.sortedBy { it.second.dueDate }
    val paid = all.filter { it.second.isPaid }.sortedByDescending { it.second.dueDate }
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (all.isEmpty()) {
            Panel { Text(stringResource(R.string.no_installment_purchases), style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
        }
        if (open.isNotEmpty()) {
            GroupLabel(stringResource(R.string.group_open, open.size))
            Panel(contentPadding = PaddingValues(vertical = 2.dp)) {
                open.forEachIndexed { index, (purchase, installment) ->
                    if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                    val late = installment.isOverdue(today)
                    ListRow(
                        title = purchase.summary(appText),
                        subtitle = stringResource(if (late) R.string.installment_late_due else R.string.installment_due, installment.dueDate.formatShort()) +
                            if (installment.isPartiallyPaid) stringResource(R.string.installment_paid_part_lower, installment.paidAmount.format()) else "",
                        subtitleColor = if (late) colors.dangerText else null,
                        leading = { NumberChip("${installment.number}/${purchase.installmentCount}", if (late) Tone.DANGER else Tone.NEUTRAL) },
                        trailing = { Text(installment.remaining.format(), style = MaterialTheme.typography.titleSmall, color = colors.ink) },
                        onClick = { onOpen(purchase.id) },
                    )
                }
            }
        }
        if (paid.isNotEmpty()) {
            GroupLabel(stringResource(R.string.group_paid, paid.size), Modifier.padding(top = 4.dp))
            Panel(contentPadding = PaddingValues(vertical = 2.dp)) {
                paid.forEachIndexed { index, (purchase, installment) ->
                    if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                    ListRow(
                        title = purchase.summary(appText),
                        subtitle = installment.paidAt?.let { stringResource(R.string.installment_paid_on, it.atZoneSameInstant(SHOP_ZONE).toLocalDate().formatShort()) } ?: stringResource(R.string.installment_paid),
                        subtitleColor = colors.successText,
                        leading = { NumberChip("${installment.number}/${purchase.installmentCount}", Tone.SUCCESS) },
                        trailing = { Text(installment.amount.format(), style = MaterialTheme.typography.titleSmall, color = colors.inkSoft) },
                        onClick = { onOpen(purchase.id) },
                    )
                }
            }
        }
    }
}

/** Each purchase as a card with one bar per installment: green paid, red late, gray open. */
@Composable
internal fun PurchasesTab(purchases: List<Purchase>, onOpen: (String) -> Unit) {
    val today = today()
    val appText = rememberAppText()
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (purchases.isEmpty()) {
            Panel { Text(stringResource(R.string.no_purchases), style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
        }
        purchases.forEach { purchase ->
            Panel(onClick = { onOpen(purchase.id) }) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(purchase.summary(appText), style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        val paymentText = if (purchase.paymentType == PaymentType.INSTALLMENTS) {
                            stringResource(R.string.purchase_installments_x, purchase.installmentCount)
                        } else {
                            stringResource(R.string.purchase_cash_suffix)
                        }
                        val viaWhatsApp = stringResource(R.string.purchase_via_whatsapp)
                        Text(
                            buildString {
                                append(purchase.purchaseDate.formatShort())
                                append(paymentText)
                                if (purchase.source == PurchaseSource.WHATSAPP) append(viaWhatsApp)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    Text(purchase.total.format(), style = AppTheme.type.amount, color = colors.ink)
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        purchase.installments.forEach { installment ->
                            val color = when {
                                purchase.isCanceled -> colors.track
                                installment.isPaid -> colors.successSolid
                                installment.isOverdue(today) -> colors.dangerSolid
                                else -> colors.track
                            }
                            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    PurchaseStatusPill(purchase, today)
                }
            }
        }
    }
}

@Composable
fun PurchaseStatusPill(purchase: Purchase, today: LocalDate) {
    val late = purchase.installments.count { it.isOverdue(today) }
    when {
        purchase.isCanceled -> StatusPill(stringResource(R.string.status_canceled), Tone.NEUTRAL)
        purchase.openAmount == Money.ZERO -> StatusPill(stringResource(if (purchase.paymentType == PaymentType.CASH) R.string.status_paid else R.string.status_settled), Tone.SUCCESS)
        late > 0 -> StatusPill(pluralStringResource(R.plurals.late_count, late, late), Tone.DANGER)
        purchase.hasPayments -> StatusPill(stringResource(R.string.status_missing, purchase.openAmount.format()), Tone.WARNING)
        else -> StatusPill(stringResource(R.string.status_open), Tone.INFO)
    }
}

@Composable
internal fun PaymentsTab(payments: List<Payment>, purchases: List<Purchase>, onDelete: (Payment) -> Unit) {
    val colors = AppTheme.colors
    val installmentsById = remember(purchases) { purchases.flatMap { it.installments }.associateBy { it.id } }
    Panel(contentPadding = PaddingValues(vertical = 2.dp)) {
        if (payments.isEmpty()) {
            Text(stringResource(R.string.no_payments), style = MaterialTheme.typography.bodyMedium, color = colors.muted, modifier = Modifier.padding(16.dp))
        }
        payments.forEachIndexed { index, payment ->
            if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
            val covered = paymentCoverageText(payment.coverage(installmentsById))
            ListRow(
                title = payment.amount.format(),
                subtitle = listOfNotNull(payment.paidOn.formatFull(), covered, payment.notes).joinToString(" · "),
                leading = {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(colors.successBg), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Cash, contentDescription = null, tint = colors.successText, modifier = Modifier.size(18.dp))
                    }
                },
                trailing = {
                    IconButton(onClick = { onDelete(payment) }) {
                        Icon(AppIcons.Trash, contentDescription = stringResource(R.string.payment_remove), tint = colors.faint, modifier = Modifier.size(20.dp))
                    }
                },
            )
        }
    }
}

@Composable
private fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = AppTheme.colors.muted, modifier = modifier)
}

/** "2/3" in a small tinted circle. */
@Composable
private fun NumberChip(text: String, tone: Tone) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.DANGER -> colors.dangerBg to colors.dangerText
        Tone.SUCCESS -> colors.successBg to colors.successText
        else -> colors.sunken to colors.inkSoft
    }
    Box(Modifier.size(36.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = foreground)
    }
}

/** Ana Lima from the demo data the app shows without Supabase: one sale, the first installment late. */
@Composable
private fun previewDetail(): CustomerDetail {
    val snapshot = runBlocking { DemoRepository().snapshot() }
    val today = today()
    val id = snapshot.customers.first { it.customer.name == "Ana Lima" }.customer.id
    return CustomerDetail(
        customer = snapshot.customer(id),
        balance = snapshot.customerBalance(id, today),
        purchases = snapshot.purchasesOf(id),
        payments = snapshot.paymentsOf(id),
        paymentContext = PaymentContext.from(snapshot, id, today = today, text = rememberAppText()),
    )
}

@Preview(name = "Resumo", showBackground = true)
@Composable
private fun SummaryCardPreview() {
    VendasTheme { SummaryCard(previewDetail()) }
}

@Preview(name = "Parcelas", showBackground = true)
@Composable
private fun InstallmentsTabPreview() {
    VendasTheme { InstallmentsTab(previewDetail().purchases, onOpen = {}) }
}

@Preview(name = "Compras", showBackground = true)
@Composable
private fun PurchasesTabPreview() {
    VendasTheme { PurchasesTab(previewDetail().purchases, onOpen = {}) }
}
