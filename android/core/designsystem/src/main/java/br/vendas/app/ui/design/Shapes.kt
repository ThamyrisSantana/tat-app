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

val CardShape = RoundedCornerShape(12.dp)
val TileShape = RoundedCornerShape(12.dp)
val HeroShape = RoundedCornerShape(16.dp)
val ButtonShape = RoundedCornerShape(10.dp)
val PillShape = RoundedCornerShape(50)
val FieldShape = RoundedCornerShape(10.dp)
val ChipShape = RoundedCornerShape(6.dp)

/** Small controls inside a card: filter chips, date chips, steppers, segment thumbs. */
val ControlShape = RoundedCornerShape(8.dp)

/** The message bar at the bottom of the screen ([Toast]): a little rounder than a card, not a pill. */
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

/** Switches: navy when on, a grey track with a white thumb when off (the grey keeps 3:1 against the thumb). */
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
