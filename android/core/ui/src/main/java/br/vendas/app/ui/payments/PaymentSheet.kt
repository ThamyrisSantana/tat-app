package br.vendas.app.ui.payments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.domain.AllocationCandidate
import br.vendas.app.domain.Money
import br.vendas.app.domain.PaymentAllocator
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.domain.sum
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.BUTTON_DONE_HOLD_MILLIS
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.SheetShape
import br.vendas.app.ui.design.SheetTitle
import br.vendas.app.ui.theme.AppTheme
import kotlinx.coroutines.delay
import java.time.LocalDate

/** An open installment as the sheet lists it under "Por parcela", with what is still owed on it. */
data class PayableInstallment(
    val id: String,
    val number: Int,
    val count: Int,
    val dueDate: LocalDate,
    val remaining: Money,
    /** The purchase's date when the sheet lists more than one purchase; null otherwise. */
    val purchaseDate: LocalDate?,
)

/** Everything the payment sheet needs: where the money can go and the amounts to suggest. */
data class PaymentContext(
    val customerId: String,
    val customerName: String,
    /** Only this purchase's installments; null for any of the customer's purchases. */
    val purchaseId: String?,
    /** Installment to pay first, when the user tapped "Pagar" on one. */
    val installmentId: String?,
    val candidates: List<AllocationCandidate>,
    /** Installment id to a readable name ("Parcela 2/3 · vence 25/11"). */
    val labels: Map<String, String>,
    /** Quick amounts, e.g. "Parcela" to R$ 20,00. */
    val suggestions: List<Pair<String, Money>>,
    /** The open installments in the order a payment reaches them (the chosen one first). */
    val installments: List<PayableInstallment> = emptyList(),
) {
    val openAmount: Money get() = candidates.map { it.remaining }.sum()

    companion object {
        fun from(
            snapshot: SalesSnapshot,
            customerId: String,
            purchaseId: String? = null,
            installmentId: String? = null,
            today: LocalDate,
            text: AppText,
        ): PaymentContext {
            val candidates = snapshot.allocationCandidates(customerId, purchaseId)
            val purchases = snapshot.purchases.filter { it.customerId == customerId }
            val labels = purchases.flatMap { purchase ->
                purchase.installments.map { installment ->
                    val prefix = if (purchaseId == null) text.get(R.string.pay_purchase_prefix, purchase.purchaseDate.formatShort()) else ""
                    installment.id to text.get(
                        R.string.pay_installment_label,
                        prefix,
                        installment.number,
                        purchase.installmentCount,
                        installment.dueDate.formatShort(),
                    )
                }
            }.toMap()
            val ordered = candidates.sortedWith(
                compareByDescending<AllocationCandidate> { it.installmentId == installmentId }
                    .thenBy { it.dueDate }
                    .thenBy { it.purchaseOrder }
                    .thenBy { it.number },
            )
            val chosen = candidates.firstOrNull { it.installmentId == installmentId } ?: ordered.firstOrNull()
            val overdue = candidates.filter { it.dueDate.isBefore(today) }.map { it.remaining }.sum()
            val total = candidates.map { it.remaining }.sum()
            val suggestions = buildList {
                chosen?.let { add(text.get(if (installmentId != null) R.string.pay_this_installment else R.string.pay_next_installment) to it.remaining) }
                if (overdue > Money.ZERO) add(text.get(R.string.overdue) to overdue)
                if (total > Money.ZERO) add(text.get(R.string.pay_all_open) to total)
            }.distinctBy { it.second }
            val purchaseOf = purchases.flatMap { purchase -> purchase.installments.map { it.id to purchase } }.toMap()
            val open = ordered.filter { it.remaining > Money.ZERO }
            val severalPurchases = open.mapNotNull { purchaseOf[it.installmentId]?.id }.distinct().size > 1
            val installments = open.mapNotNull { candidate ->
                val purchase = purchaseOf[candidate.installmentId] ?: return@mapNotNull null
                PayableInstallment(
                    id = candidate.installmentId,
                    number = candidate.number,
                    count = purchase.installmentCount,
                    dueDate = candidate.dueDate,
                    remaining = candidate.remaining,
                    purchaseDate = if (severalPurchases) purchase.purchaseDate else null,
                )
            }
            return PaymentContext(
                customerId = customerId,
                customerName = snapshot.customer(customerId).name,
                purchaseId = purchaseId,
                installmentId = installmentId,
                candidates = candidates,
                labels = labels,
                suggestions = suggestions,
                installments = installments,
            )
        }
    }
}

/** The two ways to say what is being paid: tick installments, or type any amount. */
internal enum class PayMode { BY_INSTALLMENT, OTHER_AMOUNT }

