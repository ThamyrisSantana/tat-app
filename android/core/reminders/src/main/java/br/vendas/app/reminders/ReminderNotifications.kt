package br.vendas.app.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import br.vendas.app.core.reminders.R
import br.vendas.app.domain.DailyReminder

/**
 * The reminder notification. It holds counts and totals only, never a customer's name, and stays
 * hidden on the lock screen (VISIBILITY_PRIVATE): the phone may be on a shop counter.
 */
object ReminderNotifications {
    const val CHANNEL_ID = "charge_reminders"
    const val NOTIFICATION_ID = 1001

    /** "2 clientes vencem hoje (R$ 120,00) · 1 cliente em atraso (R$ 40,00)". */
    fun text(context: Context, reminder: DailyReminder): String {
        val resources = context.resources
        val parts = buildList {
            if (reminder.dueTodayCustomers > 0) {
                add(
                    resources.getQuantityString(
                        R.plurals.reminder_due_today,
                        reminder.dueTodayCustomers,
                        reminder.dueTodayCustomers,
                        reminder.dueTodayAmount.format(),
                    ),
                )
            }
            if (reminder.overdueCustomers > 0) {
                add(
                    resources.getQuantityString(
                        R.plurals.reminder_overdue,
                        reminder.overdueCustomers,
                        reminder.overdueCustomers,
                        reminder.overdueAmount.format(),
                    ),
                )
            }
        }
        return parts.joinToString(context.getString(R.string.reminder_separator))
    }

    fun show(context: Context, reminder: DailyReminder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.reminder_channel_name))
                .setDescription(context.getString(R.string.reminder_channel_description))
                .build(),
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val body = text(context, reminder)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(context.getString(R.string.reminder_notification_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    /**
     * Takes the reminder away, and with it the dot on the app icon. Called when the app comes to the
     * front: by then she is looking at the same list, and the app has no screen to mark it as read.
     */
    fun dismiss(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** The phone's notification settings for TAT, where she can turn them on or off. */
    fun systemSettingsIntent(context: Context): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}
