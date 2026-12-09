package br.vendas.app.updates

import android.app.Activity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import org.junit.Assert.assertEquals
import org.junit.Test

/** The "Atualização disponível" banner, with Google Play replaced by [FakeUpdateSource]. */
class AppUpdateViewModelTest {

    private class FakeOffer(override val info: PlayUpdateInfo) : UpdateOffer {
        var starts = 0

        override fun start(launcher: ActivityResultLauncher<IntentSenderRequest>) {
            starts++
        }
    }

    /** Play in memory: [answer] is what the next check gets (null: Play cannot answer). */
    private class FakeUpdateSource : UpdateSource {
        var answer: UpdateOffer? = null
        var checks = 0
        var completed = 0
        private var progress: ((Int, Long, Long) -> Unit)? = null

        override fun check(onAnswer: (UpdateOffer?) -> Unit) {
            checks++
            onAnswer(answer)
        }

        override fun listen(onProgress: (installStatus: Int, bytesDownloaded: Long, totalBytes: Long) -> Unit) {
            progress = onProgress
        }

        override fun stopListening() {
            progress = null
        }

        override fun completeUpdate() {
            completed++
        }

        fun download(status: Int, downloaded: Long = 0, total: Long = 0) = progress!!.invoke(status, downloaded, total)
    }

    /** Stands for the screen's launcher; the fake offer never uses it. */
    private object Launcher : ActivityResultLauncher<IntentSenderRequest>() {
        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit

        override fun unregister() = Unit

        override val contract: ActivityResultContract<IntentSenderRequest, *>
            get() = error("not used")
    }

    private val available = PlayUpdateInfo(availability = UpdateAvailability.UPDATE_AVAILABLE, flexibleAllowed = true)
    private val play = FakeUpdateSource()
    private val viewModel = AppUpdateViewModel(play)

    @Test
    fun `hidden until Play says a newer version can be downloaded inside the app`() {
        assertEquals(UpdateState.Hidden, viewModel.state.value)

        play.answer = FakeOffer(available)
        viewModel.check()

        assertEquals(UpdateState.Available, viewModel.state.value)
    }

    @Test
    fun `stays hidden when Play cannot answer, as for the test APK`() {
        play.answer = null

        viewModel.check()

        assertEquals(UpdateState.Hidden, viewModel.state.value)
    }

    @Test
    fun `stays hidden when Play only allows the full-screen update`() {
        play.answer = FakeOffer(available.copy(flexibleAllowed = false))

        viewModel.check()

        assertEquals(UpdateState.Hidden, viewModel.state.value)
    }

    @Test
    fun `update opens Play's confirmation once per answer`() {
        val offer = FakeOffer(available)
        play.answer = offer
        viewModel.check()

        viewModel.update(Launcher)
        viewModel.update(Launcher)

        assertEquals(1, offer.starts)
    }

    @Test
    fun `update before any answer does nothing`() {
        viewModel.update(Launcher)

        assertEquals(UpdateState.Hidden, viewModel.state.value)
    }

    @Test
    fun `saying no on Play's confirmation hides the offer, even after asking again`() {
        play.answer = FakeOffer(available)
        viewModel.check()
        viewModel.update(Launcher)

        viewModel.onFlowResult(ActivityResult(Activity.RESULT_CANCELED, null))
        assertEquals(UpdateState.Hidden, viewModel.state.value)

        viewModel.check()
        assertEquals(UpdateState.Hidden, viewModel.state.value)
    }

    @Test
    fun `saying yes asks Play again for the download's progress`() {
        play.answer = FakeOffer(available)
        viewModel.check()
        viewModel.update(Launcher)
        play.answer = FakeOffer(available.copy(installStatus = InstallStatus.PENDING))

        viewModel.onFlowResult(ActivityResult(Activity.RESULT_OK, null))

        assertEquals(2, play.checks)
        assertEquals(UpdateState.Downloading(null), viewModel.state.value)
    }

    @Test
    fun `the download shows its percent, then offers to restart, which installs it`() {
        play.answer = FakeOffer(available)
        viewModel.check()

        play.download(InstallStatus.DOWNLOADING, downloaded = 250, total = 1000)
        assertEquals(UpdateState.Downloading(25), viewModel.state.value)

        play.download(InstallStatus.DOWNLOADED, downloaded = 1000, total = 1000)
        assertEquals(UpdateState.Downloaded, viewModel.state.value)

        viewModel.restart()
        assertEquals(1, play.completed)
    }

    @Test
    fun `a download the seller asked for still shows after Agora nao`() {
        play.answer = FakeOffer(available)
        viewModel.check()
        viewModel.dismiss()
        assertEquals(UpdateState.Hidden, viewModel.state.value)

        play.download(InstallStatus.DOWNLOADED)

        assertEquals(UpdateState.Downloaded, viewModel.state.value)
    }
}
