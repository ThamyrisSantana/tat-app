# Tests

Read this when a task adds or runs tests, or asks what has been verified.

## Kinds of tests

| Kind | Where | How to run | Runs in the cloud? |
|---|---|---|---|
| Unit (JUnit 4, 123 tests) | `src/test` of each module: `core/domain` (rules), `core/data`, `core/crash`, `core/ui`, `core/updates`, `core/reminders`, `feature/notices`, `feature/purchases`, `feature/products` | `./gradlew.bat testDebugUnitTest :core:domain:test` | No (Android SDK download is blocked); CI and the owner's PC |
| UI (Compose + Hilt on demo data, 25 tests, each also running the accessibility checks) | `android/app/src/androidTest`: `AppFlowTest` (19, demo mode, including `everyMainScreenPassesTheAccessibilityChecks`) and `OfflineFlowTest` (6, the app as if connected to Supabase, with a sync status and a queue of unsent writes the test sets) | CI job "UI tests (emulator)": an API 34 emulator on GitHub's runner (`HiltTestRunner` sets the app to pt-BR). `AppFlowTest.screenshot(name)` saves a PNG of the screen; CI uploads them as the `ui-screenshots` artifact of the run (Início with and without the bell's dot, Avisos), a way to see a screen without a phone. Also on her phone with USB debugging (the debug build is `app.tat.debug`, so it installs beside her real TAT) | No; CI on every PR (from 2026-12-04). Never an emulator on the owner's PC |
| Database (PGlite) | `supabase/tests` | `npm test` | Yes |
| Performance (Macrobenchmark 1.5.0 and the Baseline Profile generator, release build in demo mode) | `android/baselineprofile`: `BaselineProfileGenerator`, `StartupBenchmark` (cold start and customer-list scrolling, without and with the profile), journeys in `Journeys.kt` | Performance workflow on GitHub (see [build-and-release.md](build-and-release.md)) | No; never on the owner's PC |

Unit test files: `MoneyTest`, `PhoneNumbersTest`, `InstallmentPlanTest`, `PaymentAllocatorTest`, `PaymentCoverageTest`, `JoinNumbersTest`, `ReportsTest`, `SalesSnapshotTest`, `AuthStateTest`, `CartOfTest`, `UnsavedSaleTest`, `DemoEditPurchaseTest`, `DemoDeletePurchaseTest`, `SharedRuleCasesTest`, `ProductListViewModelTest`, `NewPurchaseViewModelTest`, `NewPurchaseProcessDeathTest`, `CrashScrubberTest`.

UI flows covered: dashboard and late installments, partial payment and undoing a payment, receipt, new customer (and a duplicate number), new sale from home and from a customer (with undo), creating a missing product, editing and deleting a sale without payments, Relatórios (month, year, receivables), the offline banner (with and without a saved copy, gone when the connection returns), and unsent writes (the count, and a refused one explained and discarded).

Database test files: `rls.test.mjs`, `payments.test.mjs`, `purchases.test.mjs`, `shared-cases.test.mjs`, `sync.test.mjs`, with `helpers.mjs` (which loads every file in `supabase/migrations` by name order, so a new migration is tested without registering it).

## ViewModel tests

ViewModels are tested on the JVM, without Android, with the helpers in the `:core:testing` module (`android/core/testing/src/main/java/br/vendas/app/testing/`), which every feature and `core/data` get as `testImplementation`:

- `FakeSalesRepository`: the whole `SalesRepository` in memory. Reads answer from a real `SalesSnapshot`; writes bump `changes` like the real repository. `given*` fills it before the test; `failNext` / `failAlways` make operations throw (use `IOException` for "no internet"); `calls` and `lastPurchaseInput` show what the ViewModel asked for.
- `MainDispatcherRule` (`@get:Rule`): puts one `StandardTestDispatcher` behind `Dispatchers.Main` and `AutoLoader.workDispatcher`, so nothing runs on another thread and the test decides when queued work runs (`advanceUntilIdle()`, or a Turbine `awaitItem()`). It also installs `TestTexts`.
- `TestTexts`: `AppText` without resources. A text is its id and arguments; compare with `text(R.string.x, args)`.
- Turbine (`flow.test { awaitItem() }`) for `StateFlow`/`SharedFlow`: `loader.state` goes Loading → Ready/Failed (a failure is `LoadState.Failed(text(...), ErrorKind.X)`; the shared loading rules are tested once in `:core:ui`, `AutoLoaderTest` and `ErrorKindTest`); `UserMessages.messages` carries the "Desfazer" message, whose `undo` the test runs.
- A ViewModel that reads a navigation route takes the route in an `internal` constructor (as `NewPurchaseViewModel`); the `@Inject` constructor reads it from `SavedStateHandle`, which needs Android. The internal constructor can also take a `SavedStateHandle()` (plain constructor, works on the JVM); to simulate process death, copy its values into a new handle and build a new ViewModel (`NewPurchaseProcessDeathTest`).

