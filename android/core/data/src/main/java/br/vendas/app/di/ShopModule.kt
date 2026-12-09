package br.vendas.app.di

import br.vendas.app.data.PreferencesShopSettingsStore
import br.vendas.app.data.ShopSettingsStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Where the phone keeps its copy of the shop. Unit tests pass a store in memory instead. */
@Module
@InstallIn(SingletonComponent::class)
interface ShopModule {
    @Binds
    fun bindShopSettingsStore(store: PreferencesShopSettingsStore): ShopSettingsStore
}
