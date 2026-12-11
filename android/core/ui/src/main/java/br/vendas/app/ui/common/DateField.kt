package br.vendas.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import br.vendas.app.ui.design.ButtonShape
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate

/**
 * A compact white chip with a border, a calendar icon and the date ("20/05", or "Hoje, 20/05" with
 * [sayToday] on today's date); tapping it opens a calendar.
 */
@Composable
fun DateChip(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    background: Color = AppTheme.colors.card,
    sayToday: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    val description = "$contentDescription: ${date.formatFull()}"
    val shown = if (sayToday && date == today()) stringResource(R.string.date_today, date.formatShort()) else date.formatShort()
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(ButtonShape)
            .background(background)
            .border(1.dp, AppTheme.colors.fieldBorder, ButtonShape)
            .clickable(role = Role.Button) { open = true }
            .semantics(mergeDescendants = true) { this.contentDescription = description }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(AppIcons.Calendar, contentDescription = null, tint = AppTheme.colors.ink, modifier = Modifier.size(18.dp))
        Text(shown, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
    }
    if (open) CalendarDialog(date, onDateChange, onDismiss = { open = false })
}

/**
 * Material's calendar, without the title and the big date headline: only the month grid and the
 * buttons, so it takes about half the screen. Its texts are sized for the dialog (the app's Sora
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
    MaterialTheme(colorScheme = MaterialTheme.colorScheme, shapes = MaterialTheme.shapes, typography = typography) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.toPickerMillis())
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                DialogConfirmButton(stringResource(R.string.action_ok), onClick = {
                    pickerState.selectedDateMillis?.let { onDateChange(localDateFromPickerMillis(it)) }
                    onDismiss()
                })
            },
            dismissButton = { DialogDismissButton(stringResource(R.string.action_cancel), onClick = onDismiss) },
        ) {
            // Calendar only: switching to typed input and back stuttered and left the calendar half drawn.
            DatePicker(state = pickerState, showModeToggle = false, title = null, headline = null)
        }
    }
}
