package br.vendas.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.AppSheet
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.SheetActions
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate

/**
 * A compact pill with a calendar icon and the date ("20/05"); tapping it opens a calendar. [text]
 * replaces the date on the pill ("Hoje, 20/05"); TalkBack still reads the full date.
 */
@Composable
fun DateChip(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    background: Color = AppTheme.colors.sunken,
    text: String = date.formatShort(),
) {
    var open by remember { mutableStateOf(false) }
    val description = "$contentDescription: ${date.formatFull()}"
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .background(background)
            .clickable(role = Role.Button) { open = true }
            .semantics(mergeDescendants = true) { this.contentDescription = description }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(AppIcons.Calendar, contentDescription = null, tint = AppTheme.colors.inverseCard, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = AppTheme.colors.ink)
    }
    if (open) CalendarDialog(date, onDateChange, onDismiss = { open = false })
}

/**
 * Material's calendar in a panel from the bottom, without the title and the big date headline:
 * only the month grid, then Cancelar and OK. Its texts are sized for the panel (the app's Sora
 * headlines are too wide for it).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDialog(date: LocalDate, onDateChange: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val base = MaterialTheme.typography
    val typography = base.copy(
        headlineLarge = base.bodyLarge.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontSize = 14.sp),
        labelLarge = base.labelLarge.copy(fontSize = 14.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 15.sp),
    )
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.toPickerMillis())
    AppSheet(
        title = stringResource(R.string.date_pick_title),
        onDismiss = onDismiss,
        footer = {
            SheetActions(
                dismissText = stringResource(R.string.action_cancel),
                onDismiss = onDismiss,
                confirmText = stringResource(R.string.action_ok),
                onConfirm = {
                    pickerState.selectedDateMillis?.let { onDateChange(localDateFromPickerMillis(it)) }
                    onDismiss()
                },
            )
        },
    ) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme, shapes = MaterialTheme.shapes, typography = typography) {
            // Calendar only: switching to typed input and back stuttered and left the calendar half drawn.
            DatePicker(
                state = pickerState,
                showModeToggle = false,
                title = null,
                headline = null,
                colors = DatePickerDefaults.colors(containerColor = AppTheme.colors.card),
            )
        }
    }
}
