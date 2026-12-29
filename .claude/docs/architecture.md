# Architecture and code

Read this when a task touches Kotlin code: packages, ViewModels, repositories, data flow, offline behaviour or auth. Short code conventions also live in [`android/CLAUDE.md`](../../android/CLAUDE.md), which loads by itself when you work under `android/`.

## Technology

| Part | Choice |
|---|---|
| Language / UI | Kotlin 2.4, Jetpack Compose (BOM 2026.11.01), Material 3 with a custom theme |
| Build | AGP 9.5, compileSdk/targetSdk 37, minSdk 26, R8 on in release, `localeFilters` pt + en |
| Navigation | Navigation Compose 2.10 with type-safe `@Serializable` routes (`ui/navigation/Routes.kt`) |
| DI | Hilt (`di/`), which picks the demo or Supabase implementation |
| Local data | Room (offline copy) + an in-memory `SalesSnapshot` cache |
| Background work | WorkManager 2.12 (`SendPendingWorker` sends unsent sales and payments; `ReminderWorker` shows the daily charge reminder) |
| Backend | Supabase (Postgres, Auth, RLS) through supabase-kt 3.9 (postgrest, auth) and Ktor |
| Google sign-in | `androidx.credentials` + `googleid` (`GetSignInWithGoogleOption` with a nonce), then `signInWith(IDToken)` |
| Fonts | Sora (titles, amounts) and Inter (text) |
| App updates | Google Play In-App Updates (`com.google.android.play:app-update` 2.1.0), flexible flow, in `:core:updates` ([ADR 0017](../../docs/adr/0017-in-app-updates.md)) |
| Selling TAT Pro | RevenueCat (`com.revenuecat.purchases:purchases` 11.12, Play Billing 9.2), in `:core:billing`; only in builds with its public key, and never started while Pro is off ([ADR 0025](../../docs/adr/0025-free-and-pro-plans.md)) |
| Crash reports | Sentry (`sentry-android-core` 8.67), only in builds with a DSN, without personal data (see below) |
| Startup | Baseline Profile in `app/src/release/generated/baselineProfiles/` (made by `android/baselineprofile`, installed by `profileinstaller` 1.4.1 outside the Play Store); measured in CI ([ADR 0012](../../docs/adr/0012-measured-performance.md)) |

## Modules ([ADR 0014](../../docs/adr/0014-modules.md))

The Kotlin packages are the same as before the split; each package now lives in one Gradle module under `android/`:

