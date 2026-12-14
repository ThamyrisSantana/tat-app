package br.vendas.app.ui.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.openWhatsApp
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.payments.PaidOffCelebration
import br.vendas.app.ui.payments.PaymentSheet
import br.vendas.app.core.designsystem.R as DesignR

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
    val appText = rememberAppText()
    val ready = (state as? LoadState.Ready)?.data

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            ready?.customer?.name ?: stringResource(R.string.customer_fallback_title),
            subtitle = ready?.let { stringResource(R.string.customer_whatsapp, PhoneNumbers.format(it.customer.phone)) },
            onBack = onBack,
        ) {
            CircleIconButton(AppIcons.Edit, stringResource(R.string.customer_edit), onEdit)
        }
        LoadStateContent(state, onRetry = viewModel.loader::retry) { detail ->
            val owes = detail.balance.openAmount > Money.ZERO
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // First thing on the screen, so nobody misses that the record was removed.
                if (detail.balance.removed) {
                    item {
                        NoteBox(
                            stringResource(R.string.customer_removed_note),
                            tone = Tone.WARNING,
                            icon = AppIcons.PersonRemoved,
                            title = stringResource(R.string.customer_removed),
                        )
                    }
                }
                item { SummaryCard(detail) }
                item {
                    PrimaryButton(
                        text = stringResource(R.string.payment_register),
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
                            text = stringResource(R.string.action_charge),
                            onClick = { openWhatsApp(context, detail.customer.phone, chargeMessage(detail, appText)) },
                            icon = AppIcons.Chat,
                            dark = true,
                            // Nothing to charge without an open purchase (none yet, or all paid or canceled).
                            enabled = owes,
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 46.dp),
                        )
                        SecondaryButton(
                            stringResource(R.string.purchase_new),
                            onClick = onNewPurchase,
                            icon = AppIcons.Plus,
                            // The database refuses new sales for a removed customer.
                            enabled = !detail.balance.removed,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
                viewModel.error?.takeIf { !viewModel.sheetOpen }?.let { message ->
                    item { ErrorText(message) }
                }
                item {
                    SegmentedChoice(
                        options = listOf(
                            CustomerTab.INSTALLMENTS to stringResource(R.string.tab_installments),
                            CustomerTab.PURCHASES to stringResource(R.string.tab_purchases, detail.purchases.size),
                            CustomerTab.PAYMENTS to stringResource(R.string.tab_payments, detail.payments.size),
                        ),
                        selected = tab,
                        onSelect = { tab = it },
                    )
                }
                when (tab) {
                    CustomerTab.INSTALLMENTS -> item { InstallmentsTab(detail.purchases, onOpenPurchase) }
                    CustomerTab.PURCHASES -> item { PurchasesTab(detail.purchases, onOpenPurchase) }
                    CustomerTab.PAYMENTS -> item { PaymentsTab(detail.payments, detail.purchases, onDelete = { paymentToDelete = it }) }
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

    viewModel.paidOff?.let { PaidOffCelebration(it, onDone = viewModel::dismissPaidOff) }

    paymentToDelete?.let { payment ->
        ConfirmDialog(
            title = stringResource(R.string.payment_remove_title),
            message = stringResource(R.string.payment_remove_body_customer, payment.amount.format(), payment.paidOn.formatFull()),
            confirmText = stringResource(R.string.action_remove),
            dismissText = stringResource(DesignR.string.action_back),
            icon = AppIcons.Trash,
            onConfirm = {
                paymentToDelete = null
                viewModel.deletePayment(payment)
            },
            onDismiss = { paymentToDelete = null },
        )
    }
}

/** A friendly reminder listing the open installments. The user reviews it in WhatsApp before sending. */
private fun chargeMessage(detail: CustomerDetail, text: AppText): String {
    val firstName = detail.customer.name.substringBefore(' ')
    val lines = detail.purchases
        .filterNot { it.isCanceled }
        .flatMap { purchase -> purchase.installments.filterNot { it.isPaid }.map { purchase to it } }
        .sortedBy { (_, installment) -> installment.dueDate }
        .joinToString("\n") { (purchase, installment) ->
            text.get(
                R.string.charge_line,
                installment.number,
                purchase.installmentCount,
                installment.remaining.format(),
                installment.dueDate.formatShort(),
            )
        }
    return text.get(R.string.charge_message_list, firstName, lines, detail.balance.openAmount.format())
}
