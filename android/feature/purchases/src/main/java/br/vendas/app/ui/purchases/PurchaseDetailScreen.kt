package br.vendas.app.ui.purchases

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatFull
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.payments.PaidOffCelebration
import br.vendas.app.ui.payments.PaymentSheet
import br.vendas.app.ui.payments.paymentCoverageText
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.core.designsystem.R as DesignR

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
                    item { ErrorText(message) }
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
                    done = viewModel.paymentDone,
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
                    dismissText = stringResource(DesignR.string.action_back),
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
                        dismissText = stringResource(DesignR.string.action_back),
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
                        dismissText = stringResource(DesignR.string.action_back),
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
