# 0002. Money as whole cents, never floating point

- **Status:** Accepted
- **Date:** 2026-11-25 (recorded 2026-12-07)

## Context

Sellers split sales into installments and receive partial payments. A `Double` cannot hold 0.10 exactly, so sums of many installments drift by a cent, and "R$ 0,01 still owed" on a paid-off sale breaks trust in the app. Installment plans also create remainders: R$ 100,00 in 3 installments does not divide evenly.

## Options

1. **`Double` everywhere**. Good: simple. Bad: rounding drift; comparisons like "is this paid?" need tolerances.
2. **`BigDecimal` in the app**. Good: exact. Bad: easy to mix scales and rounding modes; heavier to use in every screen and test.
3. **A `Money` value class over a `Long` count of cents in the app, and `numeric(10, 2)` in Postgres**. Good: exact sums, cheap, impossible to mix up with a plain number. Bad: conversion at the edges (typing, formatting, JSON).

## Decision

Option 3. `domain/Money.kt` is an inline value class holding cents; it parses what the seller types ("1.234,56", "R$ 60") and formats as "R$ 1.234,56". The database uses exact `numeric(10, 2)` columns.

## Consequences

- Division rules are explicit: an installment is the total divided by the count, rounded down to the cent, and the last one takes the difference; cents left after splitting an extra payment go to the earliest installments ([business-rules.md](../../.claude/docs/business-rules.md)).
- `Money` is the only type for amounts in `domain/`, `data/` and the UI; conversion happens once, at parsing and at the database edge (`fromBigDecimal`, `toBigDecimal`).
- The same cases run on both sides ([0003](0003-money-rules-in-sql.md)), so a rounding difference between Kotlin and SQL fails a test.
