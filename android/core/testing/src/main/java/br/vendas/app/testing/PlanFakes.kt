package br.vendas.app.testing

import br.vendas.app.billing.BillingPeriod
import br.vendas.app.billing.BillingSource
import br.vendas.app.billing.ProOffer
import br.vendas.app.billing.PurchaseHost
import br.vendas.app.billing.PurchaseOutcome
import br.vendas.app.data.AuthState
import br.vendas.app.data.PlanRemote
import br.vendas.app.data.PlanRepository
import br.vendas.app.data.PlanStore
import br.vendas.app.domain.Plan
import java.time.Clock

/** The free plan with Pro switched on: 30 customers at most, none of the Pro features. */
val FREE_PLAN = Plan(proEnabled = true, pro = false, customerLimit = 30, customerCount = 12)

/** The plan on the "server", in memory. [failNext] makes the next load throw. */
class FakePlanRemote(var plan: Plan = Plan.OPEN) : PlanRemote {
    var failNext: Exception? = null
    var loads = 0
        private set

    /** Runs at the start of each load: change [plan] from it to have the server answer something new. */
    var onLoad: () -> Unit = {}

    override suspend fun load(): Plan {
        loads++
        onLoad()
        failNext?.let {
            failNext = null
            throw it
        }
        return plan
    }
}

/** The phone's copy of the plan, in memory. */
class MemoryPlanStore(var saved: Plan? = null, override var owner: String? = null) : PlanStore {
    override fun load() = saved

    override fun save(plan: Plan, owner: String) {
        saved = plan
        this.owner = owner
    }

    override fun clear() {
        saved = null
        owner = null
    }
}

/** A repository that already holds [plan], for ViewModels that only read it. */
fun planRepository(plan: Plan = Plan.OPEN, clock: Clock = fixedClock()): PlanRepository = PlanRepository(
    store = MemoryPlanStore(plan, owner = "seller-1"),
    remote = FakePlanRemote(plan),
    auth = FakeAuthGateway(AuthState.SIGNED_IN, userId = "seller-1"),
    clock = clock,
)

/** A store in memory. [failNext] makes the next call throw; [outcome] is how a purchase ends. */
class FakeBilling(
    override val available: Boolean = true,
    var offers: List<ProOffer> = SAMPLE_OFFERS,
    var outcome: PurchaseOutcome = PurchaseOutcome.PAID,
    var hasSubscription: Boolean = false,
) : BillingSource {
    val calls = mutableListOf<String>()
    var failNext: Exception? = null

    private fun call(name: String) {
        calls += name
        failNext?.let {
            failNext = null
            throw it
        }
    }

    override suspend fun start(accountId: String) = call("start:$accountId")

    override suspend fun offers(): List<ProOffer> {
        call("offers")
        return offers
    }

    override suspend fun buy(host: PurchaseHost, offer: ProOffer): PurchaseOutcome {
        call("buy:${offer.period}")
        return outcome
    }

    override suspend fun restore(): Boolean {
        call("restore")
        return hasSubscription
    }

    companion object {
        val SAMPLE_OFFERS = listOf(
            ProOffer(BillingPeriod.MONTHLY, "R$ 14,90", 14_900_000),
            ProOffer(BillingPeriod.YEARLY, "R$ 119,90", 119_900_000, pricePerMonth = "R$ 9,99"),
        )
    }
}
