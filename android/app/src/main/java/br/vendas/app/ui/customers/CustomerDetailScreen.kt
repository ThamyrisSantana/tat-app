package br.vendas.app.ui.customers

import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogConfirmButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.Customer
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.SHOP_ZONE
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.openWhatsApp
import br.vendas.app.ui.common.plural
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Overline
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.navigation.CustomerRoute
import br.vendas.app.ui.payments.PaymentContext
import br.vendas.app.ui.payments.paymentRegisteredMessage
import br.vendas.app.ui.payments.PaymentSheet
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class CustomerDetail(
    val customer: Customer,
    val balance: CustomerBalance,
    val purchases: List<Purchase>,
    val payments: List<Payment>,
    val paymentContext: PaymentContext,
) {
    val totalBought: Money get() = purchases.filterNot { it.isCanceled }.map { it.total }.sum()
}

@HiltViewModel
class CustomerDetailViewModel @Inject constructor(
    private val repository: SalesRepository,
    private val messages: UserMessages,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val customerId = savedStateHandle.toRoute<CustomerRoute>().customerId

    val loader = AutoLoader(viewModelScope, repository.changes) {
        val snapshot = repository.snapshot()
        val today = today()
        CustomerDetail(
            customer = snapshot.customer(customerId),
            balance = snapshot.customerBalance(customerId, today),
            purchases = snapshot.purchasesOf(customerId),
            payments = snapshot.paymentsOf(customerId),
            paymentContext = PaymentContext.from(snapshot, customerId, today = today),
        )
    }

    var sheetOpen by mutableStateOf(false)
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun openSheet() {
        error = null
        sheetOpen = true
    }

    fun registerPayment(amount: Money, paidOn: LocalDate, notes: String?) = act(closeSheet = true) {
        val paymentId = repository.registerPayment(NewPayment(customerId, amount, paidOn, notes = notes))
        messages.show(paymentRegisteredMessage(repository, paymentId, amount))
    }

    fun deletePayment(payment: Payment) = act(closeSheet = false) { repository.deletePayment(payment.id) }

    private fun act(closeSheet: Boolean, block: suspend () -> Unit) {
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
                if (closeSheet) sheetOpen = false
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                busy = false
            }
        }
    }
}

private enum class CustomerTab { INSTALLMENTS, PURCHASES, PAYMENTS }

@Composable
fun CustomerDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onNewPurchase: () -> Unit,
    onOpenPurchase: (String) -> Unit,
    viewModel: CustomerDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var paymentToDelete by remember { mutableStateOf<Payment?>(null) }
    var tab by rememberSaveable { mutableStateOf(CustomerTab.INSTALLMENTS) }
    val context = LocalContext.current
    val ready = (state as? LoadState.Ready)?.data

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            ready?.customer?.name ?: "Cliente",
            subtitle = ready?.let { "WhatsApp ${PhoneNumbers.format(it.customer.phone)}" },
            onBack = onBack,
        ) {
            CircleIconButton(AppIcons.Edit, "Editar cliente", onEdit)
        }
        LoadStateContent(state, onRetry = viewModel.loader::retry) { detail ->
            val owes = detail.balance.openAmount > Money.ZERO
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { SummaryCard(detail) }
                item {
                    PrimaryButton(
                        text = "Registrar pagamento",
                        onClick = viewModel::openSheet,
                        icon = AppIcons.Cash,
                        enabled = owes,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    // Same height for both buttons, even when a label wraps with a large font.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    ) {
                        PrimaryButton(
                            text = "Cobrar",
                            onClick = { openWhatsApp(context, detail.customer.phone, if (owes) chargeMessage(detail) else "") },
                            icon = AppIcons.Chat,
                            dark = true,
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 46.dp),
                        )
                        SecondaryButton(
                            "Nova compra",
                            onClick = onNewPurchase,
                            icon = AppIcons.Plus,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
                viewModel.error?.takeIf { !viewModel.sheetOpen }?.let { message ->
                    item { Text(message, color = AppTheme.colors.dangerText) }
                }
                item {
                    SegmentedChoice(
                        options = listOf(
                            CustomerTab.INSTALLMENTS to "Parcelas",
                            CustomerTab.PURCHASES to "Compras · ${detail.purchases.size}",
                            CustomerTab.PAYMENTS to "Pagos · ${detail.payments.size}",
                        ),
                        selected = tab,
                        onSelect = { tab = it },
                    )
                }
                when (tab) {
                    CustomerTab.INSTALLMENTS -> item { InstallmentsTab(detail.purchases, onOpenPurchase) }
                    CustomerTab.PURCHASES -> item { PurchasesTab(detail.purchases, onOpenPurchase) }
                    CustomerTab.PAYMENTS -> item { PaymentsTab(detail.payments, onDelete = { paymentToDelete = it }) }
                }
            }

            if (viewModel.sheetOpen) {
                PaymentSheet(
                    context = detail.paymentContext,
                    busy = viewModel.busy,
                    error = viewModel.error,
                    onDismiss = { viewModel.sheetOpen = false },
                    onConfirm = viewModel::registerPayment,
                )
            }
        }
    }

    paymentToDelete?.let { payment ->
        AlertDialog(
            onDismissRequest = { paymentToDelete = null },
            title = { Text("Remover pagamento?") },
            text = { Text("O pagamento de ${payment.amount.format()} em ${payment.paidOn.formatFull()} será removido e as parcelas voltam a ficar em aberto.") },
            confirmButton = {
                DialogConfirmButton("Remover", danger = true, onClick = {
                    paymentToDelete = null
                    viewModel.deletePayment(payment)
                })
            },
            dismissButton = { DialogDismissButton("Voltar", onClick = { paymentToDelete = null }) },
        )
    }
}

