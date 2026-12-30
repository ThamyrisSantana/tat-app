package br.vendas.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.AppSheet
import br.vendas.app.ui.design.MonthCalendar
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.PillTabs
import br.vendas.app.ui.design.SheetActions
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate
import java.time.YearMonth

/**
 * A compact pill with a calendar icon and the date ("20/05"); tapping it opens a calendar. [text]
 * replaces the date on the pill ("Hoje, 20/05"); TalkBack still reads the full date. The calendar
 * opens with [contentDescription] as its title.
 */
@Composable
fun DateChip(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    background: Color = AppTheme.colors.sunken,
    text: String = date.formatShort(),
    /** The calendar panel's title; the [contentDescription] ("Data da venda") unless given. */
    title: String = contentDescription,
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
    if (open) CalendarSheet(title, date, onDateChange, onDismiss = { open = false })
}

/**
 * The calendar panel, after the owner's design of 2026-12-15: [title] with the chosen date under
 * it ("Terça, 15 de dezembro de 2026") and the X in a grey circle, "Hoje" and "Ontem" shortcuts,
 * the month on a grey card ([MonthCalendar]: arrows, swipe, tap the month for the years), then
 * Cancelar and "Usar hoje, 15/12". Nothing changes until that button is tapped.
 */
@Composable
private fun CalendarSheet(title: String, date: LocalDate, onDateChange: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val today = today()
    val yesterday = today.minusDays(1)
    var selected by rememberSaveable { mutableStateOf(date) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(date)) }
    val confirmText = when (selected) {
        today -> stringResource(R.string.date_use_today, selected.formatShort())
        yesterday -> stringResource(R.string.date_use_yesterday, selected.formatShort())
        else -> stringResource(R.string.date_use, selected.formatShort())
    }
    AppSheet(
        title = title,
        subtitle = selected.formatWithWeekday(),
        roundClose = true,
        onDismiss = onDismiss,
        footer = {
            SheetActions(
                dismissText = stringResource(R.string.action_cancel),
                onDismiss = onDismiss,
                confirmText = confirmText,
                onConfirm = {
                    onDateChange(selected)
                    onDismiss()
                },
                pill = true,
            )
        },
    ) {
        PillTabs(
            options = listOf(
                today to stringResource(R.string.date_shortcut_today),
                yesterday to stringResource(R.string.date_shortcut_yesterday),
            ),
            selected = selected,
            onSelect = {
                selected = it
                month = YearMonth.from(it)
            },
        )
        Spacer(Modifier.height(16.dp))
        MonthCalendar(
            month = month,
            onMonthChange = { month = it },
            selected = selected,
            onSelect = { selected = it },
            today = today,
            monthTitle = { it.longName() },
            dayDescription = { it.formatWithWeekday() },
        )
    }
}
