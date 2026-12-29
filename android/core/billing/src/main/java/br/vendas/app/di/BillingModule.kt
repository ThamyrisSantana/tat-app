package br.vendas.app.di

import br.vendas.app.billing.BillingSource
import br.vendas.app.billing.NoBilling
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The store behind the TAT Pro screen. No store is connected yet, so nothing can be bought. */
@Module
@InstallIn(SingletonComponent::class)
object BillingModule {

    @Provides
    @Singleton
    fun provideBillingSource(): BillingSource = NoBilling()
}
