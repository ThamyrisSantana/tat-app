package br.vendas.app.ui.notices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.reminders.ReminderEntry
import br.vendas.app.reminders.ReminderInbox
import br.vendas.app.reminders.ReminderNotifications
import br.vendas.app.ui.common.EmptyBox
import br.vendas.app.ui.common.formatLong
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.IconBadge
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate

/** "Avisos": the daily reminders received on this phone. A tap on one opens "A receber". */
@Composable
fun NoticesScreen(
    onBack: () -> Unit,
    onOpenReceivables: () -> Unit,
    viewModel: NoticesViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    // Each time the screen shows (also back from another app), what is here counts as read.
    LifecycleResumeEffect(Unit) {
        viewModel.markRead()
        onPauseOrDispose {}
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.notices_title), onBack = onBack)
        if (entries.isEmpty()) {
            EmptyBox(stringResource(R.string.notices_empty), icon = AppIcons.Bell)
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
                    entries.forEachIndexed { index, entry ->
                        if (index > 0) RowDivider()
                        NoticeRow(entry, isNew = entry.day in viewModel.newDays, onClick = onOpenReceivables)
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.notices_footer, ReminderInbox.MAX_ENTRIES),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.muted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun NoticeRow(entry: ReminderEntry, isNew: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    ListRow(
        title = dayLabel(entry.day),
        subtitle = ReminderNotifications.text(context, entry.reminder),
        leading = { IconBadge(AppIcons.Bell, if (isNew) Tone.INFO else Tone.NEUTRAL, size = 40.dp) },
        trailing = { if (isNew) StatusPill(stringResource(R.string.notices_new), Tone.INFO) },
        showArrow = true,
        onClick = onClick,
    )
}

/** "Hoje", "Ontem" or "Segunda-feira, 7 de dezembro". */
@Composable
private fun dayLabel(day: LocalDate): String {
    val now = today()
    return when (day) {
        now -> stringResource(R.string.notices_today)
        now.minusDays(1) -> stringResource(R.string.notices_yesterday)
        else -> day.formatLong()
    }
}
