package br.vendas.app.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderSettingsRepositoryTest {

    private class MemoryStore(var saved: ReminderSettings = ReminderSettings()) : ReminderStore {
        override fun load() = saved

        override fun save(settings: ReminderSettings) {
            saved = settings
        }

        override var lastShownOn: LocalDate? = null
    }

    private class RecordingScheduler : ReminderScheduler {
        val calls = mutableListOf<String>()

        override fun schedule(hour: Int, replace: Boolean) {
            calls += if (replace) "replace@$hour" else "keep@$hour"
        }

        override fun cancel() {
            calls += "cancel"
        }
    }

    private val store = MemoryStore()
    private val scheduler = RecordingScheduler()

    @Test
    fun `off by default at nine, and nothing is scheduled`() {
        val repository = ReminderSettingsRepository(store, scheduler)
        assertEquals(ReminderSettings(enabled = false, hour = 9), repository.settings.value)
        repository.ensureScheduled()
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun `turning on saves the choice and schedules at the hour`() {
        val repository = ReminderSettingsRepository(store, scheduler)
        repository.setEnabled(true)
        assertTrue(store.saved.enabled)
        assertEquals(listOf("replace@9"), scheduler.calls)
    }

    @Test
    fun `changing the hour moves the job only while it is on`() {
        val repository = ReminderSettingsRepository(store, scheduler)
        repository.setHour(10)
        assertEquals(10, store.saved.hour)
        assertTrue(scheduler.calls.isEmpty())
        repository.setEnabled(true)
        repository.setHour(7)
        assertEquals(listOf("replace@10", "replace@7"), scheduler.calls)
    }

    @Test
    fun `the hour stays between six and twenty one`() {
        val repository = ReminderSettingsRepository(store, scheduler)
        repository.setHour(3)
        assertEquals(ReminderSettings.FIRST_HOUR, repository.settings.value.hour)
        repository.setHour(23)
        assertEquals(ReminderSettings.LAST_HOUR, repository.settings.value.hour)
    }

    @Test
    fun `turning off cancels the job`() {
        val repository = ReminderSettingsRepository(MemoryStore(ReminderSettings(enabled = true)), scheduler)
        repository.setEnabled(false)
        assertFalse(repository.settings.value.enabled)
        assertEquals(listOf("cancel"), scheduler.calls)
    }

    @Test
    fun `signing in again keeps a waiting job and sign-out cancels without forgetting the choice`() {
        val saved = MemoryStore(ReminderSettings(enabled = true, hour = 8))
        val repository = ReminderSettingsRepository(saved, scheduler)
        repository.ensureScheduled()
        repository.stop()
        assertEquals(listOf("keep@8", "cancel"), scheduler.calls)
        assertTrue(saved.saved.enabled)
    }
}
