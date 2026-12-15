package br.vendas.app.ui.customers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.today
import br.vendas.app.domain.totalBought
import br.vendas.app.domain.totalPaid
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.UserMessages
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.navigation.CustomerRoute
import br.vendas.app.ui.payments.PaidOff
import br.vendas.app.ui.payments.PaymentContext
import br.vendas.app.ui.payments.paymentRegisteredMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class CustomerDetail(
    val customer: Customer,
    val balance: CustomerBalance,
    val purchases: List<Purchase>,
    val payments: List<Payment>,
    val paymentContext: PaymentContext,
) {
    val totalBought: Money get() = purchases.totalBought()
    val totalPaid: Money get() = purchases.totalPaid()
}

@HiltViewModel
class CustomerDetailViewModel internal constructor(
    private val repository: SalesRepository,
    private val messages: UserMessages,
    private val customerId: String,
    private val text: AppText,
    private val clock: Clock,
) : ViewModel() {
    /** Reads the customer from the route the screen was opened with; unit tests pass the id directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        messages: UserMessages,
        savedStateHandle: SavedStateHandle,
        text: AppText,
        clock: Clock,
    ) : this(repository, messages, savedStateHandle.toRoute<CustomerRoute>().customerId, text, clock)

    val loader = AutoLoader(viewModelScope, repository.changes, text) {
        val snapshot = repository.snapshot()
        val today = clock.today()
        CustomerDetail(
            customer = snapshot.customer(customerId),
            balance = snapshot.customerBalance(customerId, today),
            purchases = snapshot.purchasesOf(customerId),
            payments = snapshot.paymentsOf(customerId),
            paymentContext = PaymentContext.from(snapshot, customerId, today = today, text = text),
        )
    }

    var sheetOpen by mutableStateOf(false)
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
     * "Pagamento registrado", then the screen calls [closeSheet].
     */
    var paymentDone by mutableStateOf(false)
        private set

    /** What the payment just recorded paid off, shown once the sheet closes. */
    private var pendingPaidOff: PaidOff? = null

    fun dismissPaidOff() {
        paidOff = null
    }

    fun openSheet() {
        error = null
        paymentDone = false
        sheetOpen = true
    }

    /** Closes the payment sheet; after a payment, this is when a debt paid off is celebrated. */
    fun closeSheet() {
        sheetOpen = false
        paymentDone = false
        paidOff = pendingPaidOff ?: paidOff
        pendingPaidOff = null
    }

    /**
     * [installmentIds] are the installments ticked under "Por parcela": only those are paid. Without
     * them (Outro valor) the amount is split as usual, starting with [installmentId] (null: the oldest).
     */
    fun registerPayment(
        amount: Money,
        paidOn: LocalDate,
        notes: String?,
        installmentId: String? = null,
        installmentIds: List<String> = emptyList(),
    ) {
        if (paymentDone) return
        act { record(NewPayment(customerId, amount, paidOn, installmentId = installmentId, notes = notes, installmentIds = installmentIds)) }
    }

    private suspend fun record(payment: NewPayment) {
        val amount = payment.amount
        val paymentId = repository.registerPayment(payment)
        messages.show(paymentRegisteredMessage(amount, text))
        pendingPaidOff = PaidOff.of(repository.snapshot(), paymentId)
        paymentDone = true
    }

    fun deletePayment(payment: Payment) = act { repository.deletePayment(payment.id) }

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