/** Total owed, notes, and two small boxes: late (or up to date) and the next due date. */
@Composable
private fun SummaryCard(detail: CustomerDetail) {
    val colors = AppTheme.colors
    val balance = detail.balance
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(colors.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Overline("Total devido")
                Text(balance.openAmount.format(), style = MaterialTheme.typography.headlineLarge, color = colors.ink)
            }
            detail.customer.notes?.let {
                Text(
                    "Obs.: $it",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    color = colors.inkSoft,
                    textAlign = TextAlign.End,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.8f).padding(start = 12.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val boxModifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
            if (balance.isOverdue) {
                Column(boxModifier.background(colors.dangerBg).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text("Atrasado há ${balance.daysOverdue(today())} dias", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.dangerText)
                    Text(balance.overdueAmount.format(), style = MaterialTheme.typography.titleSmall, color = colors.dangerText)
                }
            } else {
                Row(boxModifier.background(colors.successBg).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(colors.successSolid), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Em dia", style = MaterialTheme.typography.titleSmall, color = colors.successText)
                        Text("Nada atrasado", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.successText)
                    }
                }
            }
            Column(boxModifier.background(colors.sunken).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("Próximo vencimento", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.muted)
                Text(balance.nextDueDate?.formatShort() ?: "—", style = MaterialTheme.typography.titleSmall, color = colors.ink)
            }
        }
    }
}

/** "Vestido + 1 item" */
private fun Purchase.summary(): String {
    val first = items.firstOrNull() ?: return "Compra"
    val others = items.size - 1
    val name = if (first.quantity > 1) "${first.quantity}x ${first.productName}" else first.productName
    return if (others == 0) name else "$name + ${plural(others, "item", "itens")}"
}

