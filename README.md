<p align="center">
  <img src="design/brand/tat-symbol.svg" alt="TAT symbol" width="96">
</p>

<h1 align="center">TAT</h1>

<p align="center">
  <strong>Business management for self-employed professionals who sell or work on credit.</strong><br>
  Customers, installments, payments, WhatsApp reminders and receipts, in one Android app that works offline.<br>
  <em>"Você cuida das clientes. O TAT cuida do negócio."</em>
</p>

<p align="center">
  <a href="https://github.com/ThamyrisSantana/tat-app/releases/latest/download/TAT-demo.apk"><strong>⬇ Download the demo APK</strong></a><br>
  <sub>Android 8.0 or newer. Sample data, no account, nothing leaves the phone; it installs beside the store app.</sub>
</p>

<p align="center">
  <img src="docs/assets/demo-tour.gif" alt="A 30-second tour of TAT in demo mode: a new sale in 3 installments, a partial payment split over the installments, the receipt and the monthly report" width="280">
</p>

<p align="center">
  <a href="https://github.com/ThamyrisSantana/tat-app/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/ThamyrisSantana/tat-app/actions/workflows/ci.yml/badge.svg?branch=master"></a>
  <a href="https://github.com/ThamyrisSantana/tat-app/actions/workflows/ci.yml"><img alt="Unit test coverage of domain and data" src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2FThamyrisSantana%2Ftat-app%2Fbadges%2Fcoverage.json"></a>
  <a href="https://github.com/ThamyrisSantana/tat-app/actions/workflows/ci.yml"><img alt="Release APK size" src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2FThamyrisSantana%2Ftat-app%2Fbadges%2Fapk-size.json"></a>
  <img alt="Platform: Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin 2.4" src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Supabase" src="https://img.shields.io/badge/Supabase-Postgres%20%2B%20RLS-3FCF8E?logo=supabase&logoColor=white">
  <a href="https://github.com/ThamyrisSantana/tat-app/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/ThamyrisSantana/tat-app?label=release&color=6A3CF5"></a>
  <img alt="License: all rights reserved" src="https://img.shields.io/badge/license-all%20rights%20reserved-15112B">
</p>

---

**TAT: Gestão do seu negócio** is an Android app for self-employed people in Brazil who sell products or provide services on credit ("fiado" or "crediário") to regular customers: resellers, manicurists, hairdressers, builders and other small businesses. It records each customer, what they bought or hired, the installments still owed and the payments received, and sends payment reminders and receipts over WhatsApp. Customers never need to install anything.

It is **a record of credit sales, not a lending app**: TAT never lends money and charges nothing itself; a seller may record interest she adds to her own sale in installments.

The interface is in Brazilian Portuguese, with English following the phone's language. Money is always shown in reais (`R$ 1.234,56`).

### Highlights

- **Money rules in the database.** Installments and payment splitting run as PostgreSQL functions in one transaction, mirrored in pure Kotlin and checked by the same shared test cases on both sides.
- **Offline first.** The last copy is always on screen; new sales and payments are queued on the phone and sent once, never twice, when the connection returns.
- **Private by design.** Row level security isolates every account, crash reports carry no personal data, nightly encrypted backups are restored in a drill, and an account can be deleted with all of its data.
- **Measured quality.** CI runs unit, UI, accessibility and database tests, static analysis, coverage and APK size limits on every pull request; startup time is benchmarked.
- **Documented decisions.** Every major choice has an [architecture decision record](docs/adr/README.md).

### Status

