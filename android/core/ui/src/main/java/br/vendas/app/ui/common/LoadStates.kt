package br.vendas.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.IconBadge
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import kotlinx.coroutines.delay

/**
 * How long a load may take before the spinner appears. Most loads read the copy kept in memory and end
 * well before this, so the screen goes straight to its data instead of flashing a spinner for a moment.
 */
const val SPINNER_DELAY_MS = 300L

/** A screen that is loading: empty at first, then a spinner if the load takes longer than [SPINNER_DELAY_MS]. */
@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPINNER_DELAY_MS)
        showSpinner = true
    }
    val loading = stringResource(R.string.loading)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (showSpinner) {
            CircularProgressIndicator(color = AppTheme.colors.ink, modifier = Modifier.semantics { contentDescription = loading })
        }
    }
}

/**
 * A screen that could not load: what happened and, when trying again can help, a button for it.
 * The title and icon follow [kind]: no internet, a record that no longer exists, or any other problem.
 */
@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier, kind: ErrorKind = ErrorKind.PROBLEM) {
    val (icon, title) = when (kind) {
        ErrorKind.OFFLINE -> AppIcons.WifiOff to R.string.load_offline_title
        ErrorKind.GONE -> AppIcons.Info to R.string.load_gone_title
        ErrorKind.PROBLEM -> AppIcons.Warning to R.string.load_failed_title
    }
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, if (kind == ErrorKind.GONE) Tone.NEUTRAL else Tone.WARNING)
        Text(
            stringResource(title),
            style = AppTheme.type.sectionTitle,
            color = AppTheme.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() },
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        // A record that is gone stays gone: the screen's back arrow is the way out.
        if (kind != ErrorKind.GONE) {
            PrimaryButton(stringResource(R.string.action_try_again), onClick = onRetry, modifier = Modifier.padding(top = 20.dp))
        }
    }
}

/** [ErrorBox] for a [LoadState.Failed]. */
@Composable
fun ErrorBox(failure: LoadState.Failed, onRetry: () -> Unit, modifier: Modifier = Modifier) =
    ErrorBox(failure.message, onRetry, modifier, failure.kind)

/**
 * A slim bar over data that is still on screen but could not be updated, with the reason.
 * The whole bar is the "Tentar de novo" button, so it is easy to hit.
 */
@Composable
fun RefreshFailedBar(failure: LoadState.Failed, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val retry = stringResource(R.string.action_try_again)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.warningBg)
            .clickable(role = Role.Button, onClickLabel = retry, onClick = onRetry)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (failure.kind == ErrorKind.OFFLINE) AppIcons.WifiOff else AppIcons.Warning, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.refresh_failed), style = AppTheme.type.message, color = colors.warningText)
            Text(failure.message, style = AppTheme.type.message, color = colors.warningText)
        }
        Text(retry, style = MaterialTheme.typography.labelLarge, color = colors.warningText)
    }
}

/** Nothing to show yet, with an optional [icon] in a soft circle above the [message]. */
@Composable
fun EmptyBox(message: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) IconBadge(icon, Tone.NEUTRAL, size = 48.dp)
        Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    }
}

/**
 * Shows the state of an [AutoLoader]: [LoadingBox], [ErrorBox], or [content] with its data, under a
 * [RefreshFailedBar] when the last reload failed. Every screen that loads data goes through here, so they
 * all behave the same way.
 */
@Composable
fun <T> LoadStateContent(
    state: LoadState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        LoadState.Loading -> LoadingBox(modifier)
        is LoadState.Failed -> ErrorBox(state, onRetry, modifier)
        is LoadState.Ready -> Column(modifier.fillMaxSize()) {
            state.refreshError?.let { RefreshFailedBar(it, onRetry) }
            Box(Modifier.weight(1f)) { content(state.data) }
        }
    }
}
