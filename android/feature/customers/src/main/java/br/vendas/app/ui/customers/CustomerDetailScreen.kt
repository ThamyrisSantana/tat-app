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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.Purchase
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.PickerSheet
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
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
    /** "Cobrar": opens the receipt of that purchase, which goes to the customer's WhatsApp. */
    onCharge: (String) -> Unit,
    viewModel: CustomerDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var paymentToDelete by remember { mutableStateOf<Payment?>(null) }
    var tab by rememberSaveable { mutableStateOf(CustomerTab.INSTALLMENTS) }
    var pickingCharge by rememberSaveable { mutableStateOf(false) }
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
                            onClick = {
                                // One open purchase goes straight to its receipt; with more, the seller picks one.
                                val open = openPurchases(detail)
                                when {
                                    open.size == 1 -> onCharge(open.single().id)
                                    open.size > 1 -> pickingCharge = true
                                }
                            },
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
                    done = viewModel.paymentDone,
                    error = viewModel.error,
                    onDismiss = viewModel::closeSheet,
                    onConfirm = viewModel::registerPayment,
                )
            }

            if (pickingCharge) {
                ChargePickerSheet(
                    purchases = openPurchases(detail),
                    onPick = {
                        pickingCharge = false
                        onCharge(it)
                    },
                    onDismiss = { pickingCharge = false },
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

/** Purchases with something still to pay, the one due first on top. */
private fun openPurchases(detail: CustomerDetail): List<Purchase> =
    detail.purchases
        .filter { !it.isCanceled && it.openAmount > Money.ZERO }
        .sortedBy { purchase -> purchase.installments.filterNot { it.isPaid }.minOfOrNull { it.dueDate } }

/** "Qual compra cobrar?": one row per open purchase, with its date and what is still open. */
@Composable
private fun ChargePickerSheet(purchases: List<Purchase>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val appText = rememberAppText()
    PickerSheet(title = stringResource(R.string.charge_pick_title), onDismiss = onDismiss) {
        purchases.forEachIndexed { index, purchase ->
            if (index > 0) RowDivider()
            ListRow(
                title = purchase.summary(appText),
                subtitle = stringResource(R.string.charge_pick_open, purchase.purchaseDate.formatShort(), purchase.openAmount.format()),
                showArrow = true,
                onClick = { onPick(purchase.id) },
            )
        }
    }
}
