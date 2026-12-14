package br.vendas.app.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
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