```
app/                 VendasApplication, MainActivity, ui/VendasApp.kt (auth gate, navigation, snackbar),
                     ui/AppChrome.kt (nav bar, demo, offline and update banners), RootViewModel, di/ (DataModule, PlanModule, BillingModule)
                     (Hilt: demo or Supabase, reads BuildConfig); src/androidTest (UI tests)
core/domain/         domain/: Money, PhoneNumbers, InstallmentPlan, PaymentAllocator, Reports, DailyReminder, Models
                     (pure Kotlin JVM module, no Android)
core/data/           data/: SalesRepository (interface), OfflineFirstRepository, SalesSnapshot (indexes + shared
                     rules), SettingsRepository (shop; phone copy via ShopSettingsStore), PlanRepository
                     (free or Pro; phone copy via PlanStore), AuthGateway, PendingQueue, SendPendingWorker;
                     local/ (Room), supabase/ (remote data source, SupabaseAuthGateway), demo/ (DemoRepository);
                     di/AppConfig (build-time settings the app module fills from BuildConfig); schemas/ (Room)
core/crash/          crash/: CrashReporting (starts Sentry), CrashScrubber (removes personal data)
core/reminders/      reminders/: daily charge reminder (ReminderSettingsRepository, ReminderWorker,
                     ReminderNotifications, ReminderInbox), di/ReminderModule, the notification's icon and texts
core/updates/        updates/: "Atualização disponível" (AppUpdateViewModel asks Play on every resume, UpdateState,
                     UpdateBanner shown by AppChrome's StatusBanners), UpdateSource / PlayUpdateSource (Play behind an interface), di/UpdateModule (AppUpdateManager), its texts
core/billing/        billing/: BillingSource (prices, buy, restore, behind an interface), RevenueCatBilling (Google Play
                     through RevenueCat), NoBilling (demo, or a build without the RevenueCat key) ([ADR 0025](../../docs/adr/0025-free-and-pro-plans.md))
core/designsystem/   ui/theme/ (Theme.kt: AppColors tokens, typography, shapes; fonts in res/font) and
                     ui/design/ (Shapes, Layout, Cards, Buttons, Sheets, FormField, Choices, Rows, ConfirmDialog,
                     Charts, AppIcons), with the few texts of these components; ui/design/catalog/ holds a
                     @Preview of every component by category (fed to the catalog and the screenshot tests)
core/ui/             ui/common/ (AppText, LocalClock, Formatting, Errors (friendlyError), SignInErrors, LoadState/AutoLoader,
                     LoadStates, UserMessages, WhatsApp, DateField, TextSearch), ui/navigation/Routes.kt,
                     ui/payments/ (PaymentSheet, PaidOffCelebration, coverage text: used by two features),
                     ui/plan/ (plan name and status text, ProLockedCard, PlanLimitDialog),
                     and the app's texts (res/values/strings.xml, res/values-en/strings.xml)
core/testing/        testing/: FakeSalesRepository, OfflineFakes, MainDispatcherRule, TestTexts, TestClock (test dependency only)
feature/<area>/      ui/<area>/: login, dashboard, customers, purchases, receipt, receivables, reports, products,
                     notices, settings, plan (TAT Pro), each with <Name>Screen.kt + <Name>ViewModel.kt
catalog/             the component catalog app (Showkase over core/designsystem's previews), debug only,
                     app.tat.catalog; never part of the store app ([ADR 0023](../../docs/adr/0023-component-catalog.md))
build-logic/         convention plugins: tat.jvm.library, tat.android.library, tat.android.compose,
                     tat.android.hilt, tat.android.feature
```

Dependencies go one way: `app` → `feature/*` → `core/ui` → `core/designsystem`, `core/data`, `core/crash`; `core/data` → `core/domain`. A feature never depends on another feature: a piece two features share goes to `core/ui` (as the payment sheet) or `core/designsystem`. `internal` means "this module only".

Resources: texts live in `core/ui` (import `br.vendas.app.core.ui.R`), except the design components' own texts in `core/designsystem` (import `br.vendas.app.core.designsystem.R`, or `... as DesignR` in a file that also uses `core.ui.R`); a text name exists in one module only (`check-strings.mjs` checks). Launcher icon, window theme and `file_paths.xml` stay in `app`. `BuildConfig` exists only in `app`; values a feature needs come through `AppConfig`.

A new screen area: a `feature/<area>/build.gradle.kts` with `id("tat.android.feature")` and a namespace, an `include` in `settings.gradle.kts`, and a line in `appModules` in `app/build.gradle.kts`.

A new repository operation goes into `SalesRepository`, then `OfflineFirstRepository` (Supabase RPC, then refresh), and `DemoRepository` (in-memory mirror of the SQL rule).

## Data flow

