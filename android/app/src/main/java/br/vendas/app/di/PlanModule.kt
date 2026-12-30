package br.vendas.app.di

import br.vendas.app.data.PlanRemote
import br.vendas.app.data.demo.DemoPlanRemote
import br.vendas.app.data.supabase.SupabasePlanRemote
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import java.time.Clock
import javax.inject.Provider
import javax.inject.Singleton

/** Where the account's plan comes from. UI tests replace this module. */
@Module
@InstallIn(SingletonComponent::class)
object PlanModule {

    @Provides
    @Singleton
    fun providePlanRemote(config: AppConfig, client: Provider<SupabaseClient>, clock: Clock): PlanRemote =
        if (config.isDemo) DemoPlanRemote() else SupabasePlanRemote(client.get(), clock)
}
