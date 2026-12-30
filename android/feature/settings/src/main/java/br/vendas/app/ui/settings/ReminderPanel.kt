package br.vendas.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import br.vendas.app.core.ui.R
import br.vendas.app.reminders.ReminderNotifications
import br.vendas.app.reminders.ReminderSettings
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.IconTile
import br.vendas.app.ui.design.MenuRow
import br.vendas.app.ui.design.MenuRowTextStart
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.theme.AppTheme

/**
 * The "LEMBRETES" card: the daily reminder's switch and hour, then a row that opens the phone's
 * notification settings for TAT (the way back after a refusal), with the privacy note under it.
 * Turning it on asks for the notification permission on Android 13+; without it the reminder
 * stays off and a line says why.
 */
@Composable
fun ReminderPanel(settings: ReminderSettings, onEnabledChange: (Boolean) -> Unit, onHourChange: (Int) -> Unit) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) onEnabledChange(true)
    }
    val turnOn = {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            denied = false
            onEnabledChange(true)
        }
    }
    // Notifications switched off for the whole app in the phone's settings (any Android version).
    // Read again each time the screen comes back, so a change made in the phone's settings shows at once.
    var notificationsOn by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (notificationsOn) denied = false
        onPauseOrDispose {}
    }
    val blocked = settings.enabled && !notificationsOn

    Panel(contentPadding = PaddingValues(0.dp)) {
        // The whole row toggles, so the target is large and TalkBack reads label and state together.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .toggleable(
                    value = settings.enabled,
                    role = Role.Switch,
                    onValueChange = { if (it) turnOn() else onEnabledChange(false) },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            IconTile(AppIcons.Bell)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.reminder_switch), style = MaterialTheme.typography.titleMedium, color = AppTheme.colors.ink)
                Text(
                    stringResource(R.string.reminder_switch_supporting, settings.hour),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.muted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = settings.enabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = AppTheme.colors.inverseCard),
            )
        }
        if (settings.enabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = MenuRowTextStart, end = 16.dp, bottom = 12.dp),
            ) {
                Text(stringResource(R.string.reminder_hour), color = AppTheme.colors.ink, modifier = Modifier.weight(1f))
                Stepper(
                    value = stringResource(R.string.reminder_hour_value, settings.hour),
                    onDecrease = { onHourChange(-1) },
                    onIncrease = { onHourChange(1) },
                    canDecrease = settings.hour > ReminderSettings.FIRST_HOUR,
                    canIncrease = settings.hour < ReminderSettings.LAST_HOUR,
                    decreaseLabel = stringResource(R.string.reminder_earlier),
                    increaseLabel = stringResource(R.string.reminder_later),
                )
            }
        }
        val problem = when {
            denied -> stringResource(R.string.reminder_permission_denied)
            blocked -> stringResource(R.string.reminder_notifications_off)
            else -> null
        }
        problem?.let { ErrorText(it, Modifier.padding(start = MenuRowTextStart, end = 16.dp, bottom = 12.dp)) }
        RowDivider()
        // After two refusals Android stops asking, so the phone's settings are the only way back; they
        // are also where she can silence the reminder or the icon dot without turning it off here.
        MenuRow(
            icon = AppIcons.Phone,
            label = stringResource(R.string.reminder_open_system_settings),
            showArrow = true,
            onClick = { context.startActivity(ReminderNotifications.systemSettingsIntent(context)) },
        )
        Text(
            stringResource(R.string.reminder_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.muted,
            modifier = Modifier.padding(start = MenuRowTextStart, end = 16.dp, bottom = 16.dp),
        )
    }
}
