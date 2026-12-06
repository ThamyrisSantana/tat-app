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
| Backend | Supabase (Postgres, Auth, RLS) through supabase-kt 3.9 (postgrest, auth) and Ktor |
| Google sign-in | `androidx.credentials` + `googleid` (`GetSignInWithGoogleOption` with a nonce), then `signInWith(IDToken)` |
| Fonts | Sora (titles, amounts) and Inter (text) |

## Code layout (`android/app/src/main/java/br/vendas/app/`)

```
domain/      Money, PhoneNumbers, InstallmentPlan, PaymentAllocator, Reports, Models (pure Kotlin, unit tested)
data/        SalesRepository (interface), OfflineFirstRepository, SalesSnapshot (indexes + shared rules),
             SettingsRepository (shop), AuthGateway
  local/     Room database and DAOs
  supabase/  remote data source, SupabaseAuthGateway
  demo/      DemoRepository (in-memory data, demo mode)
di/          Hilt modules
ui/          VendasApp.kt (auth gate, navigation, FAB, snackbar, offline banner), RootViewModel.kt
  common/    AppText (strings outside composables), Formatting, Errors (friendlyError), LoadState/AutoLoader,
             LoadStates (LoadingBox, ErrorBox, EmptyBox, LoadStateContent),
             UserMessages (snackbar bus), WhatsApp, DateField (DateChip + compact CalendarDialog)
  design/    Shapes, Layout (headers, panels, links), Cards (hero, KPI, status pill), Buttons, DialogParts,
             Choices (pill tabs, segmented choice, stepper), Rows (list rows, avatar, notes), ConfirmDialog,
             Charts, AppIcons
  theme/     Theme.kt: AppColors tokens, typography, shapes
  navigation/ Routes.kt
  <area>/    one package per screen area (login, dashboard, customers, purchases, payments, receipt,
             receivables, reports, products, settings), each with <Name>Screen.kt + <Name>ViewModel.kt
```

A new repository operation goes into `SalesRepository`, then `OfflineFirstRepository` (Supabase RPC, then refresh), and `DemoRepository` (in-memory mirror of the SQL rule).

## Data flow

- **Reads** come from Room, kept in memory after the first load. They are refreshed from Supabase when older than 15 seconds, after every change, and on pull to refresh.
- **Incremental sync** (migration 9): a refresh asks only for rows whose `updated_at` is after the saved cursor (the latest server change time in the copy, minus a 10-minute margin for transactions that committed late) and for `deleted_rows` lines, and merges them with `SalesSnapshot.withChanges` (`data/SyncChanges.kt`, unit tested in `SyncChangesTest`). A sale comes with its items and installments, so any change to them moves the sale. Everything is downloaded instead when the copy is new, on pull to refresh, once a day, and when the server lacks migration 9 (the incremental query fails and the app falls back). The cursor and the last full download time live in `sync_info` (Room version 4).
- Screens build their data off the main thread (`AutoLoader` on `Dispatchers.Default`).
- **Offline**: the saved copy is shown, with a red banner giving the last update time. Writes need internet.
- **Writes** go to Supabase first (RPC functions for purchases and payments), then the local copy is refreshed.
- **Sign out** deletes the local copy. The copy records its owner account and is wiped if a different account signs in.

## Auth state

`SupabaseAuthGateway.nextAuthState` keeps the last known state while Supabase reports `Initializing`. Supabase does this every time the app goes to the background (`onStop`); treating it as "loading" used to tear down all screens (fixed in 0.8.2, tests in `AuthStateTest`).

Known gap: if Android kills the process (long time in the background), a sale being typed is lost, because the cart is not saved to `SavedStateHandle`.

## WhatsApp

`ui/common/WhatsApp.kt` opens chats and shares images. A chat for a number tries WhatsApp Business first, then WhatsApp, then the system share sheet. The chat id comes from `PhoneNumbers` in `domain/`.

## Code conventions

- One `@HiltViewModel` per screen; the screen observes `loader` (`AutoLoader`/`LoadState`).
- Errors go through `friendlyError(e)`; messages through `UserMessages` (with optional undo).
- Business rules live in `domain/` or `SalesSnapshot` as pure functions with unit tests. Composables only format.
- Style is checked by ktlint (`android/.editorconfig`, `scripts/ktlint.sh`): imports sorted with java/javax/kotlin last, no fully qualified names inline.
- Every ViewModel lives in its own `<Name>ViewModel.kt`, next to its screen, so it can be read and unit tested without the UI. Keep files small enough to read in one go: a screen file stays under 300 lines, with its pieces in `<Name>Parts.kt` / `<Name>Forms.kt` files (as `PurchasePickers.kt`, `PurchaseDetailParts.kt`, `LoginParts.kt`). Pieces get `@Preview` functions fed with the demo data (`DemoRepository().snapshot()`, or a real ViewModel over `DemoAuthGateway`), never typed-in personal data. Still over 300 lines: `NewPurchaseScreen.kt`, `ReportsScreen.kt`, `VendasApp.kt`, `CustomerDetailScreen.kt`. `CustomerDetailScreen.kt` and `ReportsScreen.kt` still hold their ViewModels (to be moved).
- Dates use `formatFull/formatShort/formatLong` (locale-aware); money uses `Money.format()`.
- Lint must report no errors. In composables, use `stringResource` (not `LocalContext.getString`) and `LocalLocale.current.platformLocale` (not `Locale.getDefault()`).
