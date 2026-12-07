package br.vendas.app.reminders

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** The daily charge reminder: off until the seller turns it on, at 9 by default. */
data class ReminderSettings(val enabled: Boolean = false, val hour: Int = DEFAULT_HOUR) {
    companion object {
        const val DEFAULT_HOUR = 9
        const val FIRST_HOUR = 6
        const val LAST_HOUR = 21
    }
}

/** Where the reminder choice is kept. A phone setting, not the shop's: each phone chooses. */
interface ReminderStore {
    fun load(): ReminderSettings

    fun save(settings: ReminderSettings)

    /** The day the last reminder was shown, so a change of hour never shows a second one that day. */
    var lastShownOn: LocalDate?
}

class PreferencesReminderStore @Inject constructor(@ApplicationContext context: Context) : ReminderStore {
    private val preferences = context.getSharedPreferences("reminder_settings", Context.MODE_PRIVATE)

    override fun load() = ReminderSettings(
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        hour = preferences.getInt(KEY_HOUR, ReminderSettings.DEFAULT_HOUR),
    )

    override fun save(settings: ReminderSettings) {
        preferences.edit().putBoolean(KEY_ENABLED, settings.enabled).putInt(KEY_HOUR, settings.hour).apply()
    }

    override var lastShownOn: LocalDate?
        get() = preferences.getString(KEY_LAST_SHOWN, null)?.let(LocalDate::parse)
        set(value) {
            preferences.edit().putString(KEY_LAST_SHOWN, value?.toString()).apply()
        }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_HOUR = "hour"
        const val KEY_LAST_SHOWN = "last_shown_on"
    }
}

/** Turns the reminder on and off and keeps the background job in line with the choice. */
@Singleton
class ReminderSettingsRepository @Inject constructor(
    private val store: ReminderStore,
    private val scheduler: ReminderScheduler,
) {
    private val _settings = MutableStateFlow(store.load())
    val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        update(_settings.value.copy(enabled = enabled))
    }

    fun setHour(hour: Int) {
        update(_settings.value.copy(hour = hour.coerceIn(ReminderSettings.FIRST_HOUR, ReminderSettings.LAST_HOUR)))
    }

    /**
     * Called when someone signs in: puts the job back if it is on (it is cancelled on sign-out)
     * without moving one that is already waiting.
     */
    fun ensureScheduled() {
        val current = _settings.value
        if (current.enabled) scheduler.schedule(current.hour, replace = false)
    }

    /** On sign-out: no reminders for a phone with nobody signed in. The choice is kept for next time. */
    fun stop() {
        scheduler.cancel()
    }

    private fun update(new: ReminderSettings) {
        val old = _settings.value
        if (new == old) return
        store.save(new)
        _settings.value = new
        when {
            new.enabled -> scheduler.schedule(new.hour, replace = true)
            // A new hour while off waits for the switch; only turning off cancels.
            old.enabled -> scheduler.cancel()
        }
    }
}
