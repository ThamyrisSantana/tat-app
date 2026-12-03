# TAT: project context for Claude Code

This file is the working context for the TAT project: what the app is, what has been decided, how the code is organised, how to work on it, and everything still to do. Read it before starting any task. `README.md` has the setup steps (Supabase, Google sign-in, release key); this file does not repeat them.

Last updated: 2026-12-01, app version 0.8.3 (versionCode 27).

---

## 1. Product

**TAT** is an Android "crediário digital" for self-employed sellers (mostly women selling to friends and neighbours on credit). The seller records customers, what each one bought, the installments still owed, and the payments received, and sends payment reminders and receipts over WhatsApp.

- Brand line on the login screen: "Você cuida das clientes. O TAT cuida do negócio."
- The person using the app is the **seller**. Her **customers** never use the app.
- First users: a small group of sellers known to the owner, through a Play Store closed test.
- Business model (planned, phase 3): monthly subscription through Google Play Billing, with a free tier (for example, up to 10 customers). Price and limits are not decided yet.
- Phase 2 (planned): a WhatsApp bot that registers a purchase from a message. The database already has its tables (see section 5).
- It is **sale on credit, not a loan**. Store texts and Play Console answers must make that clear, because Google is strict with lending apps.

### Fixed identifiers (never change)

| What | Value |
|---|---|
| App name everywhere | `TAT` |
| applicationId | `app.tat` (the Play Store identity; changing it makes a different app) |
| Kotlin package | `br.vendas.app` (internal, users never see it) |
| Repository | `github.com/ThamyrisSantana/tat-app` (**public**) |
| Working branch | `feature/payments-reports-redesign` (not merged into `master` yet) |
| Local folder | `C:\Users\thamy\projetos\vendas-app` |

---

## 2. Features and screens

