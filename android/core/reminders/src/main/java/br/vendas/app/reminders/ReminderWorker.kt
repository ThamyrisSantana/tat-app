package br.vendas.app.reminders

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.delayUntilNextReminder
import br.vendas.app.domain.today
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Runs the daily reminder job. Behind an interface so settings can be tested without WorkManager. */
interface ReminderScheduler {
    /** [replace] moves a job already waiting to the new [hour]; otherwise one already waiting is kept. */
    fun schedule(hour: Int, replace: Boolean)

    fun cancel()
}

/**
 * Once a day at the chosen hour, tells the seller how many customers have an installment due
 * today and how many are late (docs/adr/0013-daily-reminders.md). It reads the copy of the data
 * on the phone, so it works offline, and shows nothing when nobody is due or late.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun salesRepository(): SalesRepository

        fun authGateway(): AuthGateway

        fun reminderStore(): ReminderStore

        fun reminderInbox(): ReminderInbox

        fun clock(): Clock
    }

    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        val store = dependencies.reminderStore()
        val day = dependencies.clock().today()
        if (!shouldShow(store, dependencies.authGateway(), day)) return Result.success()

        val open = runCatching { dependencies.salesRepository().openInstallmentsDueUntil(day) }
        open.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        val reminder = open.getOrNull()?.let { DailyReminder.from(it, day) }
        if (reminder != null && !reminder.isEmpty) {
            // Kept for "Avisos" first, so the notification never points to a list without it.
            dependencies.reminderInbox().add(day, reminder)
            ReminderNotifications.show(applicationContext, reminder)
            store.lastShownOn = day
        }
        // No copy on the phone and no connection: try again a little later.
        return if (reminder == null) Result.retry() else Result.success()
    }

    /** On, not shown yet today, notifications allowed and someone signed in. */
    private suspend fun shouldShow(store: ReminderStore, auth: AuthGateway, day: LocalDate): Boolean {
        val ready = store.load().enabled && store.lastShownOn != day &&
            NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
        if (!ready) return false
        // The session is restored in the background when the app was closed; wait for it briefly.
        val state = withTimeoutOrNull(AUTH_WAIT_MS) { auth.state.first { it != AuthState.LOADING } }
        return state == AuthState.SIGNED_IN
    }

    private companion object {
        const val AUTH_WAIT_MS = 15_000L
    }
}

class WorkManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : ReminderScheduler {

    override fun schedule(hour: Int, replace: Boolean) {
        // The hour the seller chose is on the phone's own clock, so the phone's time zone.
        val delay = delayUntilNextReminder(ZonedDateTime.now(clock.withZone(ZoneId.systemDefault())), hour)
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        // CANCEL_AND_REENQUEUE starts the count again from the new hour; KEEP leaves a waiting job alone.
        val policy = if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        ReminderNotifications.dismiss(context)
    }

    private companion object {
        const val WORK_NAME = "daily-charge-reminder"
    }
}
