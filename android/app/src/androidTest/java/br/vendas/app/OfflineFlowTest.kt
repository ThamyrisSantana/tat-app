package br.vendas.app

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.ShopRemote
import br.vendas.app.data.SyncStatus
import br.vendas.app.data.demo.DemoAuthGateway
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.data.demo.DemoShopRemote
import br.vendas.app.di.AppConfig
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * What the seller sees without internet. The app runs as if connected to Supabase (not demo mode,
 * whose banner would hide the offline one), on the sample data, with a sync status the test controls.
 */
@HiltAndroidTest
@UninstallModules(TestDataModule::class)
class OfflineFlowTest {

    /** The sample data, reporting whatever connection state the test sets. */
    private class ControlledSyncRepository(
        val status: MutableStateFlow<SyncStatus>,
        sample: DemoRepository = DemoRepository(),
    ) : SalesRepository by sample {
        override val syncStatus: StateFlow<SyncStatus> = status
    }

    private val status = MutableStateFlow(SyncStatus(offline = true, lastSyncedAt = Instant.now().minusSeconds(3_600)))

    @BindValue @JvmField
    val config = AppConfig(isDemo = false)

    @BindValue @JvmField
    val repository: SalesRepository = ControlledSyncRepository(status)

    @BindValue @JvmField
    val auth: AuthGateway = DemoAuthGateway()

    @BindValue @JvmField
    val shop: ShopRemote = DemoShopRemote()

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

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
