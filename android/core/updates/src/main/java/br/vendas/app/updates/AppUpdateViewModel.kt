package br.vendas.app.updates

import android.app.Activity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Asks Google Play for a newer TAT each time the app comes to the front, and runs the flexible
 * update: Play's own screen confirms, the download runs while the seller keeps working, and
 * [restart] installs it. On a phone without Play, or with a TAT not installed from Play (the
 * test APK, debug builds, the emulator), Play answers with an error and the banner stays hidden.
 */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val source: UpdateSource,
) : ViewModel() {
    private var info = PlayUpdateInfo()
    private var lastAnswer: UpdateOffer? = null
    private var dismissed = false

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Hidden)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    init {
        source.listen { installStatus, bytesDownloaded, totalBytes ->
            show(info.copy(installStatus = installStatus, bytesDownloaded = bytesDownloaded, totalBytes = totalBytes))
        }
    }

    /** Asks Play again (the app came to the front). */
    fun check() {
        source.check { answer ->
            lastAnswer = answer
            // No answer: not installed from Play, no Play services, or offline. Nothing to offer.
            show(answer?.info ?: PlayUpdateInfo())
        }
    }

    /** "Atualizar": opens Play's confirmation; the download then runs in the background. */
    fun update(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val answer = lastAnswer ?: return
        // An answer is good for one flow only; the next check brings a fresh one.
        lastAnswer = null
        answer.start(launcher)
    }

    /** What the seller chose on Play's confirmation. "Não, obrigado" counts as "Agora não". */
    fun onFlowResult(result: ActivityResult) {
        if (result.resultCode != Activity.RESULT_OK) dismiss() else check()
    }

    /** "Agora não": hides the offer until TAT is opened again. */
    fun dismiss() {
        dismissed = true
        show(info)
    }

    /** "Reiniciar": Play installs the downloaded version and opens TAT again. */
    fun restart() {
        source.completeUpdate()
    }

    private fun show(next: PlayUpdateInfo) {
        info = next
        _state.value = updateState(next, dismissed)
    }

    override fun onCleared() {
        source.stopListening()
    }
}