Each screen's test covers: loading, an error (and retry), saving, and undo where the screen offers it.

## Rules

- A rule mirrored in the app has its cases in **`shared/rule-cases/*.json`**, read by both `SharedRuleCasesTest` (Kotlin) and `shared-cases.test.mjs` (database). Add a case there, not to one side only; see `shared/rule-cases/README.md`. Today: installment plan and payment split.
- New business logic goes into `domain/` or `SalesSnapshot` with unit tests; composables only format.
- After a failure, re-run only what failed while fixing it.
- **Coverage (Kover 0.9.11, approved by the owner on 2026-12-06)**: CI measures the unit tests' line coverage. The "core" variant is `domain/` and `data/` without `data/supabase` and `data/local` (adapters checked by the database tests); `koverVerifyCore` fails the PR when core drops below `coreMinCoverage` in `app/build.gradle.kts`. Generated code (Hilt, Room, `R`, `BuildConfig`) and `@Composable`/`@Preview` functions are left out. `scripts/coverage-report.mjs` prints core, domain, data, ui and whole-app numbers in the job summary and writes the README badge; the HTML report is the `coverage` artifact. First measure (2026-12-06): core 71.6% (domain 98.0%, data 27.4% with the adapters), ui 17.9%, whole app 30.7%; the minimum is 71. Target 80% for core: raise the minimum when tests are added, never lower it. Every module applies Kover (convention plugins) and `:app` merges them (`kover(project(...))`), so the numbers cover all modules; Each module defines the "core" and "full" report variants ("full", the whole app, replaced the old "debug" report because `:core:domain` is a JVM module without a debug build). Locally: `./gradlew.bat koverHtmlReportFull koverVerifyCore`.
- CI (`.github/workflows/ci.yml`, details in [build-and-release.md](build-and-release.md)) runs the unit tests, lint, the release build, the database tests and the checks job. A red check means not ready.

## Not yet checked on a phone

From 0.8.1 onward (all still unchecked in 0.11.0): picker X, compact calendar, partial installments, return from background, `ConfirmDialog`, payment texts, the paid-off celebration, the split of an extra payment (after migration 6), editing a sale, deleting a sale (after migration 8), sending the receipt to the customer's chat, the discard-sale question, the bottom-sheet pickers, the year view in Relatórios, the sale being typed after Android closes the app, and a crash report reaching Sentry without personal data. New in 0.10.0: sales and payments saved offline and sent later (the unsent banner, the sign-out warning), the bigger touch targets and TalkBack names from the accessibility fixes, and the daily charge reminder (permission prompt on Android 13+, arrives at the hour with the app closed, after a restart, nothing when nobody is due). New in 0.11.0: deleting a product (one never sold goes, one in a sale shows the message), the Google error box under the button, the payment amount cards, a failed refresh keeps the data with the "Não deu para atualizar" bar, the "Sem internet" and "Isso não está mais aqui" screens. New in 0.11.1: the "Atualização disponível" line (only from a Play track), "Apagar produto" off for a sold product, the Avisos screen (bell dot on Início, a tap on the notification opens it, opening it clears the icon dot) and the "Notificações do TAT no celular" link in Ajustes. New in 0.12.0 (after migration 12): interest on a sale in installments ("Juros sobre o total" in Nova venda, the amount it adds, the Produtos and Juros lines on the sale and receipt, "Juros nas vendas a prazo" in Relatórios). TalkBack and large fonts are untested.

## Gaps (from the quality review, tests 5.5/10)

- ViewModel tests cover Produtos and Nova venda only (PR B of the pleno plan). The other ViewModels still need theirs; `DashboardViewModel` and `RootViewModel` first need `SettingsRepository` behind an interface, and `OfflineFirstRepository` is tested only for offline writes (`OfflineFirstRepositoryTest`, on `FakeSalesRemote` and `FakeSalesDao` from `testing/OfflineFakes.kt`: saved offline and sent later, a lost answer recorded once, refusals, undo, delete and edit of a queued sale, sign-out); the queue's own rules are tested in `PendingQueueTest` (order, retry, a write sent twice recorded once, refusal blocking the rest, undo, surviving a restart) and `PendingWritesTest` (how queued writes show, stable installment ids, the text format).