/**
 * Bottom sheet to record money received, after the owner's design of 2026-12-15: the customer's
 * avatar with "Pagamento de <nome>", a "Por parcela / Outro valor" switch, and at the bottom the
 * date, the note and the navy button.
 *
 * "Por parcela" lists the open installments, each with a tick; any of them can be ticked, in any
 * order ("Marcar todas" ticks or clears them all), and the button says the ticked total. They go
 * to the database as the list of installments to pay, so exactly those are paid and nothing is
 * split over the others (ADR 0025). "Outro valor" is the free amount, with the quick amounts and
 * the "Como o valor será aplicado" preview of [PaymentAllocator]: the usual split.
 *
 * While [busy] the button shows its loading dots. Once the payment is recorded ([done]) the button
 * says so, with confetti, and after [BUTTON_DONE_HOLD_MILLIS] the sheet calls [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSheet(
    context: PaymentContext,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (amount: Money, paidOn: LocalDate, notes: String?, installmentId: String?, installmentIds: List<String>) -> Unit,
    done: Boolean = false,
) {
    // The screen's data reloads as soon as the payment is saved; the sheet keeps showing what was
    // paid (not "nothing open") until it closes.
    val frozenKey: Any = if (busy || done) Unit else context
    val shown = remember(frozenKey) { context }
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(done) {
        if (done) {
            delay(BUTTON_DONE_HOLD_MILLIS)
            dismiss()
        }
    }
    // "Outro valor" on a sale opens on the free amount; everything else starts on the installments.
    val startOnAmount = (shown.purchaseId != null && shown.installmentId == null) || shown.installments.isEmpty()
    var mode by remember { mutableStateOf(if (startOnAmount) PayMode.OTHER_AMOUNT else PayMode.BY_INSTALLMENT) }
    // Starts with the installment tapped, or the first in line (the list puts the tapped one first).
    var selectedIds by remember { mutableStateOf(setOfNotNull(shown.installments.firstOrNull()?.id)) }
    var amountText by remember { mutableStateOf(shown.suggestions.firstOrNull()?.second?.toInputText().orEmpty()) }
    var paidOn by remember { mutableStateOf(today()) }
    var notes by remember { mutableStateOf("") }

    val typed = Money.parse(amountText)
    val preview = remember(typed, paidOn, shown) {
        if (typed == null || typed <= Money.ZERO) {
            null
        } else {
            try {
                Result.success(PaymentAllocator.allocate(typed, shown.candidates, paidOn, shown.installmentId))
            } catch (e: PaymentExceedsOpenAmountException) {
                Result.failure(e)
            }
        }
    }
    val byInstallment = mode == PayMode.BY_INSTALLMENT
    // In list order (the order a payment reaches them), so the request is the same every time.
    val ticked = shown.installments.filter { it.id in selectedIds }
    val amount: Money? = if (byInstallment) {
        ticked.map { it.remaining }.sum()
    } else {
        typed?.takeIf { preview?.isSuccess == true }
    }?.takeIf { it > Money.ZERO }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = AppTheme.colors.card,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SheetTitle(
                    text = stringResource(R.string.pay_title, shown.customerName),
                    onClose = onDismiss,
                    leading = { Avatar(shown.customerName, size = 44.dp) },
                    subtitle = pluralStringResource(R.plurals.pay_open_summary, shown.installments.size, shown.openAmount.format(), shown.installments.size),
                    roundClose = true,
                )
                if (shown.installments.isNotEmpty()) {
                    SegmentedChoice(
                        options = listOf(
                            PayMode.BY_INSTALLMENT to stringResource(R.string.pay_by_installment),
                            PayMode.OTHER_AMOUNT to stringResource(R.string.payment_other_amount),
                        ),
                        selected = mode,
                        onSelect = { mode = it },
                    )
                }
            }

            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (byInstallment) {
                    InstallmentChoice(
                        installments = shown.installments,
                        selectedIds = selectedIds,
                        onToggle = { id -> selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id },
                        onToggleAll = {
                            val all = shown.installments.map { it.id }.toSet()
                            selectedIds = if (selectedIds.containsAll(all)) emptySet() else all
                        },
                    )
                } else {
                    OtherAmount(
                        context = shown,
                        amountText = amountText,
                        onAmountChange = { amountText = it },
                        preview = preview,
                    )
                }
            }

            PaymentFooter(
                paidOn = paidOn,
                onDateChange = { paidOn = it },
                notes = notes,
                onNotesChange = { notes = it },
                error = error,
            ) {
                PrimaryButton(
                    text = amount?.let { stringResource(R.string.pay_register_amount, it.format()) } ?: stringResource(R.string.payment_register),
                    onClick = {
                        if (amount != null) {
                            val note = notes.trim().ifEmpty { null }
                            if (byInstallment) {
                                onConfirm(amount, paidOn, note, null, ticked.map { it.id })
                            } else {
                                onConfirm(amount, paidOn, note, shown.installmentId, emptyList())
                            }
                        }
                    },
                    icon = AppIcons.Check,
                    enabled = amount != null,
                    dark = true,
                    loading = busy,
                    doneText = if (done) stringResource(R.string.pay_done) else null,
                    celebrate = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** "Pagamento registrado". A payment typed by mistake is removed from its row in the sale. */
fun paymentRegisteredMessage(amount: Money, text: AppText) = UserMessage(text.get(R.string.pay_registered, amount.format()))