- **Reads** come from Room, kept in memory after the first load. They are refreshed from Supabase when older than 15 seconds, after every change, and on pull to refresh.
- **Incremental sync** (migration 9): a refresh asks only for rows whose `updated_at` is after the saved cursor (the latest server change time in the copy, minus a 10-minute margin for transactions that committed late) and for `deleted_rows` lines, and merges them with `SalesSnapshot.withChanges` (`data/SyncChanges.kt`, unit tested in `SyncChangesTest`). A sale comes with its items and installments, so any change to them moves the sale. Everything is downloaded instead when the copy is new, on pull to refresh, once a day, and when the server lacks migration 9 (the incremental query fails and the app falls back). The cursor and the last full download time live in `sync_info` (Room version 4).
- Screens build their data off the main thread (`AutoLoader` on `Dispatchers.Default`).
- **Offline**: the saved copy is shown, with a red banner giving the last update time. New sales and payments still work (below); every other write needs internet.
- **New sales and payments** (offline writes, [ADR 0009](../../docs/adr/0009-offline-writes.md)): the repository makes the sale's or payment's id (`newId()`), puts it in `PendingQueue` and sends it right away when online. The queue lives in its own Room database, `outbox.db` (`data/local/Outbox.kt`), never dropped on a schema change, unlike the copy. Reads apply the queue over the copy with the shared rules in `data/SnapshotWrites.kt` (`withPending`, the same code demo mode uses), so a write shows at once; a sale in the queue gets stable installment ids (`installmentId`). Sending goes oldest first, one at a time, through `create_purchase` / `register_payment` with `p_id` (migration 10), which return the same id without recording twice when a write is sent again. A network failure, a 5xx, 401/403, 408 or 429 keeps the write and schedules `SendPendingWorker` (WorkManager, connected network, exponential backoff from 30 s); offline the save only schedules it, so it never waits for a timeout. Any other error marks the write refused and stops the queue: the banner says so and `RefusedWriteDialog` explains why and offers Descartar. A refusal of the write being saved right now is thrown to the form, as before, and the write leaves the queue. Undoing a payment still in the queue removes it (waiting for a send in progress first); a sale still in the queue can be deleted but not edited or canceled (`WaitingToBeSentException`). Signing out with writes in the queue asks first (`SignOutWithPendingDialog`), since signing out erases them. A server without migration 10 answers PGRST202 and the call goes without `p_id`, as before.
- **Room schemas**: `core/data/schemas/` keeps the exported JSON of every version of both databases (`AppDatabase` 1 to 5, `OutboxDatabase` 1) and is committed. The build writes the current one; commit it in the PR that raises a `version`. The copy is rebuilt on a version change, but `outbox.db` needs a real `Migration`, and Room checks it against these files.
- **Other writes** go to Supabase first (RPC functions), then the local copy is refreshed.
- **Sign out** deletes the local copy. The copy records its owner account and is wiped if a different account signs in.

## Plan (free or TAT Pro)

The server decides ([ADR 0025](../../docs/adr/0025-free-and-pro-plans.md)). `PlanRepository.plan` is a `Plan` from `current_plan()` plus the seller's own row in `entitlements`, refreshed at sign-in, when the app comes back and the copy is over an hour old, and on Ajustes and TAT Pro. Screens ask `plan.allows(ProFeature.X)`; `Plan.OPEN` (nothing locked, nothing shown) stands for "Pro is off" and "not known yet". The customer limit is enforced by the database only (hint `plan_limit` → `PlanLimitException`). A new Pro feature: a row in `plan_features` (migration), a `ProFeature` entry with the same key, and `ProLockedCard` where it would be.

## Auth state

`SupabaseAuthGateway.nextAuthState` keeps the last known state while Supabase reports `Initializing`. Supabase does this every time the app goes to the background (`onStop`); treating it as "loading" used to tear down all screens (fixed in 0.8.2, tests in `AuthStateTest`).

## Surviving process death

Android can kill the app while it sits in the background, then rebuild the screen when the seller comes back, keeping only what was put in the screen's `SavedStateHandle`. The new-sale screen keeps the sale being typed there (`ui/purchases/SavedSale.kt`): customer, cart (with each product's name and prices), date, installments, first due date and note, as one JSON string under `SAVED_SALE_KEY`. A String always fits in the saved-state Bundle, needs no `Parcelable` code, and can be read in a JVM unit test.

- Each field the seller changes is a `savedField` (Compose state that also writes the sale); the cart is saved by `add` and `changeQuantity`.
- On a rebuilt screen the saved sale waits in `pendingRestore` until the load finishes, then goes over what was loaded. While it waits nothing is written, so a failed load cannot erase it.
- A customer fixed by the route stays. An edited sale that has payments takes back only its date and note.
- Tests: `NewPurchaseProcessDeathTest` copies the handle's values into a new handle and builds a new ViewModel, as Android does.

