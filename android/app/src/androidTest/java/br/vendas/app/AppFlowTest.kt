package br.vendas.app

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.platform.app.InstrumentationRegistry
import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.Money
import br.vendas.app.domain.SHOP_CLOCK
import br.vendas.app.domain.today
import br.vendas.app.reminders.ReminderInbox
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

/**
 * End-to-end flows on the real screens with the sample data (see SampleDataModule in TestDataModule.kt):
 * Ana Lima owes R$ 85,00 in 2 installments of R$ 42,50, the first one overdue;
 * Pedro Alves is late too; Maria Silva is up to date.
 */
@HiltAndroidTest
class AppFlowTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var inbox: ReminderInbox

    /** Every click and text input also checks the whole screen for accessibility problems. */
    @Before
    fun enableAccessibilityChecks() {
        hilt.inject()
        compose.enableTatAccessibilityChecks()
    }

    @Test
    fun everyMainScreenPassesTheAccessibilityChecks() {
        waitForText("Parcelas atrasadas")
        compose.onRoot().tryPerformAccessibilityChecks()
        for ((tab, text) in listOf("Clientes" to "Ana Lima", "Relatórios" to "Recebido", "Catálogo" to "Camiseta")) {
            compose.onNodeWithContentDescription(tab).performClick()
            waitForText(text)
            compose.onRoot().tryPerformAccessibilityChecks()
        }
        openCustomer("Ana Lima")
        compose.onRoot().tryPerformAccessibilityChecks()
        compose.onNodeWithText("Nova compra").performClick()
        waitForText("Adicionar item")
        compose.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun dashboardListsLateInstallments() {
        waitForText("Parcelas atrasadas")
        compose.onAllNodesWithText("Pedro Alves")[0].assertIsDisplayed()
        compose.onAllNodesWithText("Ana Lima")[0].assertIsDisplayed()
    }

    @Test
    fun lateListTitleOpensOnlyLateCustomers() {
        waitForText("Parcelas atrasadas")
        compose.onNodeWithText("Parcelas atrasadas").performClick()

        waitForText("Pedro Alves")
        compose.onNodeWithText("Ana Lima").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Maria Silva").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun partialPaymentCoversOneInstallmentAndPartOfTheNext() {
        openCustomer("Ana Lima")
        compose.onNodeWithText("Registrar pagamento").performClick()
        compose.onNodeWithText("Valor recebido").performTextClearance()
        compose.onNodeWithText("Valor recebido").performTextInput("50")

        waitForText("Quita a parcela")
        compose.onNodeWithText("Faltarão R$ 35,00").assertIsDisplayed()
        compose.onNodeWithText("Registrar R$ 50,00").performScrollTo().performClick()

        // The balance tile shows exactly what is left: 85,00 - 50,00.
        waitForText("R$ 35,00", exact = true)
        assertTrue(compose.onAllNodesWithText("Em atraso há", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun paymentCanBeUndoneFromTheMessage() {
        openCustomer("Ana Lima")
        compose.onNodeWithText("Registrar pagamento").performClick()
        compose.onNodeWithText("Valor recebido").performTextClearance()
        compose.onNodeWithText("Valor recebido").performTextInput("50")
        compose.onNodeWithText("Registrar R$ 50,00").performScrollTo().performClick()

        waitForText("Pagamento de R$ 50,00 registrado.")
        waitForText("R$ 35,00", exact = true)
        compose.onNodeWithText("Desfazer").performClick()

        // Undo removes the payment: the balance is the full R$ 85,00 again.
        waitForText("Pagamento desfeito.")
        waitForText("R$ 85,00", exact = true)
        waitUntilGone("R$ 35,00")
    }

    @Test
    fun saleWithoutPaymentsCanBeEdited() {
        openAnasSale()
        scrollList().performScrollToNode(hasText("Editar compra"))
        compose.onNodeWithText("Editar compra").performClick()

        // The edit screen opens with the sale's items; add one more product.
        waitForText("Salvar alterações")
        compose.onNodeWithText("Adicionar item").performClick()
        compose.onNodeWithText("Camiseta").performClick()
        compose.onNodeWithText("Salvar alterações").performClick()

        // Back on the sale: R$ 85,00 + R$ 60,00 of the new item.
        waitForText("Compra atualizada.")
        waitForText("Compra", exact = true)
        waitForText("R$ 145,00", exact = true)
    }

    @Test
    fun saleWithoutPaymentsCanBeDeleted() {
        openAnasSale()
        scrollList().performScrollToNode(hasText("Apagar venda"))
        compose.onNodeWithText("Apagar venda").performClick()
        waitForText("Apagar esta venda?")
        compose.onNodeWithText("Apagar para sempre").performClick()

        // The sale page closes and the sale is gone from Ana's page, with what she owed.
        waitForText("Venda apagada.")
        waitForText("Total devido")
        waitUntilGone("2x Caneca + 1 item")
        waitForText("R$ 0,00", exact = true)
    }

    @Test
    fun receiptListsItemsAndInstallmentValue() {
        openCustomer("Ana Lima")
        compose.onNodeWithText("Compras", substring = true).performClick()
        scrollList().performScrollToNode(hasText("2x Caneca + 1 item"))
        compose.onNodeWithText("2x Caneca + 1 item").performClick()
        compose.onNodeWithText("Comprovante").performClick()

        waitForText("Comprovante de compra")
        compose.onNodeWithText("PAGAMENTO · A PRAZO EM 2X").assertIsDisplayed()
        compose.onNodeWithText("Este comprovante não é documento fiscal.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun newCustomerWithAnExistingNumberIsRejected() {
        openNewCustomerForm()
        compose.onNodeWithText("Nome *").performTextInput("Carla Dias")
        compose.onNodeWithText("WhatsApp com DDD *").performTextInput("(21) 97777-6666")
        // With the keyboard open, the button sits below the visible part of the form.
        compose.onNodeWithText("Salvar cliente").performScrollTo().performClick()

        waitForText("Este número de WhatsApp já está no cadastro de Ana Lima.")
    }

    @Test
    fun newCustomerOpensTheirPage() {
        openNewCustomerForm()
        compose.onNodeWithText("Nome *").performTextInput("Carla Dias")
        compose.onNodeWithText("WhatsApp com DDD *").performTextInput("31 91234-5678")
        // With the keyboard open, the button sits below the visible part of the form.
        compose.onNodeWithText("Salvar cliente").performScrollTo().performClick()

        waitForText("WhatsApp (31) 91234-5678")
    }

    @Test
    fun purchaseInInstallmentsShowsThePlanAndUpdatesTheBalance() {
        openCustomer("Ana Lima")
        compose.onNodeWithText("Nova compra").performClick()
        compose.onNodeWithText("Adicionar item").performClick()
        compose.onNodeWithText("Camiseta").performClick()
        compose.onNodeWithText("A prazo").performClick()
        compose.onNodeWithContentDescription("Mais parcelas").performClick()

        compose.onNodeWithText("3x").assertIsDisplayed()
        // The summary, then one chip per installment ("1ª · 04/01 · R$ 20,00").
        compose.onNodeWithText("3x de R$ 20,00").assertIsDisplayed()
        val chips = hasText("ª · ", substring = true) and hasText("R$ 20,00", substring = true)
        assertEquals(3, compose.onAllNodes(chips).fetchSemanticsNodes().size)

        compose.onNodeWithText("Salvar venda").performClick()
        waitForText("R$ 145,00", exact = true)
    }

    @Test
    fun newSaleFromHomePicksTheCustomerAndCanBeUndone() {
        waitForDescription("Nova venda")
        compose.onNodeWithContentDescription("Nova venda").performClick()
        waitForText("Quem está comprando?")
        compose.onNodeWithText("Nome ou número").performTextInput("maria")
        compose.onNodeWithText("Maria Silva").performClick()

        compose.onNodeWithText("Adicionar item").performClick()
        compose.onNodeWithText("Camiseta").performClick()
        compose.onNodeWithText("Salvar venda").performClick()

        waitForText("Venda de R$ 60,00 registrada.")
        compose.onNodeWithText("Desfazer").performClick()
        waitForText("Venda cancelada.")
    }

    @Test
    fun newSaleCanRegisterTheCustomer() {
        waitForDescription("Nova venda")
        compose.onNodeWithContentDescription("Nova venda").performClick()
        waitForText("Quem está comprando?")
        compose.onNodeWithText("Nome ou número").performTextInput("carla dias")
        compose.onNodeWithText("Cadastrar \"Carla Dias\"").performClick()

        compose.onNodeWithText("WhatsApp com DDD").performTextInput("31 91234-5678")
        compose.onNodeWithText("Salvar e escolher").performClick()

        // The new customer is picked: the customer panel shows the name, and tapping it changes the customer.
        waitForText("Carla Dias")
        compose.onNodeWithText("Carla Dias").assertIsDisplayed()
    }

    @Test
    fun productMissingFromThePickerCanBeCreatedAndAdded() {
        openCustomer("Ana Lima")
        compose.onNodeWithText("Nova compra").performClick()
        compose.onNodeWithText("Adicionar item").performClick()
        compose.onNodeWithText("Buscar no catálogo").performTextInput("blusa")
        compose.onNodeWithText("Nenhum item encontrado.").assertIsDisplayed()

        compose.onNodeWithText("Cadastrar \"Blusa\"").performClick()
        compose.onNodeWithText("Preço").performTextInput("49,90")
        compose.onNodeWithText("Salvar e adicionar").performClick()

        waitForText("R$ 49,90 cada · R$ 49,90")
    }

    @Test
    fun reportsShowSalesAndTopProducts() {
        compose.onNodeWithContentDescription("Relatórios").performClick()
        waitForText("Vendido no mês")
        scrollList().performScrollToNode(hasText("Mais vendidos"))
        compose.onNodeWithText("Mais vendidos").assertIsDisplayed()
    }

    @Test
    fun reportsShowTheYearAndOpenItsBestMonth() {
        compose.onNodeWithContentDescription("Relatórios").performClick()
        waitForText("Vendido no mês")
        compose.onNodeWithText("Ano").performClick()
        waitForText("Vendido no ano")
        scrollList().performScrollToNode(hasText("Melhor mês"))
        compose.onNodeWithText("Melhor mês").performClick()
        waitForText("Vendido no mês")
    }

    @Test
    fun reportsOpenReceivables() {
        compose.onNodeWithContentDescription("Relatórios").performClick()
        waitForText("Parcelas em aberto, mês a mês")
        compose.onNodeWithText("Parcelas em aberto, mês a mês").performClick()
        waitForText("Previsão de recebimento")
    }

    @Test
    fun receivablesShowTotalsByMonth() {
        waitForText("Vencem nos próximos 7 dias")
        compose.onNodeWithText("Vencem nos próximos 7 dias").performClick()
        waitForText("Previsão de recebimento")
        compose.onNodeWithText("Total a receber").assertIsDisplayed()
    }

    @Test
    fun dailyReminderTurnsOnAndChangesItsHour() {
        // Android 13+ asks for the notification permission; the system dialog is outside the app.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(compose.activity.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        waitForText("Parcelas atrasadas")
        compose.onNodeWithContentDescription("Ajustes").performClick()
        waitForText("Lembrete diário às 9h")
        // The way to the phone's own notification settings for TAT is always there.
        compose.onNodeWithText("Notificações do TAT no celular").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lembrete diário às 9h").performScrollTo().performClick()

        waitForText("09:00")
        compose.onNodeWithContentDescription("Mais tarde").performScrollTo().performClick()
        waitForText("10:00")
        compose.onNodeWithText("Lembrete diário às 10h").assertIsDisplayed()

        compose.onNodeWithText("Lembrete diário às 10h").performScrollTo().performClick()
        waitUntilGone("10:00")
    }

    @Test
    fun noticesOpenFromTheBellOnHome() {
        inbox.clear()
        waitForText("Parcelas atrasadas")
        compose.onNodeWithContentDescription("Avisos").performClick()
        waitForText("Nenhum aviso por aqui")
        screenshot("avisos-vazio")
        compose.onNodeWithContentDescription("Voltar").performClick()
        waitForText("Parcelas atrasadas")
    }

    @Test
    fun anUnreadReminderShowsOnTheBellAndIsReadInNotices() {
        val day = SHOP_CLOCK.today()
        inbox.clear()
        inbox.add(day.minusDays(2), DailyReminder(2, Money(12000), 0, Money.ZERO))
        inbox.markAllRead()
        inbox.add(day.minusDays(1), DailyReminder(0, Money.ZERO, 1, Money(4250)))
        inbox.markAllRead()
        inbox.add(day, DailyReminder(1, Money(6666), 2, Money(8500)))
        try {
            waitForContentDescription("Avisos, 1 não lido")
            screenshot("inicio-sino-com-aviso")
            compose.onNodeWithContentDescription("Avisos, 1 não lido").performClick()
            waitForText("Hoje")
            compose.onNodeWithText("Novo").assertIsDisplayed()
            compose.onNodeWithText("Ontem").assertIsDisplayed()
            screenshot("avisos")
            assertTrue(inbox.entries.value.all { it.read })
            compose.onNodeWithContentDescription("Voltar").performClick()
            waitForContentDescription("Avisos")
            screenshot("inicio-sino-lido")
        } finally {
            inbox.clear()
        }
    }

    private fun openCustomer(name: String) {
        compose.onNodeWithContentDescription("Clientes").performClick()
        waitForText(name)
        compose.onNodeWithText(name).performClick()
        waitForText("Total devido")
    }

    /** Ana's only sale (R$ 85,00 in 2x, nothing paid yet), from her "Compras" tab. */
    private fun openAnasSale() {
        openCustomer("Ana Lima")
        compose.onNodeWithText("Compras", substring = true).performClick()
        scrollList().performScrollToNode(hasText("2x Caneca + 1 item"))
        compose.onNodeWithText("2x Caneca + 1 item").performClick()
        waitForText("Compra", exact = true)
    }

    private fun openNewCustomerForm() {
        compose.onNodeWithContentDescription("Clientes").performClick()
        waitForText("Cadastrar cliente")
        compose.onNodeWithText("Cadastrar cliente").performClick()
        waitForText("As iniciais aparecem na lista de clientes")
    }

    /** Where the app's coroutine threads are, to tell a screen that never loads from one that is slow. */
    private fun busyThreads(): String = Thread.getAllStackTraces()
        .filterKeys { it.name.startsWith("DefaultDispatcher") || it.name == "main" }
        .entries.joinToString("\n") { (thread, stack) ->
            "${thread.name} ${thread.state}: " + stack.take(8).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        }

    private fun scrollList(): SemanticsNodeInteraction = compose.onAllNodes(hasScrollAction())[0]

    private fun waitUntilGone(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun waitForContentDescription(description: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Saves what the screen shows as a PNG in the folder Gradle copies back from the emulator
     * (build/outputs/connected_android_test_additional_output), uploaded by CI with the test reports.
     */
    private fun screenshot(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File) ?: return
        folder.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitForDescription(description: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String, exact: Boolean = false) {
        try {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasText(text, substring = !exact)).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            // CI only shows the failure text, so put what the screen shows into it.
            val screen = compose.onAllNodes(isRoot()).printToString(maxDepth = Int.MAX_VALUE)
            throw AssertionError("\"$text\" never appeared. Busy threads:\n${busyThreads()}\nThe screen shows:\n$screen", e)
        }
    }
}
