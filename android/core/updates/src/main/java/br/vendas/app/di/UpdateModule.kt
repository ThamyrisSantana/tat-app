package br.vendas.app.di

import android.content.Context
import br.vendas.app.updates.PlayUpdateSource
import br.vendas.app.updates.UpdateSource
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Google Play's update service, asked by the "Atualização disponível" banner. */
@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {

    @Provides
    @Singleton
    fun provideAppUpdateManager(@ApplicationContext context: Context): AppUpdateManager = AppUpdateManagerFactory.create(context)

    /** A new one for each ViewModel, since it holds that ViewModel's download listener. */
    @Provides
    fun provideUpdateSource(manager: AppUpdateManager): UpdateSource = PlayUpdateSource(manager)
}
