package br.vendas.app.di

import br.vendas.app.reminders.PreferencesReminderStore
import br.vendas.app.reminders.ReminderScheduler
import br.vendas.app.reminders.ReminderStore
import br.vendas.app.reminders.WorkManagerReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The daily charge reminder: where the choice is kept and what runs it. */
@Module
@InstallIn(SingletonComponent::class)
interface ReminderModule {

    @Binds
    fun bindReminderStore(store: PreferencesReminderStore): ReminderStore

    @Binds
    fun bindReminderScheduler(scheduler: WorkManagerReminderScheduler): ReminderScheduler
}
