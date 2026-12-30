package br.vendas.app.ui.plan

import br.vendas.app.billing.BillingException
import br.vendas.app.billing.BillingPeriod
import br.vendas.app.billing.BillingProblem
import br.vendas.app.billing.PurchaseHost
import br.vendas.app.billing.PurchaseOutcome
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthState
import br.vendas.app.data.PlanRepository
import br.vendas.app.domain.Plan
import br.vendas.app.domain.PlanSource
import br.vendas.app.domain.Subscription
import br.vendas.app.domain.SubscriptionStatus
import br.vendas.app.testing.FREE_PLAN
import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.FakeBilling
import br.vendas.app.testing.FakePlanRemote
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.MemoryPlanStore
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Duration

/** The TAT Pro screen: the prices, and that only the server's answer makes an account Pro. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class ProViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val clock = fixedClock()
    private val auth = FakeAuthGateway(AuthState.SIGNED_IN, userId = "seller-1")
    private val remote = FakePlanRemote(FREE_PLAN)
    private val billing = FakeBilling()
    private val host = PurchaseHost { error("The fake store opens no window") }

    private val subscribed: Plan = (clock.instant() + Duration.ofDays(30)).let { end ->
        FREE_PLAN.copy(
            pro = true,
            source = PlanSource.PLAY,
            expiresAt = end,
            subscription = Subscription(PlanSource.PLAY, SubscriptionStatus.ACTIVE, end),
        )
    }

    private fun viewModel(store: FakeBilling = billing) =
        ProViewModel(PlanRepository(MemoryPlanStore(), remote, auth, clock), store, auth, TestTexts)

    @Test
    fun `opens with the plan and the prices, the yearly one chosen`() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.loadingOffers)
        advanceUntilIdle()

        assertEquals(FREE_PLAN, viewModel.plan.value)
        assertEquals(listOf("start:seller-1", "offers"), billing.calls)
        assertEquals(BillingPeriod.YEARLY, viewModel.selected?.period)
        assertFalse(viewModel.loadingOffers)
        assertNull(viewModel.offersError)
    }

    @Test
    fun `a build without a store asks it nothing`() = runTest {
        val store = FakeBilling(available = false)
        val viewModel = viewModel(store)
        advanceUntilIdle()

        assertFalse(viewModel.canSell)
        assertFalse(viewModel.loadingOffers)
        assertTrue(store.calls.isEmpty())
    }

    @Test
    fun `prices that did not load can be asked for again`() = runTest {
        billing.failNext = BillingException(BillingProblem.OFFLINE)
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(text(R.string.error_offline), viewModel.offersError)
        assertNull(viewModel.selected)

        viewModel.loadOffers()
        advanceUntilIdle()

        assertNull(viewModel.offersError)
        assertEquals(2, viewModel.offers.size)
    }

    @Test
    fun `a store with nothing to sell says so`() = runTest {
        billing.offers = emptyList()
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(text(R.string.pro_error_store), viewModel.offersError)
    }

    @Test
    fun `a purchase waits for the server before saying it is done`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.choose(BillingPeriod.MONTHLY)
        // The store reaches the server only at the third question.
        val first = remote.loads
        remote.onLoad = { if (remote.loads == first + 3) remote.plan = subscribed }

        viewModel.buy(host)
        assertEquals(ProViewModel.Action.BUYING, viewModel.action)
        advanceUntilIdle()

        assertTrue("buy:MONTHLY" in billing.calls)
        assertEquals(first + 3, remote.loads)
        assertEquals(subscribed, viewModel.plan.value)
        assertEquals(text(R.string.pro_done), viewModel.notice)
        assertNull(viewModel.action)
    }

    @Test
    fun `when the server takes long the screen says Pro is on its way`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.buy(host)
        advanceUntilIdle()

        assertFalse(viewModel.plan.value.pro)
        assertEquals(text(R.string.pro_waiting), viewModel.notice)
        assertNull(viewModel.error)
        assertNull(viewModel.action)
    }

    @Test
    fun `a payment still to be confirmed is told apart, and giving up says nothing`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        billing.outcome = PurchaseOutcome.WAITING_FOR_PAYMENT
        viewModel.buy(host)
        advanceUntilIdle()
        assertEquals(text(R.string.pro_waiting_payment), viewModel.notice)

        billing.outcome = PurchaseOutcome.CANCELED
        viewModel.buy(host)
        advanceUntilIdle()
        assertNull(viewModel.notice)
        assertNull(viewModel.error)
    }

    @Test
    fun `each store problem has its own message`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        mapOf(
            BillingProblem.OFFLINE to R.string.error_offline,
            BillingProblem.OTHER_ACCOUNT to R.string.pro_error_other_account,
            BillingProblem.NOT_ALLOWED to R.string.pro_error_not_allowed,
            BillingProblem.STORE to R.string.pro_error_store,
        ).forEach { (problem, message) ->
            billing.failNext = BillingException(problem)
            viewModel.buy(host)
            advanceUntilIdle()
            assertEquals(text(message), viewModel.error)
            assertNull(viewModel.action)
        }
    }

    @Test
    fun `a second tap while buying does not buy twice`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.buy(host)
        viewModel.buy(host)
        advanceUntilIdle()

        assertEquals(1, billing.calls.count { it.startsWith("buy") })
    }

    @Test
    fun `restoring finds a subscription or says there is none`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.restore()
        advanceUntilIdle()
        assertEquals(text(R.string.pro_restore_none), viewModel.error)

        billing.hasSubscription = true
        remote.plan = subscribed
        viewModel.restore()
        advanceUntilIdle()
        assertNull(viewModel.error)
        assertEquals(text(R.string.pro_done), viewModel.notice)
    }
}
