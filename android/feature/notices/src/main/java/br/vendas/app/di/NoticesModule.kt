package br.vendas.app.di

import android.content.Context
import br.vendas.app.reminders.ReminderNotifications
import br.vendas.app.ui.notices.ReminderDismisser
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object NoticesModule {

    @Provides
    fun provideReminderDismisser(@ApplicationContext context: Context): ReminderDismisser =
        ReminderDismisser { ReminderNotifications.dismiss(context) }
}
