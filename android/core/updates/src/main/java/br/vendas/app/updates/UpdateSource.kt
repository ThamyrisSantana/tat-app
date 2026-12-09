package br.vendas.app.updates

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import javax.inject.Inject

/**
 * Google Play's in-app updates, as [AppUpdateViewModel] uses them. An interface so the ViewModel
 * is tested on the JVM without Play; [PlayUpdateSource] is the real one.
 */
interface UpdateSource {
    /** Asks Play for a newer version. [onAnswer] gets null when Play cannot answer. */
    fun check(onAnswer: (UpdateOffer?) -> Unit)

    /** Follows the download Play runs in the background: status, bytes downloaded and total. */
    fun listen(onProgress: (installStatus: Int, bytesDownloaded: Long, totalBytes: Long) -> Unit)

    fun stopListening()

    /** Installs the downloaded version and opens the app again. */
    fun completeUpdate()
}

/** One answer from Play: what it said, and how to start the update it offers. */
interface UpdateOffer {
    val info: PlayUpdateInfo

    /** Opens Play's confirmation for a flexible update. An answer is good for one flow only. */
    fun start(launcher: ActivityResultLauncher<IntentSenderRequest>)
}

class PlayUpdateSource @Inject constructor(private val manager: AppUpdateManager) : UpdateSource {
    private var listener: InstallStateUpdatedListener? = null

    override fun check(onAnswer: (UpdateOffer?) -> Unit) {
        manager.appUpdateInfo
            .addOnSuccessListener { answer -> onAnswer(PlayOffer(answer)) }
            // Not installed from Play, no Play services, or offline.
            .addOnFailureListener { onAnswer(null) }
    }

    override fun listen(onProgress: (installStatus: Int, bytesDownloaded: Long, totalBytes: Long) -> Unit) {
        stopListening()
        val next = InstallStateUpdatedListener { install ->
            onProgress(install.installStatus(), install.bytesDownloaded(), install.totalBytesToDownload())
        }
        listener = next
        manager.registerListener(next)
    }

    override fun stopListening() {
        listener?.let(manager::unregisterListener)
        listener = null
    }

    override fun completeUpdate() {
        manager.completeUpdate()
    }

    private inner class PlayOffer(private val answer: AppUpdateInfo) : UpdateOffer {
        override val info = PlayUpdateInfo(
            availability = answer.updateAvailability(),
            flexibleAllowed = answer.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
            installStatus = answer.installStatus(),
            bytesDownloaded = answer.bytesDownloaded(),
            totalBytes = answer.totalBytesToDownload(),
        )

        override fun start(launcher: ActivityResultLauncher<IntentSenderRequest>) {
            manager.startUpdateFlowForResult(answer, launcher, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE))
        }
    }
}
