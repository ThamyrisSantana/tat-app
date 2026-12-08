package br.vendas.app.updates

import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/** What the "Atualização disponível" banner shows. */
sealed interface UpdateState {
    /** No newer version, the app was not installed from Google Play, or the seller said "Agora não". */
    data object Hidden : UpdateState

    /** Google Play has a newer version: "Atualizar" downloads it inside the app. */
    data object Available : UpdateState

    /** The new version is downloading in the background; [percent] is null until Play knows the size. */
    data class Downloading(val percent: Int?) : UpdateState

    /** Downloaded: "Reiniciar" installs it and opens the app again. */
    data object Downloaded : UpdateState
}

/** What Google Play last said about the update: [UpdateAvailability] and [InstallStatus] codes. */
data class PlayUpdateInfo(
    val availability: Int = UpdateAvailability.UNKNOWN,
    val flexibleAllowed: Boolean = false,
    val installStatus: Int = InstallStatus.UNKNOWN,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long = 0,
)

/**
 * The banner for what Play said. A download in progress or finished is always shown, even after
 * "Agora não", since the seller asked for it; a new version waiting is shown until she dismisses it.
 */
fun updateState(info: PlayUpdateInfo, dismissed: Boolean): UpdateState = when (info.installStatus) {
    InstallStatus.DOWNLOADED -> UpdateState.Downloaded
    InstallStatus.PENDING, InstallStatus.DOWNLOADING -> UpdateState.Downloading(downloadPercent(info.bytesDownloaded, info.totalBytes))
    // Play is installing it and the app is about to close.
    InstallStatus.INSTALLING -> UpdateState.Hidden
    else ->
        if (info.availability == UpdateAvailability.UPDATE_AVAILABLE && info.flexibleAllowed && !dismissed) {
            UpdateState.Available
        } else {
            UpdateState.Hidden
        }
}

private const val FULL_PERCENT = 100

internal fun downloadPercent(downloaded: Long, total: Long): Int? =
    if (total <= 0) null else (downloaded * FULL_PERCENT / total).toInt().coerceIn(0, FULL_PERCENT)
