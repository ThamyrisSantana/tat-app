package br.vendas.app.reminders

import android.content.Context
import br.vendas.app.domain.DailyReminder
import br.vendas.app.domain.Money
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** One daily reminder as the "Avisos" screen lists it: the day it came and what it said. */
data class ReminderEntry(val day: LocalDate, val reminder: DailyReminder, val read: Boolean = false)

/** Where the received reminders are kept. On the phone only, like the reminder setting. */
interface ReminderInboxStore {
    fun load(): List<ReminderEntry>

    fun save(entries: List<ReminderEntry>)
}

/**
 * The reminders the phone has shown, newest first, so the seller can see them again in "Avisos"
 * and mark them read. Opening that screen marks them all read; that is also what clears the
 * notification and the dot on the app icon. Counts and amounts only, never a customer's name.
 */
@Singleton
class ReminderInbox @Inject constructor(private val store: ReminderInboxStore) {
    private val _entries = MutableStateFlow(store.load())
    val entries: StateFlow<List<ReminderEntry>> = _entries.asStateFlow()

    /** Keeps the reminder shown on [day], unread. A second one on the same day replaces the first. */
    fun add(day: LocalDate, reminder: DailyReminder) = update { entries ->
        (listOf(ReminderEntry(day, reminder)) + entries.filterNot { it.day == day })
            .sortedByDescending { it.day }
            .take(MAX_ENTRIES)
    }

    fun markAllRead() = update { entries ->
        if (entries.all { it.read }) entries else entries.map { it.copy(read = true) }
    }

    /** On sign-out and account deletion: the reminders belong to the shop that was signed in. */
    fun clear() = update { emptyList() }

    @Synchronized
    private fun update(change: (List<ReminderEntry>) -> List<ReminderEntry>) {
        val old = _entries.value
        val new = change(old)
        if (new == old) return
        store.save(new)
        _entries.value = new
    }

    companion object {
        /** About a month of mornings: enough to look back, small enough for SharedPreferences. */
        const val MAX_ENTRIES = 30
    }
}

class PreferencesReminderInboxStore @Inject constructor(@ApplicationContext context: Context) : ReminderInboxStore {
    private val preferences = context.getSharedPreferences("reminder_inbox", Context.MODE_PRIVATE)

    override fun load(): List<ReminderEntry> =
        preferences.getString(KEY_ENTRIES, null).orEmpty().lines().mapNotNull(ReminderEntryCodec::decode)

    override fun save(entries: List<ReminderEntry>) {
        preferences.edit().putString(KEY_ENTRIES, entries.joinToString("\n", transform = ReminderEntryCodec::encode)).apply()
    }

    private companion object {
        const val KEY_ENTRIES = "entries"
    }
}

/** One entry per line: "2026-12-08;1;6666;0;0;false" (day, due today: customers and cents, late: same, read). */
internal object ReminderEntryCodec {
    private const val FIELDS = 6

    fun encode(entry: ReminderEntry): String = with(entry.reminder) {
        listOf(entry.day, dueTodayCustomers, dueTodayAmount.cents, overdueCustomers, overdueAmount.cents, entry.read)
            .joinToString(";")
    }

    /** A line it cannot read is left out rather than failing the whole list. */
    fun decode(line: String): ReminderEntry? {
        val fields = line.split(";")
        if (fields.size != FIELDS) return null
        val (day, dueCount, dueCents, lateCount, lateCents) = fields
        return runCatching {
            ReminderEntry(
                day = LocalDate.parse(day),
                reminder = DailyReminder(
                    dueTodayCustomers = dueCount.toInt(),
                    dueTodayAmount = Money(dueCents.toLong()),
                    overdueCustomers = lateCount.toInt(),
                    overdueAmount = Money(lateCents.toLong()),
                ),
                read = fields.last().toBooleanStrict(),
            )
        }.getOrNull()
    }
}
