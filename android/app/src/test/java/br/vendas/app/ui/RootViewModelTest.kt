package br.vendas.app.ui

import app.cash.turbine.test
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthState
import br.vendas.app.data.PlanRepository
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.ShopStatus
import br.vendas.app.di.AppConfig
import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.Money
import br.vendas.app.domain.Plan
import br.vendas.app.reminders.ReminderEntry
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.reminders.ReminderInboxStore
import br.vendas.app.reminders.ReminderScheduler
import br.vendas.app.reminders.ReminderSettings
import br.vendas.app.reminders.ReminderSettingsRepository
import br.vendas.app.reminders.ReminderStore
import br.vendas.app.testing.FREE_PLAN
import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.FakeBilling
import br.vendas.app.testing.FakePlanRemote
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.FakeShopRemote
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.MemoryPlanStore
import br.vendas.app.testing.MemoryShopSettingsStore
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import br.vendas.app.ui.common.UserMessages
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

/** What the whole app shares: sign-in, the "Desfazer" messages, writes the server refused, sign-out and account deletion. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class RootViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private class MemoryReminderStore(var saved: ReminderSettings) : ReminderStore {
        override fun load() = saved

        override fun save(settings: ReminderSettings) {
            saved = settings
        }

        override var lastShownOn: LocalDate? = null
    }

    private class RecordingScheduler : ReminderScheduler {
        val calls = mutableListOf<String>()

        override fun schedule(hour: Int, replace: Boolean) {
            calls += if (replace) "replace@$hour" else "keep@$hour"
        }

        override fun cancel() {
            calls += "cancel"
        }
    }

    private class MemoryInboxStore : ReminderInboxStore {
        var saved: List<ReminderEntry> = emptyList()

        override fun load() = saved

        override fun save(entries: List<ReminderEntry>) {
            saved = entries
        }
    }

    private val ana = ShopSettings("Loja da Ana", "+5521977776666")
    private val auth = FakeAuthGateway(AuthState.SIGNED_OUT)
    private val remote = FakeShopRemote(ana)
    private val shopStore = MemoryShopSettingsStore()
    private val shop = SettingsRepository(shopStore, remote, auth)
    private val scheduler = RecordingScheduler()
    private val reminders = ReminderSettingsRepository(MemoryReminderStore(ReminderSettings(enabled = true, hour = 8)), scheduler)
    private val inbox = ReminderInbox(MemoryInboxStore())
    private val sales = FakeSalesRepository()
    private val userMessages = UserMessages()
    private val planRemote = FakePlanRemote()
    private val planStore = MemoryPlanStore()
    private val plans = PlanRepository(planStore, planRemote, auth, fixedClock())
    private val billing = FakeBilling()

    private fun viewModel(repository: SalesRepository = sales) =
        RootViewModel(auth, repository, userMessages, shop, reminders, inbox, plans, billing, AppConfig(isDemo = false), TestTexts)

    private suspend fun signIn() {
        auth.signIn("ana@email.com", "senha-boa-1")
        auth.calls.clear()
    }

    @Test
    fun `signing in brings the shop from the server and puts the daily reminder back`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(ShopStatus.LOADING, viewModel.shopStatus.value)
        assertTrue(scheduler.calls.isEmpty())

        signIn()
        advanceUntilIdle()

        assertEquals(ShopStatus.READY, viewModel.shopStatus.value)
        assertEquals(ana, shop.settings.value)
        assertEquals(listOf("keep@8"), scheduler.calls)
    }

    @Test
    fun `signing in brings the plan and opens the store for this account`() = runTest {
        planRemote.plan = FREE_PLAN
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()

        assertEquals(FREE_PLAN, viewModel.plan.value)
        assertEquals(listOf("start:seller-1"), billing.calls)
    }

    @Test
    fun `while Pro is switched off the store is never opened`() = runTest {
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()

        assertEquals(1, planRemote.loads)
        assertEquals(Plan.OPEN, viewModel.plan.value)
        assertTrue(billing.calls.isEmpty())
    }

    @Test
    fun `a build that cannot sell does not open the store`() = runTest {
        planRemote.plan = FREE_PLAN
        val noStore = FakeBilling(available = false)
        RootViewModel(auth, sales, userMessages, shop, reminders, inbox, plans, noStore, AppConfig(isDemo = false), TestTexts)
        signIn()
        advanceUntilIdle()

        assertTrue(noStore.calls.isEmpty())
    }

    @Test
    fun `coming back to the app does not ask for a plan that is still fresh`() = runTest {
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()

        viewModel.refreshPlan()
        advanceUntilIdle()

        assertEquals(1, planRemote.loads)
    }

    @Test
    fun `a refused write that cannot be dropped without internet says so`() = runTest {
        val offline = object : SalesRepository by sales {
            override suspend fun discardPendingWrite(id: String): Unit = throw IOException("no route to host")
        }
        val viewModel = viewModel(offline)

        viewModel.messages.test {
            viewModel.discardPendingWrite("write-1")

            assertEquals(text(R.string.error_offline), awaitItem().text)
        }
    }

    @Test
    fun `signing out stops the reminder and leaves nothing of the shop on the phone`() = runTest {
        planRemote.plan = FREE_PLAN
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()
        sales.givenCustomer("Bia")
        inbox.add(TEST_DAY, DailyReminder(1, Money(5000), 0, Money.ZERO))

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals(AuthState.SIGNED_OUT, viewModel.authState.value)
        assertEquals("cancel", scheduler.calls.last())
        assertTrue(inbox.entries.value.isEmpty())
        assertTrue("clearLocalData" in sales.calls)
        assertTrue(sales.data.customers.isEmpty())
        assertEquals(ShopSettings(), shop.settings.value)
        assertNull(shopStore.owner)
        assertNull(planStore.saved)
        assertEquals(Plan.OPEN, viewModel.plan.value)
    }

    @Test
    fun `deleting the account clears the phone the same way`() = runTest {
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()
        var error: String? = null

        viewModel.deleteAccount { error = it }
        advanceUntilIdle()

        assertNull(error)
        assertEquals(listOf("deleteAccount"), auth.calls)
        assertEquals(AuthState.SIGNED_OUT, viewModel.authState.value)
        assertEquals("cancel", scheduler.calls.last())
        assertTrue("clearLocalData" in sales.calls)
        assertEquals(ShopSettings(), shop.settings.value)
    }

    @Test
    fun `an account that could not be deleted keeps everything and says why`() = runTest {
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()
        auth.failNext = IOException("no route to host")
        var error: String? = null

        viewModel.deleteAccount { error = it }
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), error)
        assertEquals(AuthState.SIGNED_IN, viewModel.authState.value)
        assertTrue("clearLocalData" !in sales.calls)
        assertEquals(ana, shop.settings.value)
    }

    private companion object {
        val TEST_DAY: LocalDate = LocalDate.of(2026, 12, 8)
    }
}
