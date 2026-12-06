# Tests

Read this when a task adds or runs tests, or asks what has been verified.

## Kinds of tests

| Kind | Where | How to run | Runs in the cloud? |
|---|---|---|---|
| Unit (JUnit 4, 66 tests) | `android/app/src/test` | `./gradlew.bat testDebugUnitTest` | No (Android SDK download is blocked); CI and the owner's PC |
| UI (Compose + Hilt on demo data, 20 tests) | `android/app/src/androidTest`: `AppFlowTest` (16, demo mode) and `OfflineFlowTest` (4, the app as if connected to Supabase, with a sync status the test sets) | CI job "UI tests (emulator)": an API 34 emulator on GitHub's runner (`HiltTestRunner` sets the app to pt-BR). Also on her phone with USB debugging (the debug build is `app.tat.debug`, so it installs beside her real TAT) | No; CI on every PR (from 2026-12-04). Never an emulator on the owner's PC |
| Database (PGlite) | `supabase/tests` | `npm test` | Yes |

Unit test files: `MoneyTest`, `PhoneNumbersTest`, `InstallmentPlanTest`, `PaymentAllocatorTest`, `PaymentCoverageTest`, `JoinNumbersTest`, `ReportsTest`, `SalesSnapshotTest`, `AuthStateTest`, `CartOfTest`, `UnsavedSaleTest`, `DemoEditPurchaseTest`, `DemoDeletePurchaseTest`, `SharedRuleCasesTest`.

UI flows covered: dashboard and late installments, partial payment and undoing a payment, receipt, new customer (and a duplicate number), new sale from home and from a customer (with undo), creating a missing product, editing and deleting a sale without payments, Relatórios (month, year, receivables), and the offline banner (with and without a saved copy, gone when the connection returns).

Database test files: `rls.test.mjs`, `payments.test.mjs`, `purchases.test.mjs`, `shared-cases.test.mjs`, `sync.test.mjs`, with `helpers.mjs` (which loads every file in `supabase/migrations` by name order, so a new migration is tested without registering it).

## Rules

- A rule mirrored in the app has its cases in **`shared/rule-cases/*.json`**, read by both `SharedRuleCasesTest` (Kotlin) and `shared-cases.test.mjs` (database). Add a case there, not to one side only; see `shared/rule-cases/README.md`. Today: installment plan and payment split.
- New business logic goes into `domain/` or `SalesSnapshot` with unit tests; composables only format.
- After a failure, re-run only what failed while fixing it.
- CI (`.github/workflows/ci.yml`, details in [build-and-release.md](build-and-release.md)) runs the unit tests, lint, the release build, the database tests and the checks job. A red check means not ready.

## Not yet checked on a phone

From 0.8.1 onward: picker X, compact calendar, partial installments, return from background, `ConfirmDialog`, payment texts, the paid-off celebration, the split of an extra payment (after migration 6), editing a sale, deleting a sale (after migration 8), sending the receipt to the customer's chat, the discard-sale question. TalkBack and large fonts are untested.

## Gaps (from the quality review, tests 5.5/10)

- No ViewModel or repository unit tests yet (fake `SalesRepository`, coroutines test).
