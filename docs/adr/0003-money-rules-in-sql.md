# 0003. Money changes go through SQL functions; the app mirrors them with shared test cases

- **Status:** Accepted
- **Date:** 2026-11-25, shared cases added 2026-12-04 (recorded 2026-12-07)

## Context

Recording a payment touches several rows: the payment, its allocations, and each installment it pays (in full or in part). If the app wrote these rows one by one, a dropped connection could leave a payment without its allocations, and two app versions could split the same payment differently. At the same time, the app has to show what a payment will do before it is saved (the preview), and demo mode has no server at all.

## Options

1. **Rules only in the app**, writing rows through the REST API. Good: one language. Bad: no transaction across rows; old app versions keep old rules; anyone with the anon key could write inconsistent rows.
2. **Rules only in SQL**, the app calls a function and shows the result. Good: one source of truth, one transaction. Bad: no preview before saving, no demo mode.
3. **Rules in SQL functions as the source of truth, mirrored in pure Kotlin for preview and demo, with the same test cases run against both.**

## Decision

Option 3. Purchases and payments are created, changed and deleted through functions such as `create_purchase`, `register_payment`, `update_purchase` and `delete_purchase`, each one transaction. The app's mirrors (`domain/InstallmentPlan.kt`, `domain/PaymentAllocator.kt`, `DemoRepository`) are used for previews and demo mode only.

## Consequences

- The cases live once, in `shared/rule-cases/*.json`, and run in Kotlin (`SharedRuleCasesTest`) and in Postgres (`shared-cases.test.mjs` on PGlite). A rule changed on one side only fails CI.
- A rule change is a new migration plus the mirror plus the cases (`tat-db-change` skill), and the owner must run the migration before installing the build that needs it.
- Until a migration runs on the server, the server keeps the old rule while the preview shows the new one; `database.md` tracks which migrations have run.
- Still to do: revoke direct insert/update/delete on the money tables, so the functions become the only way in.

## Updates

- 2026-12-08: done in migration 13 ([ADR 0019](0019-money-writes-only-through-functions.md)): sellers can only read the money tables, and the functions are the only way to write them.
