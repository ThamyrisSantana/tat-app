package br.vendas.app.ui.settings

import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.PlanRepository
import br.vendas.app.data.ReauthenticationNeededException
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.data.export.ExportLabels
import br.vendas.app.di.AppConfig
import br.vendas.app.domain.Money
import br.vendas.app.reminders.ReminderScheduler
import br.vendas.app.reminders.ReminderSettings
import br.vendas.app.reminders.ReminderSettingsRepository
import br.vendas.app.reminders.ReminderStore
import br.vendas.app.testing.FREE_PLAN
import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.FakePlanRemote
import br.vendas.app.testing.FakeSalesRepository
import br.vendas.app.testing.FakeShopRemote
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.MemoryPlanStore
import br.vendas.app.testing.MemoryShopSettingsStore
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import br.vendas.app.testing.fixedClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.zip.ZipFile

/** "Configurações": the shop's name and WhatsApp, the daily reminder, the password and "Exportar meus dados". */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle
class SettingsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @get:Rule
    val temporary = TemporaryFolder()

    private class MemoryReminderStore : ReminderStore {
        var saved = ReminderSettings()

        override fun load() = saved

        override fun save(settings: ReminderSettings) {
            saved = settings
        }

        override var lastShownOn: LocalDate? = null
    }

    private class RecordingScheduler : ReminderScheduler {
        val calls = mutableListOf<String>()

        override fun schedule(hour: Int, replace: Boolean) {
            calls += "schedule@$hour"
        }

        override fun cancel() {
            calls += "cancel"
        }
    }

    private val auth = FakeAuthGateway(AuthState.SIGNED_IN, userId = "seller-1")
    private val remote = FakeShopRemote()
    private val shop = SettingsRepository(
        MemoryShopSettingsStore(ShopSettings("Loja da Ana", "+5521977776666"), owner = "seller-1"),
        remote,
        auth,
    )
    private val scheduler = RecordingScheduler()
    private val reminders = ReminderSettingsRepository(MemoryReminderStore(), scheduler)
    private val sales = FakeSalesRepository()

    private val planRemote = FakePlanRemote()
    private val plans = PlanRepository(MemoryPlanStore(), planRemote, auth, fixedClock())

    private fun viewModel() =
        SettingsViewModel(shop, auth, reminders, sales, plans, AppConfig(isDemo = false, versionName = "0.13.1"), TestTexts)

    @Test
    fun `opening it brings the plan, with today's number of customers`() = runTest {
        plans.refresh()
        planRemote.plan = FREE_PLAN.copy(customerCount = 13)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(13, viewModel.plan.value.customerCount)
    }

    @Test
    fun `opens with the shop's name, its WhatsApp written the Brazilian way, and the app version`() {
        val viewModel = viewModel()

        assertEquals("Loja da Ana", viewModel.name)
        assertEquals("(21) 97777-6666", viewModel.phone)
        assertEquals("0.13.1", viewModel.versionName)
    }

    @Test
    fun `saving a new name and number keeps them on the server`() = runTest {
        val viewModel = viewModel()
        viewModel.name = "Ana Bolsas"
        viewModel.updatePhone("11 98888-7777")

        viewModel.save()
        assertTrue(viewModel.saving)
        advanceUntilIdle()

        assertEquals(ShopSettings("Ana Bolsas", "+5511988887777"), remote.shop)
        assertTrue(viewModel.saved)
        assertFalse(viewModel.saving)
        assertNull(viewModel.error)
    }

    @Test
    fun `an empty name or a wrong number is not saved, and a valid number clears its error`() = runTest {
        val viewModel = viewModel()
        viewModel.name = " "
        viewModel.updatePhone("123")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.shop_name_required), viewModel.error)
        assertEquals(text(R.string.phone_invalid), viewModel.phoneError)
        assertEquals(0, remote.saves)

        viewModel.updatePhone("")
        assertNull(viewModel.phoneError)
    }

    @Test
    fun `without internet the shop is not saved and the error shows`() = runTest {
        val viewModel = viewModel()
        remote.failNext = IOException("no route to host")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(text(R.string.error_offline), viewModel.error)
        assertFalse(viewModel.saved)
        assertFalse(viewModel.saving)
    }

    @Test
    fun `the daily reminder turns on at its hour and the hour moves between 6 and 21`() {
        val viewModel = viewModel()

        viewModel.setReminderEnabled(true)
        viewModel.changeReminderHour(+1)
        repeat(20) { viewModel.changeReminderHour(+1) }

        assertEquals(ReminderSettings(enabled = true, hour = ReminderSettings.LAST_HOUR), viewModel.reminder.value)
        assertEquals("schedule@9", scheduler.calls.first())
        assertEquals("schedule@21", scheduler.calls.last())

        viewModel.setReminderEnabled(false)
        assertEquals("cancel", scheduler.calls.last())
    }

    @Test
    fun `a new password must be long enough and typed the same twice`() = runTest {
        val viewModel = viewModel()
        var closed = false

        viewModel.newPassword = "curta"
        viewModel.confirmPassword = "curta"
        viewModel.changePassword { closed = true }
        assertEquals(text(R.string.password_too_short, AuthGateway.MIN_PASSWORD_LENGTH), viewModel.passwordError)

        viewModel.newPassword = "senha-nova-1"
        viewModel.confirmPassword = "senha-nova-2"
        viewModel.changePassword { closed = true }
        assertEquals(text(R.string.passwords_differ), viewModel.passwordError)

        advanceUntilIdle()
        assertFalse(closed)
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun `changing the password closes the dialog, clears the form and says it changed`() = runTest {
        val viewModel = viewModel()
        var closed = false
        viewModel.newPassword = "senha-nova-1"
        viewModel.confirmPassword = "senha-nova-1"

        viewModel.changePassword { closed = true }
        assertTrue(viewModel.changingPassword)
        advanceUntilIdle()

        assertTrue(closed)
        assertEquals("senha-nova-1", auth.lastPassword)
        assertEquals(text(R.string.password_changed), viewModel.passwordNotice)
        assertEquals("", viewModel.newPassword)
        assertEquals("", viewModel.confirmPassword)
        assertFalse(viewModel.changingPassword)
    }

    @Test
    fun `an account that only signs in with Google creates a password, and the row then says change`() = runTest {
        auth.hasPassword = false
        val viewModel = viewModel()
        assertFalse(viewModel.hasPassword)
        viewModel.newPassword = "senha-nova-1"
        viewModel.confirmPassword = "senha-nova-1"

        viewModel.changePassword {}
        advanceUntilIdle()

        assertEquals(text(R.string.password_created), viewModel.passwordNotice)
        assertTrue(viewModel.hasPassword)
    }

    @Test
    fun `when the server asks for a recent sign-in the dialog stays open with that message`() = runTest {
        val viewModel = viewModel()
        var closed = false
        viewModel.newPassword = "senha-nova-1"
        viewModel.confirmPassword = "senha-nova-1"
        auth.failNext = ReauthenticationNeededException()

        viewModel.changePassword { closed = true }
        advanceUntilIdle()

        assertFalse(closed)
        assertEquals(text(R.string.error_reauthentication), viewModel.passwordError)
        assertEquals("senha-nova-1", viewModel.newPassword)
        assertNull(viewModel.passwordNotice)
    }

    @Test
    fun `export writes every kind of record in one zip and leaves only the newest file in the folder`() = runTest {
        sales.givenProduct("Bolsa", Money(8990))
        sales.givenCustomer("Ana")
        val folder = temporary.newFolder("export")
        val old = File(folder, "tat-old.zip").apply { writeText("old") }
        val viewModel = viewModel()
        val ready = CompletableDeferred<File>()

        viewModel.export(folder, "tat.zip", labels) { ready.complete(it) }
        assertTrue(viewModel.exporting)
        val file = ready.await()

        assertFalse(old.exists())
        assertEquals(listOf(file), folder.listFiles()!!.toList())
        ZipFile(file).use { zip -> assertEquals(labels.fileNames, zip.entries().toList().map { it.name }) }
        advanceUntilIdle()
        assertFalse(viewModel.exporting)
        assertNull(viewModel.exportError)
    }

    @Test
    fun `an export that fails shows the error and hands over no file`() = runTest {
        sales.failNext = IOException("disk")
        val viewModel = viewModel()
        var handed: File? = null

        viewModel.export(temporary.newFolder("export"), "tat.zip", labels) { handed = it }
        advanceUntilIdle()

        assertNull(handed)
        assertEquals(text(R.string.error_offline), viewModel.exportError)
        assertFalse(viewModel.exporting)
    }

    private val labels = ExportLabels(
        fileNames = listOf("clientes.csv", "produtos.csv", "vendas.csv", "itens.csv", "parcelas.csv", "pagamentos.csv"),
        customerColumns = listOf("ID", "Nome", "WhatsApp", "Observações", "Situação"),
        productColumns = listOf("ID", "Nome", "Preço", "Ativo"),
        saleColumns = listOf("ID", "ID cliente", "Cliente", "Data", "Forma", "Parcelas", "Produtos", "Juros", "Total", "Cancelada em", "Observações"),
        itemColumns = listOf("ID venda", "ID produto", "Produto", "Quantidade", "Preço", "Subtotal"),
        installmentColumns = listOf("ID venda", "Parcela", "Vencimento", "Valor", "Pago", "Falta", "Paga em"),
        paymentColumns = listOf("ID", "ID cliente", "Cliente", "Data", "Valor", "Observações"),
        yes = "Sim",
        no = "Não",
        customerStatus = listOf("Ativo", "Removido", "Anônimo"),
        paymentTypes = listOf("À vista", "Parcelado"),
        separator = ';',
        decimalMark = ',',
    )
}
