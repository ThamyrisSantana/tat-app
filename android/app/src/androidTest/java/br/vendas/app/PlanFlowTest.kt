package br.vendas.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.platform.app.InstrumentationRegistry
import br.vendas.app.billing.BillingPeriod
import br.vendas.app.billing.BillingSource
import br.vendas.app.billing.ProOffer
import br.vendas.app.billing.PurchaseHost
import br.vendas.app.billing.PurchaseOutcome
import br.vendas.app.data.PlanRemote
import br.vendas.app.di.BillingModule
import br.vendas.app.domain.Plan
import br.vendas.app.domain.PlanSource
import br.vendas.app.domain.Subscription
import br.vendas.app.domain.SubscriptionStatus
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.Duration
import java.time.Instant

/** The free plan with Pro switched on, and a store that sells: what is locked, and the way to TAT Pro. */
@HiltAndroidTest
@UninstallModules(OpenPlanModule::class, BillingModule::class)
class PlanFlowTest {

    /** The plan on the "server"; a purchase in [Store] changes it, as the store's notice does. */
    private class Server(@Volatile var plan: Plan) : PlanRemote {
        override suspend fun load(): Plan = plan
    }

    private class Store(private val server: Server) : BillingSource {
        override val available = true

        override suspend fun start(accountId: String) = Unit

        override suspend fun offers() = listOf(
            ProOffer(BillingPeriod.MONTHLY, "R$ 14,90", 14_900_000),
            ProOffer(BillingPeriod.YEARLY, "R$ 119,90", 119_900_000, pricePerMonth = "R$ 9,99"),
        )

        override suspend fun buy(host: PurchaseHost, offer: ProOffer): PurchaseOutcome {
            val end = Instant.now() + Duration.ofDays(365)
            server.plan = Plan(
                proEnabled = true,
                pro = true,
                source = PlanSource.PLAY,
                expiresAt = end,
                subscription = Subscription(PlanSource.PLAY, SubscriptionStatus.ACTIVE, end),
            )
            return PurchaseOutcome.PAID
        }

        override suspend fun restore() = false
    }

    private val server = Server(Plan(proEnabled = true, pro = false, customerLimit = 30, customerCount = 12))

    @BindValue @JvmField
    val planRemote: PlanRemote = server

    @BindValue @JvmField
    val billing: BillingSource = Store(server)

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    /** Every click also checks the whole screen for accessibility problems. */
    @Before
    fun enableAccessibilityChecks() {
        compose.enableAccessibilityChecks()
    }

    @Test
    fun theYearReportIsLockedUntilTheSubscriptionIsBought() {
        waitForText("Parcelas atrasadas")
        compose.onNodeWithContentDescription("Relatórios").performClick()
        waitForText("Recebido")
        compose.onNodeWithText("Ano").performClick()
        waitForText("O ano inteiro")
        screenshot("pro-relatorio-bloqueado")
        compose.onNodeWithText("Ver o TAT Pro").performClick()

        waitForText("R$ 119,90 por ano")
        waitForText("Clientes: 12 de 30")
        compose.onRoot().tryPerformAccessibilityChecks()
        screenshot("pro-tela")
        compose.onNodeWithText("Assinar o TAT Pro").performScrollTo().performClick()

        waitForText("Pronto! O TAT Pro está ativo.")
        waitForText("Gerenciar na Google Play")
        screenshot("pro-assinado")
    }

    @Test
    fun settingsShowThePlan() {
        waitForText("Parcelas atrasadas")
        compose.onNodeWithContentDescription("Ajustes").performClick()
        waitForText("Clientes: 12 de 30")
        compose.onNodeWithText("Plano grátis").performScrollTo().performClick()

        waitForText("O que o Pro tem a mais")
    }

    /** Saved beside the test reports CI uploads, as in AppFlowTest. */
    private fun screenshot(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File) ?: return
        folder.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitForText(text: String) {
        try {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            val screen = compose.onAllNodes(isRoot()).printToString(maxDepth = Int.MAX_VALUE)
            throw AssertionError("'$text' never appeared. The screen shows:\n$screen", e)
        }
    }
}
