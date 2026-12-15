package br.vendas.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import br.vendas.app.core.ui.R
import br.vendas.app.data.PendingWriteInfo
import br.vendas.app.data.Refusal
import br.vendas.app.domain.Money
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.theme.VendasTheme

/** Which of the dialogs below is open. */
@Stable
internal class PendingWriteDialogState {
    var showRefused by mutableStateOf(false)
    var askBeforeSignOut by mutableStateOf(false)

    /** Unsent sales and payments exist only on the phone: signing out would erase them, so ask first. */
    fun signOut(pendingWrites: List<PendingWriteInfo>, signOut: () -> Unit) {
        if (pendingWrites.isEmpty()) signOut() else askBeforeSignOut = true
    }
}

@Composable
internal fun PendingWriteDialogs(
    state: PendingWriteDialogState,
    pendingWrites: List<PendingWriteInfo>,
    onDiscard: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val refused = pendingWrites.firstOrNull { it.refusal != null }
    if (state.showRefused && refused != null) {
        RefusedWriteDialog(
            refused,
            onDiscard = {
                state.showRefused = false
                onDiscard(refused.id)
            },
            onDismiss = { state.showRefused = false },
        )
    }
    if (state.askBeforeSignOut) {
        SignOutWithPendingDialog(
            count = pendingWrites.size,
            onSignOut = {
                state.askBeforeSignOut = false
                onSignOut()
            },
            onDismiss = { state.askBeforeSignOut = false },
        )
    }
}

/**
 * The first sale or payment the server refused, with why, and the choice to discard it so the
 * writes after it can be sent (docs/adr/0009-offline-writes.md). Nothing is discarded by itself.
 */
@Composable
internal fun RefusedWriteDialog(write: PendingWriteInfo, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    val name = write.customerName ?: stringResource(R.string.pending_someone)
    val amount = write.amount
    val what = when {
        write.isPayment -> stringResource(R.string.pending_refused_payment, write.amount?.format().orEmpty(), name)
        amount != null -> stringResource(R.string.pending_refused_sale, amount.format(), name)
        else -> stringResource(R.string.pending_refused_sale_no_amount, name)
    }
    val why = when (write.refusal) {
        Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT -> stringResource(R.string.pending_reason_exceeds)
        Refusal.INSTALLMENT_NOT_OPEN -> stringResource(R.string.pending_reason_installment_not_open)
        Refusal.NOT_FOUND -> stringResource(R.string.pending_reason_not_found)
        else -> stringResource(R.string.pending_reason_other)
    }
    ConfirmDialog(
        title = stringResource(R.string.pending_refused_title),
        message = stringResource(R.string.pending_refused_message, what, why),
        confirmText = stringResource(R.string.pending_discard),
        dismissText = stringResource(R.string.pending_keep),
        onConfirm = onDiscard,
        onDismiss = onDismiss,
    )
}

/** Signing out erases the queue with the rest of the copy, so it asks first when the queue is not empty. */
@Composable
internal fun SignOutWithPendingDialog(count: Int, onSignOut: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.sign_out_pending_title),
        message = pluralStringResource(R.plurals.sign_out_pending_message, count, count),
        confirmText = stringResource(R.string.sign_out_pending_confirm),
        dismissText = stringResource(R.string.action_cancel),
        onConfirm = onSignOut,
        onDismiss = onDismiss,
    )
}

@Preview(name = "Registro recusado", showBackground = true)
@Composable
private fun RefusedWriteDialogPreview() {
    VendasTheme {
        RefusedWriteDialog(
            PendingWriteInfo("1", isPayment = true, customerName = "Ana Lima", amount = Money(3000), refusal = Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT),
            onDiscard = {},
            onDismiss = {},
        )
    }
}

@Preview(name = "Sair com registros não enviados", showBackground = true)
@Composable
private fun SignOutWithPendingDialogPreview() {
    VendasTheme { SignOutWithPendingDialog(count = 2, onSignOut = {}, onDismiss = {}) }
}
