package br.vendas.app.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme

val CardShape = RoundedCornerShape(22.dp)
val TileShape = RoundedCornerShape(24.dp)
val HeroShape = RoundedCornerShape(28.dp)
val ButtonShape = RoundedCornerShape(50)
val PillShape = RoundedCornerShape(50)

/** The compact add button beside a section title: a rounded rectangle, not a pill. */
val HeaderButtonShape = RoundedCornerShape(12.dp)
val FieldShape = RoundedCornerShape(16.dp)
internal val ChipShape = RoundedCornerShape(10.dp)

/** The panels that slide up from the bottom ([AppSheet]): only the top corners are rounded. */
val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** Buttons and the X inside a sheet: rounded squares, as in the owner's reference of 2026-12-14. */
val SheetButtonShape = RoundedCornerShape(14.dp)

/** The message bar at the bottom of the screen ([Toast]): rounded but not a pill, as in the owner's reference. */
val ToastShape = RoundedCornerShape(14.dp)

/** Text fields: white with a light border that turns violet when focused. */
@Composable
fun fieldColors(): TextFieldColors {
    val colors = AppTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        disabledContainerColor = colors.card,
        errorContainerColor = AppTheme.colors.dangerBg,
        focusedBorderColor = colors.inverseCard,
        unfocusedBorderColor = colors.fieldBorder,
        errorBorderColor = colors.dangerSolid,
        focusedLabelColor = colors.inverseCard,
        unfocusedLabelColor = colors.muted,
        errorLabelColor = colors.dangerText,
        cursorColor = colors.inverseCard,
        errorSupportingTextColor = colors.dangerText,
    )
}

/** Switches: deep navy when on, a grey track with a white thumb when off (the grey keeps 3:1 against the thumb). */
@Composable
fun switchColors(): SwitchColors {
    val colors = AppTheme.colors
    return SwitchDefaults.colors(
        checkedThumbColor = colors.card,
        checkedTrackColor = colors.ink,
        checkedBorderColor = colors.ink,
        uncheckedThumbColor = colors.card,
        uncheckedTrackColor = colors.faint,
        uncheckedBorderColor = Color.Transparent,
    )
}
