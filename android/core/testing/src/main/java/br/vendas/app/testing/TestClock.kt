package br.vendas.app.testing

import br.vendas.app.domain.SHOP_ZONE
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

/** The day unit tests run on, whatever the real date. Tests build their dates around it. */
val TEST_TODAY: LocalDate = LocalDate.of(2026, 12, 8)

/** A clock stopped at noon of [date] in the shop's time zone, to pass where code takes a Clock. */
fun fixedClock(date: LocalDate = TEST_TODAY): Clock =
    Clock.fixed(date.atTime(LocalTime.NOON).atZone(SHOP_ZONE).toInstant(), SHOP_ZONE)