/** Open installments first (late ones in red), then the paid ones. */
@Composable
private fun InstallmentsTab(purchases: List<Purchase>, onOpen: (String) -> Unit) {
    val today = today()
    val all = purchases.filterNot { it.isCanceled }.flatMap { purchase -> purchase.installments.map { purchase to it } }
    val open = all.filterNot { it.second.isPaid }.sortedBy { it.second.dueDate }
    val paid = all.filter { it.second.isPaid }.sortedByDescending { it.second.dueDate }
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (all.isEmpty()) {
            Panel { Text("Nenhuma compra a prazo ainda.", style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
        }
        if (open.isNotEmpty()) {
            GroupLabel("Em aberto · ${open.size}")
            Panel(contentPadding = PaddingValues(vertical = 2.dp)) {
                open.forEachIndexed { index, (purchase, installment) ->
                    if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                    val late = installment.isOverdue(today)
                    ListRow(
                        title = purchase.summary(),
                        subtitle = (if (late) "Atrasada · venceu ${installment.dueDate.formatShort()}" else "Vence ${installment.dueDate.formatShort()}") +
                            if (installment.isPartiallyPaid) " · pago ${installment.paidAmount.format()}" else "",
                        subtitleColor = if (late) colors.dangerText else null,
                        leading = { NumberChip("${installment.number}/${purchase.installmentCount}", if (late) Tone.DANGER else Tone.NEUTRAL) },
                        trailing = { Text(installment.remaining.format(), style = MaterialTheme.typography.titleSmall, color = colors.ink) },
                        onClick = { onOpen(purchase.id) },
                    )
                }
            }
        }
        if (paid.isNotEmpty()) {
            GroupLabel("Pagas · ${paid.size}", Modifier.padding(top = 4.dp))
            Panel(contentPadding = PaddingValues(vertical = 2.dp)) {
                paid.forEachIndexed { index, (purchase, installment) ->
                    if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                    ListRow(
                        title = purchase.summary(),
                        subtitle = installment.paidAt?.let { "Paga em ${it.atZoneSameInstant(SHOP_ZONE).toLocalDate().formatShort()}" } ?: "Paga",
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
private fun PurchasesTab(purchases: List<Purchase>, onOpen: (String) -> Unit) {
    val today = today()
    val colors = AppTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (purchases.isEmpty()) {
            Panel { Text("Nenhuma compra registrada.", style = MaterialTheme.typography.bodyMedium, color = colors.muted) }
        }
        purchases.forEach { purchase ->
            Panel(onClick = { onOpen(purchase.id) }) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(purchase.summary(), style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        Text(
                            buildString {
                                append(purchase.purchaseDate.formatShort())
                                append(if (purchase.paymentType == PaymentType.INSTALLMENTS) " · A prazo em ${purchase.installmentCount}x" else " · À vista")
                                if (purchase.source == PurchaseSource.WHATSAPP) append(" · via WhatsApp")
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
                                installment.isOverdue(today) -> Color(0xFFE5483A)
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
        purchase.isCanceled -> StatusPill("Cancelada", Tone.NEUTRAL)
        purchase.openAmount == Money.ZERO -> StatusPill(if (purchase.paymentType == PaymentType.CASH) "Paga" else "Quitada", Tone.SUCCESS)
        late > 0 -> StatusPill(if (late == 1) "1 atrasada" else "$late atrasadas", Tone.DANGER)
        purchase.hasPayments -> StatusPill("Falta ${purchase.openAmount.format()}", Tone.WARNING)
        else -> StatusPill("Em aberto", Tone.INFO)
    }
}

@Composable
private fun PaymentsTab(payments: List<Payment>, onDelete: (Payment) -> Unit) {
    val colors = AppTheme.colors
    Panel(contentPadding = PaddingValues(vertical = 2.dp)) {
        if (payments.isEmpty()) {
            Text("Nenhum pagamento registrado.", style = MaterialTheme.typography.bodyMedium, color = colors.muted, modifier = Modifier.padding(16.dp))
        }
        payments.forEachIndexed { index, payment ->
            if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
            ListRow(
                title = payment.amount.format(),
                subtitle = buildString {
                    append(payment.paidOn.formatFull())
                    append(" · ${plural(payment.allocations.size, "parcela", "parcelas")}")
                    payment.notes?.let { append(" · $it") }
                },
                leading = {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(colors.successBg), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Cash, contentDescription = null, tint = colors.successText, modifier = Modifier.size(18.dp))
                    }
                },
                trailing = {
                    IconButton(onClick = { onDelete(payment) }) {
                        Icon(AppIcons.Trash, contentDescription = "Remover pagamento", tint = colors.faint, modifier = Modifier.size(20.dp))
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

/** A friendly reminder listing the open installments. The user reviews it in WhatsApp before sending. */
private fun chargeMessage(detail: CustomerDetail): String {
    val firstName = detail.customer.name.substringBefore(' ')
    val lines = detail.purchases
        .filterNot { it.isCanceled }
        .flatMap { purchase -> purchase.installments.filterNot { it.isPaid }.map { purchase to it } }
        .sortedBy { (_, installment) -> installment.dueDate }
        .joinToString("\n") { (purchase, installment) ->
            "• Parcela ${installment.number}/${purchase.installmentCount}: ${installment.remaining.format()}, " +
                "vence ${installment.dueDate.formatShort()}"
        }
    return "Olá, $firstName! Passando para lembrar das parcelas em aberto:\n$lines\n" +
        "Total: ${detail.balance.openAmount.format()}"
}
