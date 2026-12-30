package br.vendas.app

import br.vendas.app.data.AuthGateway
import br.vendas.app.data.PlanRemote
import br.vendas.app.data.SalesRepository
import br.vendas.app.data.ShopRemote
import br.vendas.app.data.demo.DemoAuthGateway
import br.vendas.app.data.demo.DemoPlanRemote
import br.vendas.app.data.demo.DemoRepository
import br.vendas.app.data.demo.DemoShopRemote
import br.vendas.app.di.AppConfig
import br.vendas.app.di.DataModule
import br.vendas.app.di.PlanModule
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.time.Clock
import javax.inject.Singleton

/**
 * UI tests never reach Supabase, even when local.properties points the debug build
 * at a real project: sign-in and the shop come from the demo versions.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DataModule::class, PlanModule::class])
object TestDataModule {

    @Provides
    @Singleton
    fun provideAuthGateway(): AuthGateway = DemoAuthGateway()

    @Provides
    @Singleton
    fun provideShopRemote(): ShopRemote = DemoShopRemote()
}

/** Everything open, as while Pro is off. A module of its own so PlanFlowTest can swap it for a free plan. */
@Module
@InstallIn(SingletonComponent::class)
object OpenPlanModule {

    @Provides
    @Singleton
    fun providePlanRemote(): PlanRemote = DemoPlanRemote()
}

/**
 * Demo mode on the sample data, a fresh copy for each test. A plain @InstallIn module
 * (not @TestInstallIn) so a test class can swap it out with @UninstallModules, as
 * OfflineFlowTest does.
 */
@Module
@InstallIn(SingletonComponent::class)
object SampleDataModule {

    @Provides
    @Singleton
    fun provideAppConfig(): AppConfig = AppConfig(isDemo = true)

    @Provides
    @Singleton
    fun provideSalesRepository(clock: Clock): SalesRepository = DemoRepository(clock)
}
