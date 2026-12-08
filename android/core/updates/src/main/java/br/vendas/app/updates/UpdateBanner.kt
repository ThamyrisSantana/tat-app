package br.vendas.app.updates

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.updates.R
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme

/** The banner's state and what its buttons do. */
@Immutable
class AppUpdates(
    val state: UpdateState,
    val onUpdate: () -> Unit,
    val onRestart: () -> Unit,
    val onDismiss: () -> Unit,
)

/** Asks Play each time the app comes to the front, and wires the banner's buttons to [viewModel]. */
@Composable
fun rememberAppUpdates(viewModel: AppUpdateViewModel): AppUpdates {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult(), viewModel::onFlowResult)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.check() }
    return remember(state, viewModel, launcher) {
        AppUpdates(state, { viewModel.update(launcher) }, viewModel::restart, viewModel::dismiss)
    }
}

/** One violet line at the top of the screen: "Tem uma versão nova do TAT" and its buttons. */
@Composable
fun UpdateBanner(updates: AppUpdates, modifier: Modifier = Modifier) {
    val state = updates.state
    if (state == UpdateState.Hidden) return
    val colors = AppTheme.colors
    val text = when (state) {
        UpdateState.Available -> stringResource(R.string.update_available)
        is UpdateState.Downloading ->
            state.percent?.let { stringResource(R.string.update_downloading_percent, it) } ?: stringResource(R.string.update_downloading)
        UpdateState.Downloaded -> stringResource(R.string.update_downloaded)
        UpdateState.Hidden -> return
    }
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.infoBg)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.infoText,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 14.dp)
                // TalkBack reads it when the download starts and when it ends.
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        when (state) {
            UpdateState.Available -> {
                BannerButton(stringResource(R.string.update_not_now), updates.onDismiss)
                BannerButton(stringResource(R.string.update_action), updates.onUpdate)
            }
            UpdateState.Downloaded -> BannerButton(stringResource(R.string.update_restart), updates.onRestart)
            else -> Unit
        }
    }
}

@Composable
private fun BannerButton(text: String, onClick: () -> Unit) {
    // TextButton keeps a 48dp touch target and the Button role.
    TextButton(onClick = onClick) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.infoText, maxLines = 1)
    }
}

@Preview(name = "Atualização disponível", showBackground = true)
@Composable
private fun AvailablePreview() {
    VendasTheme { UpdateBanner(AppUpdates(UpdateState.Available, {}, {}, {})) }
}

@Preview(name = "Atualização baixando", showBackground = true)
@Composable
private fun DownloadingPreview() {
    VendasTheme { UpdateBanner(AppUpdates(UpdateState.Downloading(42), {}, {}, {})) }
}

@Preview(name = "Atualização baixada", showBackground = true)
@Composable
private fun DownloadedPreview() {
    VendasTheme { UpdateBanner(AppUpdates(UpdateState.Downloaded, {}, {}, {})) }
}