Other screens keep only their route; their search fields and dialogs start empty after process death.

## Daily charge reminder

[ADR 0013](../../docs/adr/0013-daily-reminders.md). Off by default; Ajustes turns it on and picks the hour (6 to 21, default 9), kept in SharedPreferences `reminder_settings` (a phone setting, not the shop's). `ReminderSettingsRepository` saves the choice and keeps the job in line through `ReminderScheduler` (`WorkManagerReminderScheduler`: unique periodic work `daily-charge-reminder`, 24 h, first run at the next chosen hour from `delayUntilNextReminder`). `ReminderWorker` gets its dependencies through a Hilt `@EntryPoint`, waits up to 15 s for the session to be restored, reads `openInstallmentsDueUntil(today)` from the local copy (offline) and builds `DailyReminder`; it notifies only when someone is due or late, at most once a day (`lastShownOn`), and retries if there is no copy yet. The notification (channel `charge_reminders`) has counts and totals only and is `VISIBILITY_PRIVATE`; a tap opens the app. Android 13+ needs `POST_NOTIFICATIONS`, asked when she turns it on (`ReminderPanel`); refused, it stays off with a line saying why. The panel always shows a link to the phone's notification settings for TAT (`ReminderNotifications.systemSettingsIntent`, `ACTION_APP_NOTIFICATION_SETTINGS`), the only way back once Android stops asking after two refusals, and re-reads `areNotificationsEnabled()` on each resume. Each reminder shown is also kept in `ReminderInbox` (SharedPreferences `reminder_inbox`, on the phone only, newest first, one per day, at most 30, unread when added; cleared on sign-out and account deletion). The **Avisos** screen (`feature/notices`, `NoticesRoute`) lists them; each time it shows, `NoticesViewModel.markRead` marks all read and calls `ReminderNotifications.dismiss`, which takes away the notification and the launcher's icon dot. A tap on the notification opens Avisos: its intent carries `EXTRA_OPEN_INBOX` (`SINGLE_TOP | CLEAR_TOP`, so an open app gets it in `onNewIntent`), `MainActivity` passes it to `VendasApp`, which navigates. The bell on Início shows an orange dot while an entry is unread (`DashboardViewModel.unreadNotices`). Opening the app from its icon does not mark anything read. `RootViewModel` calls `ensureScheduled()` on each sign-in and `stop()` on sign-out and account deletion.

## Crash reports

`crash/CrashReporting.start` runs in `VendasApplication.onCreate` and starts Sentry only when `BuildConfig.SENTRY_DSN` is set (`sentry.dsn` in `local.properties`, or the `SENTRY_DSN` secret in `release.yml`). Demo builds, CI and the UI tests have no DSN and send nothing. Sentry's automatic start is off in the manifest (`io.sentry.auto-init`), so the options below always apply. Besides crashes and ANRs, `friendlyError` reports the unexpected errors it catches (`CrashReporting.report`, which skips coroutine cancellations).

What a report holds: exception types and stack traces, cleaned messages, app version, Android version, phone model, and breadcrumbs of app and screen state (`app.lifecycle`, `ui.lifecycle`, `device.*`, `network.event`). What it never holds, enforced by `CrashScrubber` in `beforeSend`/`beforeBreadcrumb` (tests in `CrashScrubberTest`):

- no user, install id (also as device id), IP, e-mail, device name, request or extras (`sendDefaultPii` off, `user` removed);
- no screenshots, view trees, taps, typed text, logs or sessions;
- in messages, e-mails, phone numbers and other long digit runs, quoted values, Postgres key details `=(…)`, tokens and keys, request headers and query strings are replaced, and the text is cut at 500 characters.

Customer names typed by the seller only reach a message through those patterns, so a new exception that puts personal data in its message must quote it or be covered by a new pattern and test. The privacy policy must name Sentry as a processor of these crash reports. Stack traces of release builds are obfuscated by R8. `release.yml` makes a random UUID per build, puts it in `local.properties` as `sentry.proguardUuid` (read into `BuildConfig.SENTRY_PROGUARD_UUID`, passed to `CrashReporting.start`, which sets `options.proguardUuid`), and uploads that build's `mapping.txt` to Sentry under the same UUID with `sentry-cli upload-proguard`, so Sentry shows readable stack traces. Builds made elsewhere have no UUID and stay obfuscated in Sentry.

## WhatsApp

`ui/common/WhatsApp.kt` opens chats and shares images. A chat for a number tries WhatsApp Business first, then WhatsApp, then the system share sheet. The chat id comes from `PhoneNumbers` in `domain/`.

## Code conventions

- One `@HiltViewModel` per screen; the screen observes `loader` (`AutoLoader`/`LoadState`) through `LoadStateContent`.
- Loading, errors and empty screens follow [ADR 0015](../../docs/adr/0015-screen-states.md): `LoadState.Failed` carries an `ErrorKind` (`OFFLINE`, `GONE`, `PROBLEM`, from `errorKind(e)`; build it with `failureOf(e)`); `AutoLoader` keeps data on screen when a reload fails (`Ready.refreshError`, shown as `RefreshFailedBar`) or is retried; `LoadingBox` waits 300 ms before its spinner. A form that loads by hand keeps a `LoadState.Failed?` and shows `ErrorBox`.
- "Today" and texts are injected ([ADR 0020](../../docs/adr/0020-injected-clock-and-texts.md)): a ViewModel, repository or worker takes `Clock` (Hilt gives `SHOP_CLOCK`) and calls `clock.today()`, and takes `AppText` for messages; a composable calls `today()` from `ui.common` (reads `LocalClock`, set in `MainActivity`) and `rememberAppText()` for a text built outside `stringResource`. Never `LocalDate.now()` directly.
- Errors go through `text.friendlyError(e)`; an action's error is drawn with `ErrorText`; messages go through `UserMessages` (text only; shown at the top with an X).
- Business rules live in `domain/` or `SalesSnapshot` as pure functions with unit tests. Composables only format.
- Style is checked by ktlint (`android/.editorconfig`, `scripts/ktlint.sh`): imports sorted with java/javax/kotlin last, no fully qualified names inline.
- Every ViewModel lives in its own `<Name>ViewModel.kt`, next to its screen, so it can be read and unit tested without the UI. Keep files small enough to read in one go: a screen file stays under 300 lines, with its pieces in `<Name>Parts.kt` / `<Name>Forms.kt` files (as `PurchasePickers.kt`, `NewPurchaseParts.kt`, `PurchaseDetailParts.kt`, `CustomerDetailParts.kt`, `ReportsParts.kt`, `ReceiptPaper.kt`, `LoginParts.kt`; the nav bar and banners of `VendasApp.kt` are in `AppChrome.kt`). Pieces get `@Preview` functions fed with the demo data (`DemoRepository().snapshot()`, or a real ViewModel over `DemoAuthGateway`), never typed-in personal data.
- Dates use `formatFull/formatShort/formatLong` (locale-aware); money uses `Money.format()`.
- Compose stability: `android/config/compose-stability.conf` (read by every module through `tat.android.compose`) treats the domain models (`br.vendas.app.domain.*`, compiled without Compose in `:core:domain`, so keep them immutable), `java.time`, Kotlin's read-only collections, `SalesSnapshot` and `TopLevel` as stable, so screens skip redrawing when their data did not change. Hand screens read-only `List`s and never change one after handing it over; build a new list instead. CI lists the remaining unstable classes in the Android job's summary.
- Lint must report no errors. In composables, use `stringResource` (not `LocalContext.getString`) and `LocalLocale.current.platformLocale` (not `Locale.getDefault()`).
