package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/** Chips: the selected one is solid violet, the others white and outlined. */
@Composable
fun <T> PillTabs(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    /** Break into more lines instead of scrolling sideways, so no option is hidden past the edge. */
    wrap: Boolean = false,
) {
    val colors = AppTheme.colors
    val pills: @Composable () -> Unit = {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .heightIn(min = 36.dp)
                    .clip(PillShape)
                    .background(if (isSelected) colors.inverseCard else colors.card)
                    .border(1.dp, if (isSelected) colors.inverseCard else colors.fieldBorder, PillShape)
                    .selectable(selected = isSelected, role = Role.Tab) { onSelect(value) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (isSelected) colors.onInverseCard else colors.ink,
                )
            }
        }
    }
    if (wrap) {
        FlowRow(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { pills() }
    } else {
        Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { pills() }
    }
}

/** Options side by side in a recessed track; the chosen one is a white pill. */
@Composable
fun <T> SegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.colors.track).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) colors.card else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = if (isSelected) colors.ink else colors.muted)
            }
        }
    }
}

/**
 * − value + in a bordered group, for quantities and number of installments. [background] is the
 * fill inside the border: grey by default, white where the stepper sits on a white card (Nova venda).
 */
@Composable
fun Stepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    canDecrease: Boolean = true,
    canIncrease: Boolean = true,
    decreaseLabel: String = stringResource(R.string.stepper_decrease),
    increaseLabel: String = stringResource(R.string.stepper_increase),
    background: Color = AppTheme.colors.sunken,
) {
    val colors = AppTheme.colors
    Row(
        modifier
            .clip(PillShape)
            .background(background)
            .border(1.dp, colors.fieldBorder, PillShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperButton("−", decreaseLabel, canDecrease, onDecrease)
        Text(
            value,
            style = AppTheme.type.amount,
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 24.dp),
        )
        StepperButton("+", increaseLabel, canIncrease, onIncrease)
    }
}

@Composable
private fun StepperButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            // TalkBack reads "Diminuir" / "Aumentar", not the "−" / "+" drawn on the button.
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) AppTheme.colors.inverseCard else AppTheme.colors.fieldBorder,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