Version history and notes are under [Releases](https://github.com/ThamyrisSantana/tat-app/releases); the latest one carries `TAT-demo.apk`, the app in demo mode for anyone to try. The app is in internal testing on Google Play; the public listing is coming soon.

## Contents

- [Highlights](#highlights)
- [Screenshots](#screenshots)
- [Features](#features)
- [Business rules](#business-rules)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Design system](#design-system)
- [Getting started](#getting-started)
- [Tests](#tests)
- [Performance](#performance)
- [Security and privacy](#security-and-privacy)
- [Project layout](#project-layout)
- [Roadmap](#roadmap)
- [Contact](#contact)
- [License](#license)

## Screenshots

<p align="center">
  <img src="docs/screenshots/app-1-home.png" alt="Home: total to receive, overdue and due in 7 days, and the overdue installments" width="200">
  <img src="docs/screenshots/app-2-customer.png" alt="Customer page: total owed, record a payment, send a reminder, installments" width="200">
  <img src="docs/screenshots/app-3-receipt.png" alt="Receipt to send on WhatsApp, with what was paid and what is still open" width="200">
  <img src="docs/screenshots/app-4-reports.png" alt="Monthly report: amount sold, received, average ticket and receivables" width="200">
</p>

<p align="center"><sub>The app itself in demo mode, captured on an Android emulator by <a href=".github/workflows/demo-media.yml">a CI workflow</a> (sample data, "Loja da Ana"); no real customer appears in this repository.</sub></p>

## Features

| Area | What it does |
|---|---|
| **Sign in** | E-mail and password, or **Continuar com Google** with the phone's own account picker (Credential Manager, no browser). Sign-up and password reset use a 6-digit code instead of a link. |
| **First access** | A new account names its shop (WhatsApp optional) before anything else. |
| **Dashboard** | Total to receive, a bar split into overdue, next 7 days and later, plus the overdue and upcoming installments. |
| **Customers** | Amount owed per customer (overdue in red), search by name or number, sort by name or amount, "overdue only" filter, pull to refresh. |
| **Customer page** | Total owed, status, next due date. Record a payment, send a WhatsApp reminder, start a new purchase. Tabs for installments, purchases and payments. |
| **New sale** | Customer and product pickers (a product can be created on the spot), quantities, cash or 2 to 24 installments, first due date and an installment preview. |
| **Purchase** | One bar per installment, items, partly paid installments ("Pago X de Y"), receipt, payments for this purchase, and cancel. |
| **Payment** | Suggested or custom amount, date and note, with a preview of how the money will be applied. Undo from the snackbar. A short celebration plays when a purchase is paid off. |
| **Receipt** | A receipt image to share on WhatsApp or save to the gallery. |
| **Receivables and reports** | What is owed per month; amount sold, amount received and average ticket per month, with charts. |
| **Products** | Name and price. A new price never changes past sales; products are deactivated, never deleted. |
| **Daily reminder** | Optional, at an hour she picks: one notification a day with how many customers are due today and how many are late, with the amounts (no names, hidden on the lock screen). Built on the phone from the saved copy, so it works offline ([ADR 0013](docs/adr/0013-daily-reminders.md)). |
| **Settings** | Shop name and WhatsApp (stored on the server), the daily reminder, change or create a password, sign out, delete the account and all of its data. |
| **Offline** | The last copy is always shown, with a banner saying when it was updated. New sales and payments are saved on the phone and sent by themselves when the connection returns, never twice. |
| **Demo mode** | Without Supabase settings the app runs on in-memory sample data, with no login. |

## Business rules

The database functions are the source of truth. The app mirrors them in pure Kotlin for previews and demo mode, and both sides are tested with the same cases.

- **Installments** (`public.create_purchase`, mirrored by `domain/InstallmentPlan.kt`): the total is divided by the count and rounded down to the cent; the last installment takes the difference. Due dates fall on the same day of the following months, clamped to the end of shorter months.
- **Payments** (`public.register_payment`, mirrored by `domain/PaymentAllocator.kt`):
  1. What is due now is paid first: the chosen installment (or the oldest open one) and every installment already overdue on the payment date.
  2. Anything left is **split equally over the future installments**, so all of them get smaller. Cents that do not divide go to the earliest ones.
  3. A payment can never exceed what is open. Each payment row says what it paid, for example *"Pagou parcela 2 e R$ 15,00 dividido entre as parcelas 3 a 5"*.
- **Undo** puts the paid installments back to open (`public.delete_payment`). **Cancelling a purchase** keeps it but removes it from balances (`public.cancel_purchase`).

## Tech stack

| Layer | Technology |
|---|---|
| Language | [Kotlin](https://kotlinlang.org) 2.4 |
| UI | [Jetpack Compose](https://developer.android.com/compose) (BOM 2026.11), Material 3 with a custom theme |
| Navigation | Navigation Compose 2.10 with type-safe `@Serializable` routes |
| Dependency injection | [Hilt](https://dagger.dev/hilt/) |
| Local data | [Room](https://developer.android.com/training/data-storage/room) (offline copy) plus an in-memory cache |
| Backend | [Supabase](https://supabase.com): PostgreSQL, Auth and row level security, through [supabase-kt](https://github.com/supabase-community/supabase-kt) 3.9 and Ktor |
| Google sign-in | `androidx.credentials` and Google ID (`GetSignInWithGoogleOption` with a nonce) |
| Serialization | kotlinx.serialization |
| Build | Android Gradle Plugin 9.5, compileSdk and targetSdk 37, minSdk 26, R8 in release |
| Crash reports | [Sentry](https://sentry.io) Android SDK, without personal data |
| Tests | JUnit 4, Compose UI tests with Hilt, [PGlite](https://pglite.dev) for database tests |
| Fonts | [Sora](https://fonts.google.com/specimen/Sora) and [Inter](https://rsms.me/inter/) |

## Architecture

```mermaid
flowchart LR
    subgraph Phone["Android app"]
        UI["Compose screens"] --> VM["ViewModels (Hilt)"]
        VM --> Repo["OfflineFirstRepository"]
        Repo --> Cache["SalesSnapshot (in memory)"]
        Repo --> Room[("Room: offline copy")]
        Domain["domain/: Money, InstallmentPlan, PaymentAllocator"] -.-> VM
    end
    subgraph Cloud["Supabase (São Paulo)"]
        Auth["Auth"]
        RPC["SQL functions: create_purchase, register_payment, ..."]
        DB[("PostgreSQL with RLS per seller")]
        RPC --> DB
    end
    Repo -- "writes (RPC)" --> RPC
    Repo -- "reads" --> DB
    VM -- "sign in" --> Auth
```

- **Reads** come from Room and are kept in memory after the first load. They are refreshed from Supabase when older than 15 seconds, after every change and on pull to refresh. Screens build their data off the main thread.
- **Writes** go to Supabase first, through database functions that run in one transaction, and the local copy is refreshed afterwards.
- **Offline**, the saved copy is shown with a banner. New sales and payments go into a queue in Room with an id made on the phone and are sent later by WorkManager; the database functions ignore an id they already have, so a retry never records twice. Other writes need internet and fail with a clear message.
- **Signing out** deletes the local copy, and a copy that belongs to another account is wiped before anything is shown.
- **Demo mode**: Hilt swaps in `DemoRepository` when the build has no Supabase settings.

The reasons behind these choices, with the options that were weighed and what each one costs, are in the [architecture decision records](docs/adr/README.md).

How the data is protected (threat model, per-seller write limits, nightly backups with a restore drill, account deletion) is in [docs/security.md](docs/security.md).

## Design system

<p align="center">
  <img src="docs/assets/palette.svg" alt="TAT colour palette: violet #6A3CF5, orange #FF7A2F, deep navy #15112B, white cards on a light-grey canvas, and status colours" width="100%">
</p>

The app is always light, whatever the phone's dark mode. Everything lives in the `:core:designsystem` module: `ui/theme/` (tokens) and `ui/design/` (components); screens use tokens only (`AppTheme.colors.*`, `AppTheme.type.*`) and never raw colours.

**Typography**

| Token | Font | Size | Used for |
|---|---|---|---|
| `screenTitle` | Sora SemiBold | 24 sp | Screen titles |
| `heroAmount` | Sora | 32 sp | The big amount on the violet hero card |
| `pageTitle` | Sora SemiBold | 16 sp | Card and dialog titles |
| `sectionTitle` | Sora SemiBold | 15 sp | Section headings |
| `amount` | Sora SemiBold, tabular figures | 14 sp | Money in lists |
| `overline` | Inter Medium | 12 sp | Labels above values |
| Body | Inter | | All other text |

**Shapes**: rounded corners from 10 dp to 28 dp, pill-shaped buttons, white cards on the canvas.

**Components** (`core/designsystem`, `ui/design/`)

| Component | Purpose |
|---|---|
| `PrimaryButton` / `SecondaryButton` | Pill buttons: violet, navy (`dark`) or red (`danger`); white secondary. All show loading and disabled states. |
| `Panel`, `ListRow`, `StatusPill` | Cards, list rows and status chips (up to date, overdue, due soon). |
| `PillTabs`, `SegmentedChoice` | Tabs and choices, exposed to TalkBack as tabs and radio buttons. |
| `AddButton` | The extended FAB, always bottom right: "Nova venda", "Novo cliente", "Novo produto". |
| `ConfirmDialog` | "Are you sure?" dialogs: icon in a tinted circle, centred text, full-width buttons. |
| `DialogTitle`, `DialogConfirmButton`, `DialogDismissButton` | Form and picker dialogs, with a close button at the top right. |
| `Charts`, `AppIcons` | Report charts and the icon set. |

**Accessibility**: every clickable has a role, touch targets are at least 48 dp, text contrast meets WCAG AA, headings are marked as headings, and icon buttons have content descriptions. This is checked by machine: every UI test runs Google's Accessibility Test Framework on each screen it touches (labels, touch target size, contrast), and one test walks through Início, Clientes, Relatórios, Produtos, a customer and Nova venda. Zero findings since 2026-12-07; a new one fails the pull request. The year chart's twelve bars, too narrow to tap one by one, are a single touch target with an "Abrir <mês>" TalkBack action per month.

Brand sources (symbol, wordmark, "paid" seal) are SVGs in [`design/brand/`](design/brand), converted to Android vectors by `design/svg2vd.mjs`.

## Getting started

Requirements: JDK 17 or newer (Android Studio's bundled JBR works) and the Android SDK with platform 37.

```powershell
git clone https://github.com/ThamyrisSantana/tat-app.git
cd tat-app\android
.\gradlew.bat assembleDebug
```

With no extra configuration this builds the app in **demo mode**, with sample data and no login. To connect it to your own Supabase project, turn on Google sign-in or sign release builds, follow the **[setup guide](docs/SETUP.md)**.

## Tests

| Suite | Where | Command |
|---|---|---|
| Business rules (money, installments, payment split, reports, auth state) and ViewModels | `src/test` of each module (`android/core/*`, `android/feature/*`) | `.\gradlew.bat testDebugUnitTest :core:domain:test` |
| UI flows on demo data (Compose + Hilt) | `android/app/src/androidTest` | `.\gradlew.bat :app:connectedDebugAndroidTest` |
| Database: access rules for two sellers, anonymous users and the service role; the payment split | `supabase/tests` | `npm install` then `npm test` |
| Shared cases for the installment plan and payment split, run by both the app and the database tests | `shared/rule-cases` | (part of the two suites above) |
| Texts in both languages, append-only migrations, Kotlin style (ktlint) | `scripts/` | `node scripts/check-strings.mjs`, `scripts/check-migrations.sh`, `scripts/ktlint.sh` |

The database tests run every migration on PGlite (Postgres compiled to WebAssembly), so no server is needed. The usual full check before a release is:

```powershell
.\gradlew.bat testDebugUnitTest :core:domain:test lintRelease assembleRelease
```

## Performance

Sellers use cheap phones on weak mobile data, so startup time and download size are measured, not guessed ([ADR 0012](docs/adr/0012-measured-performance.md)):

| Measure (release build, demo mode) | Without Baseline Profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to the home screen (time to initial display) | 1682 ms | 1270 ms | **−24%** |
| Customer list scrolling, typical frame (P50 CPU time) | 67.6 ms | 71.7 ms | within noise |

Measured with Macrobenchmark on the CI's Android 14 emulator (10 runs each, median) on 2026-12-07. An emulator draws in software, so the absolute numbers are slower than a phone's; before and after come from the same emulator in the same run. The [Baseline Profile](android/app/src/release/generated/baselineProfiles) is the code Android compiles ahead of time at install, recorded by [`android/baselineprofile`](android/baselineprofile) while it opens the app and scrolls the customers.

Every CI run also measures the release APK (**3.96 MB**: 3.0 MB of code after R8, 0.7 MB of resources) and fails if it grows more than 10% over `master`, and it lists the classes the Compose compiler cannot skip redrawing for.

## Security and privacy

- Every table has **row level security** by `owner_id`: a seller can only read and write her own rows, and composite foreign keys stop a sale from pointing to another seller's customer or product.
- The app holds only the Supabase URL and the public `anon` key, read from `android/local.properties`, which is never committed.
- Purchases and payments are written through database functions that run in a single transaction.
- Deleting the account removes every row of the seller and her login (`public.delete_my_account()`).
- Crash reports (Sentry) are sent only by builds with a DSN and carry no personal data: no user, IP or device name, and emails, phone numbers and quoted values are removed from messages.
- The seller is the data controller for her customers' data under the LGPD; TAT is the processor.
- [Privacy policy](https://thamyrissantana.github.io/tat-app/privacidade/) and [how to delete the account and data](https://thamyrissantana.github.io/tat-app/excluir-conta/) (pt-BR, source in `site/`).

## Project layout

```
android/                       Android app (Gradle), one module per layer and screen area (ADR 0014)
  app/                         Application, navigation host, bottom bar, Hilt wiring (di/); UI tests in src/androidTest
  core/domain/                 Pure Kotlin rules: Money, PhoneNumbers, InstallmentPlan, PaymentAllocator, Reports
  core/data/                   Repositories, SalesSnapshot, sync, Room copy, offline queue, Supabase, demo data
  core/crash/                  Crash reports (Sentry) and the scrubber that removes personal data
  core/reminders/              Daily charge reminder: settings, background job, notification
  core/designsystem/           Theme, fonts and shared components
  core/ui/                     Texts (pt-BR and English), loading and error states, routes, payment sheet
  core/testing/                Fakes and rules for unit tests
  feature/<area>/              One module per screen area: login, dashboard, customers, purchases, receipt, ...
  build-logic/                 Convention plugins with the settings every module shares
  baselineprofile/             Startup benchmarks and the Baseline Profile generator
supabase/
  migrations/                  Schema, views, RLS and SQL functions, run in name order
  tests/                       Database tests on PGlite
shared/rule-cases/             Money-rule cases run by both the app and the database tests
scripts/                       CI checks: texts in both languages, migrations, ktlint, error report
design/                        Brand SVGs and font licences
docs/                          Setup guide, screenshots and README assets
```

## Roadmap

- [x] Customers, sales, installments, payments, receipts and reports
- [x] Offline copy, demo mode, Portuguese and English
- [x] Self-service accounts, Google sign-in, per-seller data with RLS
- [x] Incremental sync and recording sales and payments offline
- [x] Daily charge reminder, crash reports without personal data, nightly backups
- [x] Automated delivery to Google Play (internal testing)
- [ ] Closed test and public listing on Google Play
- [ ] Wording for service providers as well as sellers
- [ ] Subscription through Google Play Billing, with a free tier
- [ ] WhatsApp bot that records a sale from a message (the database tables already exist)

## Contact

Questions, partnerships or support: **tat.app.contact@gmail.com**. Security problems: please report them privately as described in [SECURITY.md](SECURITY.md).

## License

Copyright © 2026 the TAT team. **All rights reserved.**

This code is published for reference only. No permission is granted to copy, modify, distribute or use it, in whole or in part, without written permission from the TAT team. See [LICENSE](LICENSE).

Third-party components keep their own licences: the Sora and Inter fonts are under the [SIL Open Font License 1.1](design/fonts), and the libraries listed in the tech stack are under the Apache License 2.0 or similar open licences.
