package br.vendas.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.IconBadge
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AppTheme.colors.ink)
    }
}

/** A screen that could not load: what happened and a way to try again. */
@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(AppIcons.Warning, Tone.WARNING)
        Text(
            stringResource(R.string.load_failed_title),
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
        PrimaryButton(stringResource(R.string.action_try_again), onClick = onRetry, modifier = Modifier.padding(top = 20.dp))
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

/** Shows the loading, error or ready state of an [AutoLoader]. */
@Composable
fun <T> LoadStateContent(
    state: LoadState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        LoadState.Loading -> LoadingBox(modifier)
        is LoadState.Failed -> ErrorBox(state.message, onRetry, modifier)
        is LoadState.Ready -> content(state.data)
    }
}
