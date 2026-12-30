package br.vendas.app

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 * Not a check: a short tour of the app on the demo data (new sale, payment, receipt, reports),
 * filmed for the README. It records the screen with `screenrecord` while it runs and saves a
 * screenshot of each main screen. The Demo media workflow runs it with the instrumentation
 * argument demoTour=true and pulls the video; without that argument it is skipped, so the
 * regular UI test job does not spend time on it.
 */
@HiltAndroidTest
class DemoTourTest {

    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before
    fun onlyWhenAsked() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("demoTour") == "true")
        hilt.inject()
    }

    @Test
    fun tour() {
        waitForText("Parcelas atrasadas")
        val recording = startRecording()
        try {
            pause(2_500)
            screenshot("1-home")

            newSaleOnCredit()

            // A payment from a customer who is late.
            compose.onNodeWithContentDescription("Clientes").performClick()
            waitForText("Ana Lima")
            pause()
            compose.onNodeWithText("Ana Lima").performClick()
            waitForText("Total devido")
            pause(2_000)
            screenshot("2-customer")
            compose.onNodeWithText("Registrar pagamento").performClick()
            pause()
            compose.onNodeWithText("Valor recebido").performTextClearance()
            compose.onNodeWithText("Valor recebido").performTextInput("50")
            waitForText("Quita a parcela")
            pause(2_500)
            compose.onNodeWithText("Registrar R$ 50,00").performScrollTo().performClick()
            waitUntilGone("Valor recebido")
            pause(2_000)
            letTheMessageGo()

            // The receipt she sends on WhatsApp.
            compose.onNodeWithText("Compras", substring = true).performClick()
            pause()
            compose.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("2x Caneca + 1 item"))
            compose.onNodeWithText("2x Caneca + 1 item").performClick()
            waitForText("Comprovante")
            pause()
            compose.onNodeWithText("Comprovante").performClick()
            waitForText("Comprovante de compra")
            pause(3_000)
            screenshot("3-receipt")

            // Reports.
            backTo("Relatórios")
            compose.onNodeWithContentDescription("Relatórios").performClick()
            waitForText("Vendido no mês")
            pause(3_000)
            screenshot("4-reports")
        } finally {
            stopRecording(recording)
        }
    }

    /** A new sale on credit, from the home screen. */
    private fun newSaleOnCredit() {
        compose.onNodeWithContentDescription("Nova venda").performClick()
        waitForText("Quem está comprando?")
        pause()
        compose.onNodeWithText("Buscar por nome ou número").performTextInput("maria")
        pause()
        compose.onNodeWithText("Maria Silva").performClick()
        pause()
        compose.onNodeWithText("Adicionar item").performClick()
        pause()
        compose.onNodeWithText("Camiseta").performClick()
        pause()
        compose.onNodeWithText("A prazo").performClick()
        pause()
        compose.onNodeWithContentDescription("Mais parcelas").performClick()
        pause(2_000)
        compose.onNodeWithText("Salvar venda").performClick()
        waitForText("registrada")
        pause(2_000)
        letTheMessageGo()
    }

    /** Goes back, one screen at a time, until the bottom bar item [tab] shows again. */
    private fun backTo(tab: String) {
        repeat(4) {
            if (compose.onAllNodes(hasContentDescription(tab)).fetchSemanticsNodes().isNotEmpty()) return
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            pause(800)
        }
    }

    /** Starts `screenrecord` on the device; the workflow pulls the file afterwards. */
    private fun startRecording(): ParcelFileDescriptor =
        instrumentation.uiAutomation.executeShellCommand("screenrecord --bit-rate 6000000 --time-limit 170 $VIDEO")
            .also { Thread.sleep(1_000) }

    /** Stops it the way Ctrl+C does, so the video file is closed properly. */
    private fun stopRecording(recording: ParcelFileDescriptor) {
        instrumentation.uiAutomation.executeShellCommand("pkill -INT screenrecord").close()
        Thread.sleep(3_000)
        recording.close()
    }

    /** Lets the animations finish and leaves the screen still long enough to read. */
    private fun pause(millis: Long = 1_200) {
        compose.waitForIdle()
        Thread.sleep(millis)
    }

    /**
     * The "registered, Desfazer" message waits on the test's clock, which a plain sleep does not
     * move, so it would stay on every later screen of the film. Move the clock past its 10 s.
     */
    private fun letTheMessageGo() {
        compose.mainClock.advanceTimeBy(MESSAGE_MILLIS)
        waitUntilGone("Desfazer")
        pause(600)
    }

    private fun waitUntilGone(text: String) {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun screenshot(name: String) {
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File) ?: return
        folder.mkdirs()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(folder, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val VIDEO = "/sdcard/Download/tat-tour.mp4"
        const val MESSAGE_MILLIS = 11_000L
    }
}