UI language: pt-BR by default, plus English (follows the phone's language). Money is always shown as BRL (`R$ 1.234,56`).

| Screen | What it does |
|---|---|
| **Entrar / Criar conta** (`ui/login`) | Email and password, or **Continuar com Google** (Credential Manager, no browser). The Google option is at the top of the form, above the "ou entre com e-mail" divider. Sign-up confirms the email with a **6-digit code**, and password reset also uses a code. Codes are used instead of links. |
| **Primeiro acesso** (`ui/settings/ShopSetupScreen`) | A new account names its shop (WhatsApp optional) before anything else. |
| **Início / Dashboard** (`ui/dashboard`) | Violet hero card with the total to receive, a bar split into overdue, next 7 days and later, and overdue and upcoming installments. Opens "A receber". |
| **Clientes** (`ui/customers/CustomerListScreen`) | List with the amount owed (overdue in red). Search by name or number, sort by name or amount, pull to refresh, "overdue only" filter. |
| **Cliente** (`CustomerDetailScreen`) | Total owed, status (up to date or late), next due date. Buttons: Registrar pagamento, Cobrar (WhatsApp reminder), Nova compra. Tabs: Parcelas, Compras, Pagos. |
| **Novo/Editar cliente** (`CustomerFormScreen`) | Name and WhatsApp are required; the number must be unique. Removing a customer hides her and keeps her history. |
| **Nova venda / compra** (`ui/purchases/NewPurchaseScreen`) | Customer picker and product picker (dialogs with an X at the top right, product can be created inline), quantities, date, cash or 2 to 24 installments, first due date, installment preview. Save stays disabled with a hint until nothing is missing. |
| **Compra** (`PurchaseDetailScreen`) | Violet card with one bar per installment, items, installments (a partly paid one shows what is left plus "Pago X de Y"), Comprovante, Outro valor, the payments for this purchase, Editar compra, Cancelar compra and Apagar venda. |
| **Editar compra** (`NewPurchaseScreen` with `NewPurchaseRoute(purchaseId = …)`) | The new-sale screen filled with the purchase. Without payments everything can change; with payments only the date and the note (see business rules). |
| **Pagamento** (`ui/payments/PaymentSheet`) | Bottom sheet: amount (suggested or other), date, note. Snackbar "Pagamento registrado · Desfazer". When a payment pays a purchase off, a celebration plays (see section 8). |
| **Comprovante** (`ui/receipt`) | Receipt image. "Enviar para <nome>" opens the customer's own chat with the image attached (WhatsApp Business first, then WhatsApp; without either it falls back to the share sheet). "Outro app" shares with any app and "Salvar imagem" saves to the gallery. |
| **A receber** (`ui/receivables`) | What is owed per month, overdue items, and the next ones. Reachable from the dashboard and from Relatórios. |
| **Relatórios** (`ui/reports`) | Per month: amount sold, amount received, average ticket, charts, and an "A receber" row. |
| **Produtos** (`ui/products`) | Name and price. Products are deactivated, never deleted. A new price does not change past sales. The dialog state lives in the ViewModel. |
| **Ajustes** (`ui/settings`) | Shop name and WhatsApp (stored on the server), Trocar senha / Criar senha (Google-only accounts can create one), sign out, delete account. |
| **Demo mode** | Without Supabase settings the app runs on in-memory sample data, with no login and a banner. The UI tests use it. |

The add button sits in the same place on every main screen (bottom right, extended FAB): Dashboard shows "Nova venda", Clientes "Novo cliente", Produtos "Novo produto".

### Business rules (source of truth: database functions)

- **Installments**: total divided by count, rounded down to the cent; the last installment takes the difference. Due dates fall on the same day in following months, clamped to the end of shorter months. The first due date defaults to one month after the purchase. 2 to 24 installments. `domain/InstallmentPlan.kt` mirrors `public.create_purchase`.
- **Payments** (decided 2026-12-01, migration `20261201000000_spread_extra_payment.sql`):
  1. What is due now is paid in full, in order: the chosen installment, or without one the oldest open installment, then every installment already overdue on the payment date. A smaller payment leaves the installment partly open.
  2. Whatever is left is **split equally over the future installments**, so all of them get smaller. An installment that needs less than its share is settled and the others share the rest. Cents that do not divide go to the earliest ones.
  - Order: chosen installment first, then due date, purchase order, installment number.
  - A payment can never exceed what is open.
  - `domain/PaymentAllocator.kt` mirrors `public.register_payment` (used for the sheet preview and demo mode). Tests: `PaymentAllocatorTest` and `supabase/tests/payments.test.mjs` check the same cases.
  - Payment rows describe the result, e.g. "Pagou parcela 2 e R$ 15,00 dividido entre as parcelas 3 a 5".
- **Undo / delete payment**: the installments it paid go back to open (`public.delete_payment`).
- **Cancel purchase**: kept but excluded from balances (`public.cancel_purchase`).
- **Delete purchase** (migration `20261204000000_delete_purchase.sql`): `public.delete_purchase` removes the sale for good, with its items and installments, for a sale recorded by mistake. Like cancelling, a sale with any amount paid cannot be deleted until its payments are removed. A canceled sale can be deleted. A bot message that created the sale keeps existing, without the link. The app asks with a `ConfirmDialog` ("Apagar para sempre") that names the amount and the customer and points to Cancelar compra for keeping a record. Tests: `supabase/tests/purchases.test.mjs`, `DemoDeletePurchaseTest`.
- **Edit purchase** (decided 2026-12-03, migration `20261203000000_edit_purchase.sql`): with nothing paid, `public.update_purchase` replaces customer, items, payment plan, date and note and makes the installments again with the create rule. Items already in the sale keep the price they were sold for (even if the product changed price or was deactivated); added products take today's price. With any amount paid, only `public.update_purchase_details` (date and note) works; to change the rest, remove the payments first, as with cancelling. Canceled purchases cannot be edited. Tests: `supabase/tests/purchases.test.mjs`, `DemoEditPurchaseTest`, `CartOfTest`.
- **Balances**: the `customer_balances` view, plus `SalesSnapshot.customerBalances(today)` on the phone, cached per day.

---

## 3. Technology

| Part | Choice |
|---|---|
| Language / UI | Kotlin 2.4, Jetpack Compose (BOM 2026.11.01), Material 3 with a custom theme |
| Build | AGP 9.5, compileSdk/targetSdk 37, minSdk 26, R8 on in release, `localeFilters` pt + en |
| Navigation | Navigation Compose 2.10 with type-safe `@Serializable` routes (`ui/navigation/Routes.kt`) |
| DI | Hilt (`di/`), which picks the demo or Supabase implementation |
| Local data | Room (offline copy) + an in-memory `SalesSnapshot` cache |
| Backend | Supabase (Postgres, Auth, RLS) through supabase-kt 3.9 (postgrest, auth) and Ktor |
| Google sign-in | `androidx.credentials` + `googleid` (`GetSignInWithGoogleOption` with a nonce), then `signInWith(IDToken)` |
| Tests | JUnit 4 unit tests (`app/src/test`), Compose UI tests with Hilt on demo data (`app/src/androidTest`, **never run yet**), database tests on PGlite (`supabase/tests`: `rls.test.mjs` for access rules, `payments.test.mjs` for the payment split, shared setup in `helpers.mjs`; run with `npm test`) |
| Fonts | Sora (titles, amounts) and Inter (text) |

### Code layout (`android/app/src/main/java/br/vendas/app/`)

```
domain/      Money, PhoneNumbers, InstallmentPlan, PaymentAllocator, Reports, Models (pure Kotlin, unit tested)
data/        SalesRepository (interface), OfflineFirstRepository, SalesSnapshot (indexes + shared rules),
             SettingsRepository (shop), AuthGateway
  local/     Room database and DAOs
  supabase/  remote data source, SupabaseAuthGateway
  demo/      DemoRepository (in-memory data, demo mode)
di/          Hilt modules
ui/          VendasApp.kt (RootViewModel, auth gate, navigation, FAB, snackbar, offline banner)
  common/    AppText (strings outside composables), Formatting, Errors (friendlyError), LoadState/AutoLoader,
             UserMessages (snackbar bus), WhatsApp, DateField (DateChip + compact CalendarDialog)
  design/    Components (buttons, panels, rows, pills, tabs, dialog parts, AddButton), ConfirmDialog,
             Charts, AppIcons
  theme/     Theme.kt: AppColors tokens, typography, shapes
  <area>/    one package per screen area, each with Screen + @HiltViewModel
```

### Data flow

- **Reads** come from Room, kept in memory after the first load. They are refreshed from Supabase when older than 15 seconds, after every change, and on pull to refresh. Screens build their data off the main thread (`AutoLoader` on `Dispatchers.Default`).
- **Offline**: the saved copy is shown, with a red banner giving the last update time. Writes need internet.
- **Writes** go to Supabase first (RPC functions for purchases and payments), then the local copy is refreshed.
- **Sign out** deletes the local copy. The copy records its owner account and is wiped if a different account signs in.
- **Auth state**: `SupabaseAuthGateway.nextAuthState` keeps the last known state while Supabase reports `Initializing`. Supabase does this every time the app goes to the background; treating it as "loading" used to tear down all screens. This was fixed in 0.8.2.

---

## 4. Design system

- Brand colours:

  | Role | Colour |
  |---|---|
  | Main | violet `#6A3CF5` |
  | Accent | orange `#FF7A2F` |
  | Ink and dark buttons | deep navy `#15112B` |
  | Background | lilac-grey canvas with white cards |

- The app is always light, regardless of the phone's dark mode. Brand sources are in `design/` (SVGs, font licences).
- **Use tokens only** (`AppTheme.colors.*`, `AppTheme.type.*`). Never write `Color(0x…)` or `Color.White` in a screen. Notable tokens:
  - `inverseCard` (violet), `onInverseCard`, `onInverseMuted`, `onInverseTrack`
  - `danger*`, `success*`, `warning*`, `info*`
  - `muted`, `faint`, `track`
- **Patterns**:
  - Pill buttons: `PrimaryButton` (violet, `dark` = navy, `danger` = red) and `SecondaryButton` (white).
  - `Panel` cards, `ListRow`, `StatusPill`, `PillTabs` and `SegmentedChoice` (accessible as Tab and RadioButton), `AddButton` for the FAB.
  - **Confirmations** ("are you sure?") use `ConfirmDialog`: icon in a tinted circle, centred title and text, full-width pill buttons with the action on top. Do not use Material `AlertDialog` for them.
  - **Form and picker dialogs** use `DialogTitle(text, onClose)` (X at the top right), `DialogConfirmButton` (violet; `busy` shows a spinner; `danger` makes it red) and `DialogDismissButton` (grey).
  - Any save button shows loading and disabled states.
- **Accessibility**: every clickable has a `role`, selections use `selectable`, touch targets are at least 48dp, text contrast meets WCAG AA, headings use `semantics { heading() }`, and icon buttons have `contentDescription`.

---

## 5. Supabase / database

- Project region: São Paulo. The app holds only the URL and the **anon key** (in `android/local.properties`, not committed). Every table has RLS by `owner_id`.
- Migrations, in `supabase/migrations/`, run in order:
  1. `20261125000000_initial_schema.sql`: customers, products, purchases, purchase_items, installments, payments, `customer_balances` view, `create_purchase`, `register_payment`, `cancel_purchase`, bot tables.
  2. `20261126000000_flexible_payments.sql`: payment_allocations, partial payments, `delete_payment`.
  3. `20261127000000_per_seller_data.sql`: `owner_id` on every row, RLS per seller, composite foreign keys.
  4. `20261129000000_drop_single_column_foreign_keys.sql`: fixes PGRST201.
  5. `20261130000000_shops_and_account_deletion.sql`: `shops` table and `delete_my_account()`.
  6. `20261201000000_spread_extra_payment.sql`: `register_payment` splits extra money over the future installments. **Must be run in the Supabase SQL Editor**; until then the server keeps the old rule while the app's preview shows the new one.
  7. `20261203000000_edit_purchase.sql`: `update_purchase` and `update_purchase_details` for editing a sale. **Must be run in the Supabase SQL Editor** before the app version that edits sales.
  8. `20261204000000_delete_purchase.sql`: `delete_purchase` for deleting a sale, and the bot-message link to a sale becomes `on delete set null`. **Must be run in the Supabase SQL Editor** before the app version that deletes sales.
- Bot tables (`authorized_senders`, `whatsapp_messages`, `bot_conversations`): RLS on, no policies, so only the service role can reach them.
- Auth settings:
  - Sign-ups on, Confirm email on, OTP length 6, minimum password 8 recommended.
  - Google provider on with the Web client ID and secret.
  - Email templates can only be edited after custom SMTP is set up (pending).
- Google Cloud project (OAuth): a Web client (its ID goes in `local.properties` as `google.webClientId`) and an Android client for `app.tat` with the debug SHA-1 `22:4D:8C:10:AF:55:2B:F4:C9:2E:FE:A7:41:46:72:AE:4E:25:14:7B`. Still needed: Android clients for the upload key and the Play App Signing key.

---

## 6. How to work on this project

### Rules from the owner

- **Language**: everything code-related is in English (code, comments, commits, branches, PRs, repo docs). Chat with the owner in **Portuguese (pt-BR)**. User-facing texts stay in pt-BR (`res/values/strings.xml`) with English in `res/values-en/strings.xml`; every new text goes into both files, and counts use `<plurals>`.
- **Commits**: small and atomic, Conventional Commits style (`feat(ui): …`, `fix(auth): …`, `chore: bump version to x.y.z`), ending with the Co-Authored-By line. Push after committing. Each release bumps `versionCode`/`versionName` in `android/app/build.gradle.kts` in its own commit.
- **Never run the Android emulator**: the machine has about 6 GB of RAM and it freezes. To test, build the release APK, copy it to `dist/vendas-<version>.apk` (git-ignored) and send it to the owner, who installs it on her phone. Play Protect may need "Mais detalhes → Instalar mesmo assim".
- **Gradle on this machine**: run `./gradlew.bat --stop` before a build, run one build at a time, and run long builds in the background. If you get "Failed to store cache entry", add `--no-build-cache`. The usual check is `./gradlew.bat testDebugUnitTest lintRelease assembleRelease --no-build-cache`.
- **CI**: `.github/workflows/ci.yml` runs the same check (unit tests, lint, release build in demo mode) and the database tests (`supabase/tests`, `npm test`) on every push to `master` or `feature/**` and on every pull request to `master`. It needs no secrets. A red check means the change is not ready.
- **CD**: `.github/workflows/release.yml` (run by hand from `master`) builds the signed `.aab` from repository secrets and sends it to Google Play (`internal` track and `draft` status by default). Secrets and one-time setup: `docs/SETUP.md`, "Publishing from GitHub". Bump `versionCode` before each run.
- **Security**:
  - Never ask for or handle the Supabase service_role key, the DB password, the Google client secret or keystore passwords. The owner types those herself.
  - Never commit `local.properties`, keys, `.jks` files or DB backups; the repo is public.
  - Never send the owner's personal data to external services.
  - Ask before downloading packages or files.
- Verify release APK signing with `apksigner verify --print-certs` (build-tools at `%LOCALAPPDATA%\Dados de Aplicativos\Android\Sdk\build-tools\37.0.0`). Until the release key exists, release builds are signed with the debug key.

### Code conventions

- One `@HiltViewModel` per screen; the screen observes `loader` (`AutoLoader`/`LoadState`). Errors go through `friendlyError(e)`; messages go through `UserMessages` (with optional undo).
- Business rules live in `domain/` or `SalesSnapshot` as pure functions with unit tests. Composables only format.
- Imports are sorted ktlint-style with no fully qualified names inline. Dates use `formatFull/formatShort/formatLong` (locale-aware); money uses `Money.format()`.
- Lint must report no errors. Avoid `LocalContext.getString` in composables (use `stringResource`) and `Locale.getDefault()` in composition (use `LocalLocale.current.platformLocale`).

---

## 7. Release history (short)

| Version | What changed |
|---|---|
| 0.2.x – 0.6.x | Core app, TAT brand, "TAT 2.0" redesign, offline copy, receipts, reports, receivables |
| 0.7.0 | Self-service sign-up, password reset by code, shop setup, account deletion, applicationId `app.tat` |
| 0.7.1 – 0.7.2 | Google sign-in, with Google first on the login screen and clear setup errors |
| 0.7.3 | Change or create the password in Ajustes |
| 0.7.4 | Consistent add buttons, dialog buttons and save states; "A receber" in Relatórios |
| 0.8.0 | Performance (in-memory cache, off-main-thread loading, smaller APK) and i18n (pt-BR + en) |
| 0.8.1 | Picker X button, compact calendar, partial installments show what is left, accessibility roles, contrast, colour tokens, SalesSnapshot tests (37 unit tests) |
| 0.8.2 | Keeps the screens when the app comes back from the background, `ConfirmDialog`, payment rows say what was paid, paid-off celebration (section 8) |
| 0.8.3 (current) | Extra payment split equally over future installments (DB migration 6 + app mirror), grouped payment descriptions, updated payment explainer (section 8) |

---

## 8. Latest releases

The current version is **0.8.3** (versionCode 27), on branch `feature/payments-reports-redesign`, pushed. The APK is `dist/vendas-0.8.3.apk` (git-ignored).

### 0.8.3: extra payment split over future installments (owner's decision, 2026-12-01)

| Change | Where |
|---|---|
| **New payment rule** (see "Business rules" in section 2). What is due now (the chosen or oldest installment, plus every overdue one) is paid in full. The rest is split equally over the future installments. | `supabase/migrations/20261201000000_spread_extra_payment.sql` (`register_payment`); app mirror `domain/PaymentAllocator.kt` (now takes `paidOn`); callers `PaymentSheet` (preview) and `DemoRepository` |
| **Tests for the rule**, the same cases in both places: exact amount, less than due, one future installment, equal split, leftover cents, chosen installment, an installment needing less than its share, overdue first, paying everything | `supabase/tests/payments.test.mjs` (10 checks; shared setup moved to `helpers.mjs`), `PaymentAllocatorTest` (11 tests) |
| **Payment rows group what was split**: "Pagou parcela 2 e R$ 15,00 dividido entre as parcelas 3 a 5", and "parcelas 1 e 2" for several whole ones | `ui/payments/PaymentCoverageText.kt` (`joinNumbers`, tested in `JoinNumbersTest`) |
| **The payment sheet explains the new rule** (`pay_explainer`, pt-BR and en) | `res/values*/strings.xml` |

Verified: 51 unit tests and all database tests pass, lint reports no errors, and the release build succeeds.

**Pending**: the owner must run the migration in the Supabase SQL Editor; until then the server keeps the old rule while the app's preview shows the new one. Not yet checked on a phone. Payments made before the change keep their old allocation.

### 0.8.2: owner's feedback round

| Change | Where |
|---|---|
| **The app no longer reloads after a short trip to another app** (the in-progress sale and the current screen are kept). Cause: Supabase sets `SessionStatus.Initializing` in `onStop`; it is now ignored after the first answer. | `SupabaseAuthGateway.nextAuthState`; tests in `test/.../data/supabase/AuthStateTest.kt` |
| **New `ConfirmDialog`** in the app's style, used for removing a payment (2 places), cancelling a purchase, removing a customer and deleting the account. | `ui/design/ConfirmDialog.kt` |
| **The payment row says what the payment paid**: "Pagou parcela 2 e R$ 7,50 da parcela 3" instead of "2 parcelas". | `Payment.coverage()` in `domain/Models.kt`, `ui/payments/PaymentCoverageText.kt`; tests in `PaymentCoverageTest` |
| **Celebration when a payment pays a purchase off**: the check pops in, confetti falls, the phone gives a haptic confirmation, and the card reads "Compra quitada! Ana terminou de pagar R$ 82,50." It closes after about 3 seconds or on a tap. | `ui/payments/PaidOffCelebration.kt`, `SalesSnapshot.purchasesSettledBy()` (tested) |

Verified at the time: 45 unit tests, lint and the release build. Not yet checked on a phone.

Not covered by this fix: if Android kills the app's process (a long time in the background), a sale being typed is still lost, because the cart is not saved to `SavedStateHandle`.

---

## 9. Everything still to do

### 9.1 Waiting on the owner

1. **Run migration 6** (`20261201000000_spread_extra_payment.sql`) in the Supabase SQL Editor. Without it the new payment rule only shows in the preview.
2. **Run migration 7** (`20261203000000_edit_purchase.sql`) in the Supabase SQL Editor before installing the build that edits sales.
2. **Run migration 8** (`20261204000000_delete_purchase.sql`) in the Supabase SQL Editor before installing the build that deletes sales.
3. **Start the top items of the quality review** (9.3, items 1 to 3)?
4. **Permission to download the npm package `subset-font`** to shrink the Inter font (saves about 300 KB).
5. **Subscription model**: price, free trial and free-tier limits.

### 9.2 Launch checklist

Tracked at https://claude.ai/artifact/GyP4C71RrSJoNAd1Y37KHU; that page is the source of truth for what is ticked.

**Done:**
- applicationId
- sign-up, password reset, first access, shop on the server, Google sign-in
- per-seller RLS with tests, no secrets in the repo, R8
- Play subscription product
- developer account

**Phase 1: technical base**

| Task | Owner | Notes |
|---|---|---|
| Create the release (upload) key | owner | Then I configure it and she adds its SHA-1 as a new Google Android client |
| Turn on Play App Signing | owner | |
| Build `.aab` for the store | Claude | |
| Nightly DB backup to a private place | Claude | Never the public repo |
| Custom SMTP with own domain + Resend, then the code-based email templates from the README | both | Required before the closed test; without it, sign-up and password reset emails don't work for other people |
| Watch Supabase usage | owner | Move to Pro (US$ 25/month) with the first subscribers or above 70% of a limit |

**Phase 2: account**

| Task | Owner | Notes |
|---|---|---|
| Finish Supabase setup | owner | Migration 5, sign-ups on, confirm email on (verify it was done) |
| Account-deletion web page | Claude | Together with the privacy page, on GitHub Pages |
| Google Android clients for the upload key and the Play signing key | both | |

**Phase 3: subscription** (Google Play Billing, Google keeps 15%)

| Task | Owner |
|---|---|
| Define price, trial and limits | owner |
| Payments profile and bank account in Play Console | owner |
| Check MEI or CNPJ with an accountant | owner |
| Plans and subscriptions tables | Claude |
| Server function that verifies each purchase with Google | Claude |
| Real-time developer notifications (Google Cloud) | both |
| Plan limits enforced in the DB through RLS | Claude |
| Plans, trial and restore-purchase screens, with a pending-payment notice | Claude |

**Phase 4: security and LGPD** (the seller is the data controller, TAT is the processor)

| Task | Owner |
|---|---|
| Money tables changed only through DB functions (revoke direct insert/update/delete) | Claude |
| 2FA on Supabase, GitHub and Play Console | owner |
| GitHub secret scanning and Dependabot alerts (needs her OK) | Claude |
| Privacy policy (Claude drafts, owner reviews) | both |
| Terms of use, accepted at sign-up | both |
| Data export and delete | Claude |
| Crash reporting (Sentry or Crashlytics) | Claude |
| Leaked-password protection (Supabase Pro) | owner, optional |

**Phase 5: scale and polish**

| Task | Owner | Notes |
|---|---|---|
| Incremental sync | Claude | Today everything is downloaded on each refresh |
| Design round 3 | Claude | Products, product form, Relatórios, Ajustes, error and notice screens |
| Customer and product pickers as bottom sheets | Claude | Optional |
| Record sales offline | Claude | Optional |
| Run the UI tests on a real phone or Firebase Test Lab | both | |
| Merge `feature/payments-reports-redesign` into `master` | Claude | After phone tests, with her OK |

**Phase 6: Play Store**

| Task | Owner | Notes |
|---|---|---|
| 12 testers in a closed test for 14 days in a row | owner | Mandatory for new personal accounts |
| Store graphics | Claude | Icon 512×512, feature graphic 1024×500, 4 to 8 screenshots |
| Short and full descriptions, Business category | both | Claude writes, owner reviews |
| Publish the privacy and account-deletion pages | Claude | |
| Play Console forms | both | Data safety, content rating, audience, ads |
| Make clear it is credit sales, not lending | both | |
| Submit: closed test, then production | owner | |

### 9.3 Code quality review

Full document: https://claude.ai/artifact/3tLfPP3gjw1hwoSGo6eat6. Overall grade **7/10**.

| Area | Grade |
|---|---|
| Security | 8 |
| Performance | 8 |
| Accessibility | 7 |
| Design system | 7 |
| Code quality | 7 |
| Componentisation | 6.5 |
| Tests | 5.5 |
| SEO | N/A (it becomes the Play Store listing and the web pages) |

Improvements in priority order:

1. CI on GitHub Actions: unit tests, lint, assemble and the Supabase RLS tests on every push and PR.
2. ViewModel and repository unit tests (fake `SalesRepository`, coroutines test).
3. ktlint or detekt, enforced in CI.
4. Run the 14+ UI tests (USB phone or Firebase Test Lab).
5. Split big ViewModels and screens (NewPurchaseScreen, PurchaseDetailScreen, CustomerDetailScreen) into smaller composables and files.
6. One generic picker component, and a single due-date formatter.
7. Typography tokens: remove inline `fontSize`/`copy(...)` from screens.
8. TalkBack and large-font testing on a phone.
9. Incremental sync (same as phase 5).
10. Subset the Inter font (needs the download permission).
11. Security items: revoke direct writes on the money tables, 2FA, GitHub alerts.
12. SEO/ASO: store listing text and the privacy and deletion pages.

### 9.4 Known gaps and small follow-ups

- A sale being typed is lost if Android kills the process (save the cart in `SavedStateHandle`).
- No phone testing from 0.7.3 onward beyond what the owner tried. 0.8.1 to 0.8.3 still need a check on the phone: picker X, compact calendar, partial installments, return from background, the new dialog, the payment text, the celebration and the split of an extra payment (after running migration 6).
- README sections "What the app does" and "Design" should mention the newer screens (Relatórios, A receber, Comprovante) and `ConfirmDialog` the next time docs are touched.
