package br.vendas.app.di

import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.ResourceText
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** ViewModels get their texts from the app's resources. Unit tests pass TestTexts instead. */
@Module
@InstallIn(SingletonComponent::class)
interface TextModule {
    @Binds
    fun bindAppText(text: ResourceText): AppText
}
