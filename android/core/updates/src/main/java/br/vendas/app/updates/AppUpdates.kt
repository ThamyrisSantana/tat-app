package br.vendas.app.updates

import androidx.compose.runtime.Immutable

/** The banner's state and what its buttons do. */
@Immutable
class AppUpdates(
    val state: UpdateState,
    val onUpdate: () -> Unit,
    val onRestart: () -> Unit,
    val onDismiss: () -> Unit,
)
