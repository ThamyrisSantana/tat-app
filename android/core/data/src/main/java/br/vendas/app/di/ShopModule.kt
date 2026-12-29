package br.vendas.app.di

import br.vendas.app.data.PlanStore
import br.vendas.app.data.PreferencesPlanStore
import br.vendas.app.data.PreferencesShopSettingsStore
import br.vendas.app.data.ShopSettingsStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Where the phone keeps its copies of the shop and of the plan. Unit tests pass stores in memory instead. */
@Module
@InstallIn(SingletonComponent::class)
interface ShopModule {
    @Binds
    fun bindShopSettingsStore(store: PreferencesShopSettingsStore): ShopSettingsStore

    @Binds
    fun bindPlanStore(store: PreferencesPlanStore): PlanStore
}
