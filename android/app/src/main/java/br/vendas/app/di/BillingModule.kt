package br.vendas.app.di

import android.content.Context
import br.vendas.app.billing.BillingSource
import br.vendas.app.billing.NoBilling
import br.vendas.app.billing.RevenueCatBilling
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The store behind the TAT Pro screen; none in demo mode or without a RevenueCat key. UI tests replace this module. */
@Module
@InstallIn(SingletonComponent::class)
object BillingModule {

    @Provides
    @Singleton
    fun provideBillingSource(config: AppConfig, @ApplicationContext context: Context): BillingSource =
        if (config.isDemo || config.revenueCatKey.isBlank()) NoBilling() else RevenueCatBilling(context, config.revenueCatKey)
}
