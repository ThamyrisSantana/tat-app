package br.vendas.app

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import br.vendas.app.data.PendingWriteInfo
import br.vendas.app.data.Refusal
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.SyncStatus
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.di.AppConfig
import br.vendas.app.domain.Money
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * What the seller sees without internet. The app runs as if connected to Supabase (not demo mode,
 * whose banner would hide the offline one), on the sample data, with a sync status the test controls.
 */
@HiltAndroidTest
@UninstallModules(SampleDataModule::class)
class OfflineFlowTest {

    /** The sample data, reporting whatever connection state and queue of unsent writes the test sets. */
    private class ControlledSyncRepository(
        val status: MutableStateFlow<SyncStatus>,
        val pending: MutableStateFlow<List<PendingWriteInfo>>,
        sample: DemoRepository = DemoRepository(),
    ) : SalesRepository by sample {
        override val syncStatus: StateFlow<SyncStatus> = status
        override val pendingWrites: StateFlow<List<PendingWriteInfo>> = pending

        override suspend fun discardPendingWrite(id: String) {
            pending.value = pending.value.filterNot { it.id == id }
        }
    }

    private val status = MutableStateFlow(SyncStatus(offline = true, lastSyncedAt = Instant.now().minusSeconds(3_600)))

    private val pending = MutableStateFlow<List<PendingWriteInfo>>(emptyList())

    @BindValue @JvmField
    val config = AppConfig(isDemo = false)

    @BindValue @JvmField
    val repository: SalesRepository = ControlledSyncRepository(status, pending)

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
    fun offlineBannerSaysWhenTheSavedDataIsFrom() {
        waitForText("Sem internet. Mostrando dados salvos em")
        // The saved copy is still on screen.
        compose.onAllNodesWithText("Ana Lima")[0].assertExists()
    }

    @Test
    fun offlineWithoutSavedCopyShowsTheShortBanner() {
        status.value = SyncStatus(offline = true, lastSyncedAt = null)
        waitForText("Sem internet.", exact = true)
    }

    @Test
    fun bannerGoesAwayWhenTheConnectionComesBack() {
        waitForText("Sem internet.")
        status.value = SyncStatus(offline = false, lastSyncedAt = Instant.now())
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Sem internet", substring = true)).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun customersStayAvailableOffline() {
        waitForText("Sem internet.")
        compose.onNodeWithContentDescription("Clientes").performClick()
        waitForText("Maria Silva")
        compose.onNodeWithText("Ana Lima").performClick()
        waitForText("Total devido")
        assertTrue(compose.onAllNodes(hasText("Sem internet", substring = true)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun unsentWritesAreCounted() {
        val waiting = PendingWriteInfo("1", isPayment = true, customerName = "Ana Lima", amount = Money(3000), refusal = null)
        pending.value = listOf(waiting, waiting.copy(id = "2", isPayment = false))
        waitForText("2 registros aguardando internet")
    }

    @Test
    fun aRefusedWriteIsExplainedAndCanBeDiscarded() {
        val waiting = PendingWriteInfo("2", isPayment = false, customerName = "Ana Lima", amount = Money(6000), refusal = null)
        pending.value = listOf(
            PendingWriteInfo("1", isPayment = true, customerName = "Ana Lima", amount = Money(3000), refusal = Refusal.PAYMENT_EXCEEDS_OPEN_AMOUNT),
            waiting,
        )
        waitForText("Um registro não foi aceito")
        compose.onNodeWithText("Um registro não foi aceito. Toque para ver.").performClick()
        waitForText("30,00 de Ana Lima")
        compose.onNodeWithText("Descartar").performClick()

        // The one behind it is now simply waiting.
        waitForText("1 registro aguardando internet")
        assertTrue(pending.value == listOf(waiting))
    }

    private fun waitForText(text: String, exact: Boolean = false) {
        try {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodes(hasText(text, substring = !exact)).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            val screen = compose.onAllNodes(isRoot()).printToString(maxDepth = Int.MAX_VALUE)
            throw AssertionError("\"$text\" never appeared. The screen shows:\n$screen", e)
        }
    }
}
