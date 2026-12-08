package br.vendas.app.updates

import android.app.Activity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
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
    private val manager: AppUpdateManager,
) : ViewModel() {
    private var info = PlayUpdateInfo()
    private var lastAnswer: AppUpdateInfo? = null
    private var dismissed = false

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Hidden)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val listener = InstallStateUpdatedListener { install ->
        show(
            info.copy(
                installStatus = install.installStatus(),
                bytesDownloaded = install.bytesDownloaded(),
                totalBytes = install.totalBytesToDownload(),
            ),
        )
    }

    init {
        manager.registerListener(listener)
    }

    /** Asks Play again (the app came to the front). */
    fun check() {
        manager.appUpdateInfo
            .addOnSuccessListener { answer ->
                lastAnswer = answer
                show(
                    PlayUpdateInfo(
                        availability = answer.updateAvailability(),
                        flexibleAllowed = answer.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                        installStatus = answer.installStatus(),
                        bytesDownloaded = answer.bytesDownloaded(),
                        totalBytes = answer.totalBytesToDownload(),
                    ),
                )
            }
            .addOnFailureListener {
                // Not installed from Play, no Play services, or offline: nothing to offer.
                lastAnswer = null
                show(PlayUpdateInfo())
            }
    }

    /** "Atualizar": opens Play's confirmation; the download then runs in the background. */
    fun update(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val answer = lastAnswer ?: return
        // An answer is good for one flow only; the next check brings a fresh one.
        lastAnswer = null
        manager.startUpdateFlowForResult(answer, launcher, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE))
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
        manager.completeUpdate()
    }

    private fun show(next: PlayUpdateInfo) {
        info = next
        _state.value = updateState(next, dismissed)
    }

    override fun onCleared() {
        manager.unregisterListener(listener)
    }
}
