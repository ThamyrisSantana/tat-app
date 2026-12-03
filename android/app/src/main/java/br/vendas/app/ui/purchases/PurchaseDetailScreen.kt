package br.vendas.app.ui.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.navigation.PurchaseRoute
import br.vendas.app.ui.payments.PaidOff
import br.vendas.app.ui.payments.PaidOffCelebration
import br.vendas.app.ui.payments.PaymentContext
import br.vendas.app.ui.payments.PaymentSheet
import br.vendas.app.ui.payments.paymentCoverageText
import br.vendas.app.ui.payments.paymentRegisteredMessage
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class PurchaseDetail(
    val purchase: Purchase,
    val customer: Customer,
    val payments: List<Payment>,
    val snapshot: SalesSnapshot,
)

@HiltViewModel
class PurchaseDetailViewModel @Inject constructor(
    private val repository: SalesRepository,
    private val messages: UserMessages,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val purchaseId = savedStateHandle.toRoute<PurchaseRoute>().purchaseId

    val loader = AutoLoader(viewModelScope, repository.changes) {
        val snapshot = repository.snapshot()
        val purchase = snapshot.purchase(purchaseId)
        PurchaseDetail(purchase, snapshot.customer(purchase.customerId), snapshot.paymentsOfPurchase(purchaseId), snapshot)
    }

    /** Non-null while the payment sheet is open: the context it was opened with. */
    var paymentContext by mutableStateOf<PaymentContext?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Set when a payment just paid a purchase off, to celebrate it. */
    var paidOff by mutableStateOf<PaidOff?>(null)
        private set

    fun dismissPaidOff() {
        paidOff = null
    }

    fun openPayment(detail: PurchaseDetail, installment: Installment?) {
        error = null
        paymentContext = PaymentContext.from(
            snapshot = detail.snapshot,
            customerId = detail.purchase.customerId,
            purchaseId = detail.purchase.id,
            installmentId = installment?.id,
            today = today(),
        )
    }

    fun closePayment() {
        paymentContext = null
    }

    fun registerPayment(amount: Money, paidOn: LocalDate, notes: String?) {
        val context = paymentContext ?: return
        act {
            val paymentId = repository.registerPayment(
                NewPayment(context.customerId, amount, paidOn, context.purchaseId, context.installmentId, notes),
            )
            paymentContext = null
            messages.show(paymentRegisteredMessage(repository, paymentId, amount))
            paidOff = PaidOff.of(repository.snapshot(), paymentId)
        }
    }

    fun deletePayment(payment: Payment) = act { repository.deletePayment(payment.id) }

    fun cancel(purchase: Purchase) = act { repository.cancelPurchase(purchase.id) }

    /** True from the moment a delete starts until it fails; once it succeeds the screen closes. */
    var deleting by mutableStateOf(false)
        private set
    var deleteError by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
        private set

    fun clearDeleteError() {
        deleteError = null
    }

    fun delete(purchase: Purchase) {
        deleting = true
        deleteError = null
        viewModelScope.launch {
            try {
                repository.deletePurchase(purchase.id)
                messages.show(UserMessage(AppText.get(R.string.sale_deleted)))
                deleted = true
            } catch (e: Exception) {
                deleteError = friendlyError(e)
                deleting = false
            }
        }
    }

    private fun act(block: suspend () -> Unit) {
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun PurchaseDetailScreen(
    onBack: () -> Unit,
    onOpenReceipt: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    viewModel: PurchaseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var confirmCancel by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<Payment?>(null) }

    if (viewModel.deleted) LaunchedEffect(Unit) { onDeleted() }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.purchase_title), onBack = onBack)
        // Once the sale is gone the reload cannot find it: keep that error off the screen while it closes.
        val shown = if (viewModel.deleting && state is LoadState.Failed) LoadState.Loading else state
        LoadStateContent(shown, onRetry = viewModel.loader::retry) { detail ->
            val purchase = detail.purchase
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { Summary(detail) }
                item { Items(detail) }
                viewModel.error?.takeIf { viewModel.paymentContext == null }?.let { message ->
                    item { Text(message, color = AppTheme.colors.dangerText) }
                }
                if (purchase.installments.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.tab_installments)) }
                    item {
                        Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
                            purchase.installments.forEachIndexed { index, installment ->
                                if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                                InstallmentRow(
                                    installment = installment,
                                    count = purchase.installmentCount,
                                    enabled = !viewModel.busy && !purchase.isCanceled,
                                    onPay = { viewModel.openPayment(detail, installment) },
                                )
                            }
                        }
                    }
                }
                item {
                    // Same height for both buttons, even when a label wraps with a large font.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    ) {
                        SecondaryButton(
                            stringResource(R.string.receipt),
                            onClick = { onOpenReceipt(purchase.id) },
                            icon = AppIcons.Receipt,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        if (purchase.openAmount > Money.ZERO && !purchase.isCanceled) {
                            PrimaryButton(
                                stringResource(R.string.payment_other_amount),
                                onClick = { viewModel.openPayment(detail, installment = null) },
                                enabled = !viewModel.busy,
                                dark = true,
                                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 46.dp),
                            )
                        }
                    }
                }
                if (detail.payments.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.purchase_payments)) }
                    item {
                        Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
                            val installmentsById = remember(purchase) { purchase.installments.associateBy { it.id } }
                            detail.payments.forEachIndexed { index, payment ->
                                if (index > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                                val covered = paymentCoverageText(payment.coverage(installmentsById))
                                ListRow(
                                    title = payment.amount.format(),
                                    subtitle = listOfNotNull(payment.paidOn.formatFull(), covered, payment.notes).joinToString(" · "),
                                    trailing = {
                                        IconButton(onClick = { paymentToDelete = payment }, enabled = !viewModel.busy) {
                                            Icon(AppIcons.Trash, contentDescription = stringResource(R.string.payment_remove), tint = AppTheme.colors.faint, modifier = Modifier.size(20.dp))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                if (!purchase.isCanceled) {
                    item {
                        SecondaryButton(
                            stringResource(R.string.purchase_edit),
                            onClick = { onEdit(purchase.id) },
                            icon = AppIcons.Edit,
                            enabled = !viewModel.busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        TextButton(
                            onClick = { confirmCancel = true },
                            enabled = !viewModel.busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.purchase_cancel), color = AppTheme.colors.dangerText, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp)) }
                    }
                }
                item {
                    TextButton(
                        onClick = {
                            viewModel.clearDeleteError()
                            confirmDelete = true
                        },
                        enabled = !viewModel.busy && !viewModel.deleting,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.purchase_delete), color = AppTheme.colors.dangerText, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp)) }
                }
            }

            viewModel.paymentContext?.let { context ->
                PaymentSheet(
                    context = context,
                    busy = viewModel.busy,
                    error = viewModel.error,
                    onDismiss = viewModel::closePayment,
                    onConfirm = viewModel::registerPayment,
                )
            }

            if (confirmCancel) {
                ConfirmDialog(
                    title = stringResource(R.string.purchase_cancel_title),
                    message = stringResource(R.string.purchase_cancel_body),
                    confirmText = stringResource(R.string.purchase_cancel),
                    dismissText = stringResource(R.string.action_back),
                    onConfirm = {
                        confirmCancel = false
                        viewModel.cancel(purchase)
                    },
                    onDismiss = { confirmCancel = false },
                )
            }

            if (confirmDelete && !viewModel.deleted) {
                if (purchase.hasPayments) {
                    // Same rule as cancelling: the payments go first, so none loses what it paid.
                    ConfirmDialog(
                        title = stringResource(R.string.purchase_delete_title),
                        message = stringResource(R.string.purchase_delete_body_paid),
                        confirmText = stringResource(R.string.action_ok),
                        dismissText = stringResource(R.string.action_back),
                        icon = AppIcons.Trash,
                        danger = false,
                        onConfirm = { confirmDelete = false },
                        onDismiss = { confirmDelete = false },
                    )
                } else {
                    ConfirmDialog(
                        title = stringResource(R.string.purchase_delete_title),
                        message = stringResource(R.string.purchase_delete_body, purchase.total.format(), detail.customer.name),
                        confirmText = stringResource(R.string.purchase_delete_confirm),
                        dismissText = stringResource(R.string.action_back),
                        icon = AppIcons.Trash,
                        busy = viewModel.deleting,
                        error = viewModel.deleteError,
                        onConfirm = { viewModel.delete(purchase) },
                        onDismiss = { confirmDelete = false },
                    )
                }
            }
        }
    }

    viewModel.paidOff?.let { PaidOffCelebration(it, onDone = viewModel::dismissPaidOff) }

    paymentToDelete?.let { payment ->
        ConfirmDialog(
            title = stringResource(R.string.payment_remove_title),
            message = stringResource(R.string.payment_remove_body_purchase, payment.amount.format()),
            confirmText = stringResource(R.string.action_remove),
            dismissText = stringResource(R.string.action_back),
            icon = AppIcons.Trash,
            onConfirm = {
                paymentToDelete = null
                viewModel.deletePayment(payment)
            },
            onDismiss = { paymentToDelete = null },
        )
    }
}

/** Violet card: who bought, when and how, the total and one bar per installment. */
@Composable
private fun Summary(detail: PurchaseDetail) {
    val purchase = detail.purchase
    val today = today()
    val colors = AppTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(colors.inverseCard).padding(18.dp),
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
private fun Items(detail: PurchaseDetail) {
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
private fun InstallmentRow(installment: Installment, count: Int, enabled: Boolean, onPay: () -> Unit) {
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
                    .clip(PillShape)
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
