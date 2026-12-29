# Architecture decision records

Each file here records one decision that shaped TAT: the problem, the options that were on the table, what was chosen and what it costs. They are short on purpose, so a new contributor (or a reviewer) can learn why the app looks the way it does without reading the whole history.

Every PR that changes an important decision about business rules, technology or architecture updates these records (owner's rule, 2026-12-07; the `tat-adr` skill has the steps). An accepted record is not rewritten: when a decision changes, a new record supersedes it and the old one only gets its status changed; when only a consequence changes, the old record gets a dated line under **Updates**. Use [`template.md`](template.md) for a new record and number it after the last one.

| # | Decision | Status |
|---|---|---|
| [0001](0001-supabase-backend.md) | Supabase (Postgres, Auth, RLS) as the backend | Accepted |
| [0002](0002-money-in-cents.md) | Money as whole cents, never floating point | Accepted |
| [0003](0003-money-rules-in-sql.md) | Money changes go through SQL functions; the app mirrors them with shared test cases | Accepted |
| [0004](0004-row-level-security-per-seller.md) | Each seller's data is isolated by Row Level Security | Accepted |
| [0005](0005-offline-first-reads.md) | Reads come from a local copy; writes need internet | Accepted for reads; writes superseded by 0009 |
| [0006](0006-incremental-sync.md) | Incremental sync with a time cursor and a deleted-rows log | Accepted |
| [0007](0007-demo-mode-repository.md) | Demo mode as a full in-memory repository | Accepted |
| [0008](0008-crash-reports-without-personal-data.md) | Crash reports with Sentry, personal data removed on the phone | Accepted |
| [0009](0009-offline-writes.md) | Sales and payments are saved offline and sent later, exactly once | Accepted |
| [0010](0010-write-rate-limits.md) | Per-seller write limits counted in the database | Accepted |
| [0011](0011-nightly-backups.md) | Nightly encrypted backups with a restore drill, in a private repository | Accepted |
| [0012](0012-measured-performance.md) | Performance measured in CI (Macrobenchmark, APK size, Compose stability), with a Baseline Profile | Accepted |
| [0013](0013-daily-reminders.md) | Daily charge reminder built on the phone from the local copy, with WorkManager | Accepted |
| [0014](0014-modules.md) | The app is split into core and feature modules, with convention plugins | Accepted |
| [0015](0015-screen-states.md) | One way to show loading, errors and empty screens on every screen | Accepted |
| [0016](0016-delete-unsold-products.md) | A product never sold can be deleted; a sold one is only turned off | Accepted |
| [0017](0017-in-app-updates.md) | "Atualização disponível" through Google Play In-App Updates (flexible flow) | Accepted |
| [0018](0018-interest-on-installments.md) | Interest on a sale in installments, as a percent of the total | Accepted |
| [0019](0019-money-writes-only-through-functions.md) | Money tables are written only by the database functions | Accepted |
| [0020](0020-injected-clock-and-texts.md) | "Today" (`Clock`) and translated texts (`AppText`) are injected, not global | Accepted |
| [0021](0021-forget-a-customer-and-export.md) | A customer can be anonymised for good; the seller exports her data as spreadsheets | Accepted |
| [0022](0022-services-in-the-catalog.md) | Services share the catalog with products; every text is gender-neutral | Accepted |
| [0023](0023-component-catalog.md) | Design system previews feed a Showkase catalog app and Roborazzi screenshot tests | Accepted |
| [0024](0024-removed-customers-who-owe.md) | A removed customer who still owes stays in the lists until paid off | Accepted |
| [0025](0025-free-and-pro-plans.md) | Free and Pro plans, verified on the server and enforced in the database | Proposed |
