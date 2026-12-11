package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme

/**
 * Draws [content] the way a screen would: the TAT theme, on the canvas colour, with room around
 * it. [fontScale] multiplies the phone's text size, as Android's font size setting does.
 */
@Composable
internal fun Specimen(fontScale: Float = 1f, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    VendasTheme {
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * fontScale)) {
            Column(
                Modifier.background(AppTheme.colors.canvas).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/** A small grey caption naming the state shown under it ("Desativado", "Ocupado"). */
@Composable
internal fun StateLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = AppTheme.colors.muted)
}
