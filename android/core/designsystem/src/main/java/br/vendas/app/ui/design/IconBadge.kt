package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme

/**
 * An icon in a tinted circle, the app's way to open a dialog or a notice
 * ("are you sure?", "nothing here yet", "could not load"). Decorative: the text
 * beside it says what it means.
 */
@Composable
fun IconBadge(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    val colors = AppTheme.colors
    val (background, tint) = when (tone) {
        Tone.NEUTRAL -> colors.neutralBg to colors.muted
        Tone.INFO -> colors.infoBg to colors.inverseCard
        Tone.SUCCESS -> colors.successBg to colors.successText
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.DANGER -> colors.dangerBg to colors.dangerText
    }
    Box(modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

/**
 * An icon in a small grey rounded square, at the start of a settings row ("Criar senha",
 * "Lembrete diário"). Decorative: the row's label says what it means. [tone] DANGER tints it red.
 */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, tone: Tone? = null, size: Dp = 36.dp) {
    val colors = AppTheme.colors
    val (background, tint) = when (tone) {
        Tone.DANGER -> colors.dangerBg to colors.dangerText
        Tone.NEUTRAL -> colors.sunken to colors.muted
        else -> colors.sunken to colors.ink
    }
    Box(modifier.size(size).clip(ChipShape).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}
