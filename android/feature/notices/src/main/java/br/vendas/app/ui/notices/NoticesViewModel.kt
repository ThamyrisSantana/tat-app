package br.vendas.app.ui.notices

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import br.vendas.app.reminders.ReminderInbox
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject

/** Clears the reminder notification and the dot on the app icon. An interface so tests need no Android. */
fun interface ReminderDismisser {
    fun dismiss()
}

/**
 * "Avisos": the reminders this phone received, newest first. They live on the phone, so there is
 * nothing to load from the server. Each time the screen shows, everything is marked read; the
 * ones that were unread keep a "Novo" tag while she stays here.
 */
@HiltViewModel
class NoticesViewModel @Inject constructor(
    private val inbox: ReminderInbox,
    private val dismisser: ReminderDismisser,
) : ViewModel() {
    val entries = inbox.entries

    /** Days whose reminder was unread when she opened the screen. */
    var newDays by mutableStateOf(emptySet<LocalDate>())
        private set

    fun markRead() {
        val unread = inbox.entries.value.filterNot { it.read }.map { it.day }
        if (unread.isNotEmpty()) newDays = newDays + unread
        inbox.markAllRead()
        dismisser.dismiss()
    }
}
