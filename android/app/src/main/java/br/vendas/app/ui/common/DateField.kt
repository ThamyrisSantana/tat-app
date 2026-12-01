package br.vendas.app.ui.common

import androidx.compose.ui.res.stringResource
import br.vendas.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate

/** A label and a button showing [date]; tapping it opens a calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onDateChange: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.muted)
        SecondaryButton(
            text = date.formatFull(),
            onClick = { open = true },
            icon = AppIcons.Calendar,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
    if (open) CalendarDialog(date, onDateChange, onDismiss = { open = false })
}

/** A compact pill with a calendar icon and the date ("20/05"); tapping it opens a calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateChip(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    background: androidx.compose.ui.graphics.Color = AppTheme.colors.sunken,
) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(PillShape)
            .background(background)
            .clickable { open = true }
            .semantics(mergeDescendants = true) { this.contentDescription = "$contentDescription: ${date.formatFull()}" }
            .padding(horizontal = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
    ) {
        androidx.compose.material3.Icon(AppIcons.Calendar, contentDescription = null, tint = AppTheme.colors.inverseCard, modifier = Modifier.size(16.dp))
        Text(date.formatShort(), style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = AppTheme.colors.ink)
    }
    if (open) CalendarDialog(date, onDateChange, onDismiss = { open = false })
}

/**
 * Material's calendar dialog with text sizes it was laid out for. The app's big
 * Sora headline is wider and taller than the dialog allows, which cut off the
 * year and squeezed the last week out of the calendar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDialog(date: LocalDate, onDateChange: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val base = MaterialTheme.typography
    val typography = base.copy(
        headlineLarge = base.bodyLarge.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontSize = 14.sp),
        labelLarge = base.labelLarge.copy(fontSize = 14.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 15.sp),
    )
    MaterialTheme(colorScheme = MaterialTheme.colorScheme, shapes = MaterialTheme.shapes, typography = typography) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.toPickerMillis())
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onDateChange(localDateFromPickerMillis(it)) }
                    onDismiss()
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        ) {
            // Calendar only: switching to typed input and back stuttered and left the calendar half drawn.
            DatePicker(state = pickerState, showModeToggle = false)
        }
    }
}
