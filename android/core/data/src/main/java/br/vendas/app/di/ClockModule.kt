package br.vendas.app.di

import br.vendas.app.domain.SHOP_CLOCK
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/**
 * Where "today" comes from: the real clock in the shop's time zone. Unit tests pass a fixed clock
 * (fixedClock in core/testing) instead, so dates such as "overdue" do not depend on the day the test runs.
 */
@Module
@InstallIn(SingletonComponent::class)
object ClockModule {
    @Provides
    fun provideClock(): Clock = SHOP_CLOCK
}
