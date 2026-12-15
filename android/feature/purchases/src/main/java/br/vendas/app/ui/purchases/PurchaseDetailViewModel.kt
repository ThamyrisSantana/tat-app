package br.vendas.app.ui.purchases

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.core.ui.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.Payment
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.UserMessage
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.navigation.PurchaseRoute
import br.vendas.app.ui.payments.PaidOff
import br.vendas.app.ui.payments.PaymentContext
import br.vendas.app.ui.payments.paymentRegisteredMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class PurchaseDetail(
    val purchase: Purchase,
    val customer: Customer,
    val payments: List<Payment>,
    val snapshot: SalesSnapshot,
)

@HiltViewModel
class PurchaseDetailViewModel internal constructor(
    private val repository: SalesRepository,
    private val messages: UserMessages,
    private val purchaseId: String,
    private val text: AppText,
    private val clock: Clock,
) : ViewModel() {
    /** Reads the purchase from the route the screen was opened with; unit tests pass the id directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        messages: UserMessages,
        savedStateHandle: SavedStateHandle,
        text: AppText,
        clock: Clock,
    ) : this(repository, messages, savedStateHandle.toRoute<PurchaseRoute>().purchaseId, text, clock)

    val loader = AutoLoader(viewModelScope, repository.changes, text) {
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

    /**
     * True for a moment after a payment is recorded: the sheet stays open while its button shows
     * "Pagamento registrado", then the screen calls [closePayment].
     */
    var paymentDone by mutableStateOf(false)
        private set

    /** What the payment just recorded paid off, shown once the sheet closes. */
    private var pendingPaidOff: PaidOff? = null

    fun dismissPaidOff() {
        paidOff = null
    }

    fun openPayment(detail: PurchaseDetail, installment: Installment?) {
        error = null
        paymentDone = false
        paymentContext = PaymentContext.from(
            snapshot = detail.snapshot,
            customerId = detail.purchase.customerId,
            purchaseId = detail.purchase.id,
            installmentId = installment?.id,
            today = clock.today(),
            text = text,
        )
    }

    /** Closes the payment sheet; after a payment, this is when a purchase paid off is celebrated. */
    fun closePayment() {
        paymentContext = null
        paymentDone = false
        paidOff = pendingPaidOff ?: paidOff
        pendingPaidOff = null
    }

    /**
     * [installmentIds] are the installments ticked under "Por parcela": only those are paid. Without
     * them (Outro valor) the amount is split as usual, starting with [installmentId] (the one tapped).
     */
    fun registerPayment(
        amount: Money,
        paidOn: LocalDate,
        notes: String?,
        installmentId: String? = paymentContext?.installmentId,
        installmentIds: List<String> = emptyList(),
    ) {
        val context = paymentContext ?: return
        if (paymentDone) return
        act {
            val paymentId = repository.registerPayment(
                NewPayment(context.customerId, amount, paidOn, context.purchaseId, installmentId, notes, installmentIds),
            )
            messages.show(paymentRegisteredMessage(amount, text))
            pendingPaidOff = PaidOff.of(repository.snapshot(), paymentId)
            paymentDone = true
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
                messages.show(UserMessage(text.get(R.string.sale_deleted)))
                deleted = true
            } catch (e: Exception) {
                deleteError = text.friendlyError(e)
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
                error = text.friendlyError(e)
            } finally {
                busy = false
            }
        }
    }
}
