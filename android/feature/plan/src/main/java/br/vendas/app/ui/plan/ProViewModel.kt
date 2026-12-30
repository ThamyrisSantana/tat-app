package br.vendas.app.ui.plan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.billing.BillingException
import br.vendas.app.billing.BillingPeriod
import br.vendas.app.billing.BillingProblem
import br.vendas.app.billing.BillingSource
import br.vendas.app.billing.ProOffer
import br.vendas.app.billing.PurchaseHost
import br.vendas.app.billing.PurchaseOutcome
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.PlanRepository
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The TAT Pro screen: the plan the account has, the prices, buying and restoring. A purchase does
 * not make anyone Pro here: the store tells the server, and this waits for the server's answer.
 */
@HiltViewModel
class ProViewModel @Inject constructor(
    private val plans: PlanRepository,
    private val billing: BillingSource,
    private val auth: AuthGateway,
    private val text: AppText,
) : ViewModel() {
    enum class Action { BUYING, RESTORING }

    val plan = plans.plan

    /** False in a build without a store: the screen says so instead of offering a purchase. */
    val canSell = billing.available

    var offers by mutableStateOf<List<ProOffer>>(emptyList())
        private set
    var loadingOffers by mutableStateOf(canSell)
        private set

    /** Why the prices are not there; the screen offers to try again. */
    var offersError by mutableStateOf<String?>(null)
        private set

    var period by mutableStateOf(BillingPeriod.YEARLY)
        private set
    val selected: ProOffer? get() = offers.find { it.period == period } ?: offers.firstOrNull()

    /** What is running; the buttons wait for it. */
    var action by mutableStateOf<Action?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Good news, or what a purchase is waiting for. */
    var notice by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch { plans.refresh() }
        loadOffers()
    }

    fun loadOffers() {
        if (!canSell) return
        loadingOffers = true
        offersError = null
        viewModelScope.launch {
            runCatching {
                auth.userId?.let { billing.start(it) }
                billing.offers()
            }.onSuccess {
                offers = it
                if (it.isEmpty()) offersError = text.get(R.string.pro_error_store)
            }.onFailure { offersError = message(it) }
            loadingOffers = false
        }
    }

    fun choose(period: BillingPeriod) {
        this.period = period
    }

    fun buy(host: PurchaseHost) {
        val offer = selected ?: return
        perform(Action.BUYING) {
            when (billing.buy(host, offer)) {
                PurchaseOutcome.PAID -> waitForPro()
                PurchaseOutcome.WAITING_FOR_PAYMENT -> notice = text.get(R.string.pro_waiting_payment)
                PurchaseOutcome.CANCELED -> Unit
            }
        }
    }

    fun restore() = perform(Action.RESTORING) {
        if (billing.restore()) waitForPro() else error = text.get(R.string.pro_restore_none)
    }

    /** The store tells the server within seconds; past [ANSWER_TRIES] the screen says it is still coming. */
    private suspend fun waitForPro() {
        repeat(ANSWER_TRIES) {
            plans.refresh()
            if (plan.value.subscription != null) {
                notice = text.get(R.string.pro_done)
                return
            }
            delay(ANSWER_WAIT_MILLIS)
        }
        notice = text.get(R.string.pro_waiting)
    }

    private fun perform(what: Action, block: suspend () -> Unit) {
        if (action != null) return
        action = what
        error = null
        notice = null
        viewModelScope.launch {
            runCatching { block() }.onFailure { error = message(it) }
            action = null
        }
    }

    /** What to say about [e]; leaving the screen is not a failure and goes on cancelling. */
    private fun message(e: Throwable): String = when ((e as? BillingException)?.problem) {
        BillingProblem.OFFLINE -> text.get(R.string.error_offline)
        BillingProblem.OTHER_ACCOUNT -> text.get(R.string.pro_error_other_account)
        BillingProblem.NOT_ALLOWED -> text.get(R.string.pro_error_not_allowed)
        BillingProblem.STORE -> text.get(R.string.pro_error_store)
        null -> if (e is CancellationException) throw e else text.friendlyError(e)
    }

    companion object {
        const val ANSWER_TRIES = 10
        const val ANSWER_WAIT_MILLIS = 2_000L
    }
}
