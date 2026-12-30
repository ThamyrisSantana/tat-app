# Security

How TAT protects the data it keeps, what it defends against, and what is still open. It is short on purpose: one page a reviewer can read in ten minutes. The decisions behind it are in [`docs/adr/`](adr/README.md); the database details in [`.claude/docs/database.md`](../.claude/docs/database.md).

**Last restore drill: 2026-12-07, passed** (see [Backups](#backups-and-the-restore-drill)).

## What we protect

| Data | Where | Who may see it |
|---|---|---|
| The seller's account (email, Google identity, password hash) | Supabase Auth (`auth.users`) | The seller |
| Her shop name and WhatsApp number | `shops` | The seller |
| Her customers' names and WhatsApp numbers, what they bought, what they owe and paid | `customers`, `purchases`, `installments`, `payments` and their child tables | The seller only. Her customers never use the app |
| A copy of the above on her phone | Room (`vendas.db`, `outbox.db`) in the app's private storage | The seller, on that phone |

Under the LGPD the seller is the **controller** of her customers' data and TAT is the **processor**. Debts are sensitive in practice: a leak can shame a customer in her neighbourhood, and a change to a balance can make the seller charge the wrong amount.

## Threat model

Who could attack, what they could try, and what stops them. "Likely" is judged for a small app on a free plan, with a public repository.

| # | Threat | Likely? | What stops it | Proved by |
|---|---|---|---|---|
| T1 | A seller (or someone with her session) reads or changes another seller's data through the public API | Medium: the API URL and anon key ship in every APK | Row Level Security on every table by `owner_id = auth.uid()`; composite foreign keys so a row cannot point at another seller's row; functions run as the caller, except the money functions, which filter by the caller themselves ([ADR 0004](adr/0004-row-level-security-per-seller.md), [ADR 0019](adr/0019-money-writes-only-through-functions.md)) | `supabase/tests/rls.test.mjs`, `money-writes.test.mjs` |
| T2 | A stolen session, a looping bug or a script floods the database with writes (cost, full disk, unusable account) | Medium | Per-seller write limits: 120 new customers, products, sales or payments a minute and 2000 a day, refused with HTTP 429 ([ADR 0010](adr/0010-write-rate-limits.md)) | `supabase/tests/rate-limits.test.mjs` |
| T3 | Brute force on sign-in, sign-up spam, email bombing through "forgot password" | Medium | Supabase Auth rate limits (per IP and per email), email confirmation, 6-digit codes that expire, minimum password length | Supabase dashboard settings (owner) |
| T4 | Money changed outside the rules (a payment bigger than the debt, a sale with wrong installments) | Low | Money changes only through SQL functions that validate amounts and lock the rows they change ([ADR 0003](adr/0003-money-rules-in-sql.md)); sellers cannot insert, update or delete the money tables directly ([ADR 0019](adr/0019-money-writes-only-through-functions.md)) | `payments.test.mjs`, `purchases.test.mjs`, `shared-cases.test.mjs`, `money-writes.test.mjs` |
| T5 | A secret leaks from the public repository (DB password, service key, signing key) | Medium: the repo is public | Secrets live only in `local.properties` (git-ignored) and GitHub Actions secrets; a Claude Code hook blocks reading secret files; the app holds only the anon key, which is public by design | `.gitignore`, `.claude/settings.json`, the security sweep skill |
| T6 | Data lost: a bad migration, a mistaken delete, the Supabase project lost | Medium | Nightly encrypted backup in a private repository, restored and compared every night ([ADR 0011](adr/0011-nightly-backups.md)) | The nightly run's restore drill |
| T7 | Someone with the phone reads the local copy | Low: needs the unlocked phone or root | App-private storage, `allowBackup="false"` (no cloud or adb backup), sign-out deletes the copy, a different account wipes it | `AndroidManifest.xml`, `architecture.md` |
| T8 | Personal data leaks through crash reports or logs | Low | Sentry only in builds with a DSN, `CrashScrubber` removes emails, phone numbers, quoted values and tokens before sending ([ADR 0008](adr/0008-crash-reports-without-personal-data.md)); the four `Log` calls write only to the phone's own logcat, which other apps cannot read | `CrashScrubberTest` |
| T9 | A malicious pull request or dependency steals CI secrets | Low | CI runs with `contents: read`, no `pull_request_target`; signing and store secrets only in the manual `release.yml`; Dependabot PRs go through CI | `.github/workflows/` |
| T10 | Someone deletes a seller's account | Low | `delete_my_account()` acts only on `auth.uid()`; anon cannot call it | `rls.test.mjs` |
| T11 | Someone fakes a purchase to get TAT Pro | Low: not on sale yet | Only the service role writes plans; the webhook refuses calls without its shared secret; the customer limit is a database trigger. The APK holds only RevenueCat's public key, and the build refuses any other. Reports are locked in the app only, an accepted risk ([ADR 0025](adr/0025-free-and-pro-plans.md)) | `plans.test.mjs`, `webhook.test.mjs` |

Out of scope for now: a compromised Supabase or Google account of the owner (covered by 2FA, an owner task), attacks on the seller's phone itself, and denial of service against Supabase's network (their responsibility).

## Rate limits

| What | Limit | Where |
|---|---|---|
| New customers, products, sales and payments, per seller | 120 a minute, 2000 a day | Migration 11 (`20261208000000_write_rate_limits.sql`): trigger `count_seller_write`, settings in `rate_limit_settings` |
| Sign-in, sign-up, codes and emails | Supabase Auth defaults | Supabase > Authentication > Rate Limits |
| Reads | None of our own | Accepted risk: reads are filtered by RLS, so a flood only costs bandwidth; revisit with the paid plan |

Past a write limit the API answers **429 Too Many Requests** (`PT429`, hint `rate_limited`). The app's offline queue treats 429 as "try again later" and sends again with backoff, so nothing the seller saved is lost. A sale or payment sent twice with the same id (offline retry) is not inserted again and does not count. The owner can change a limit in the SQL Editor without a new migration (`update public.rate_limit_settings set max_hits = … where bucket = 'minute'`); sellers can neither read nor reset the counters.

## Backups and the restore drill

- **Where**: the private repository `ThamyrisSantana/tat-backups`, workflow `Nightly backup`, every day at 03:30 (Brasília). Never this public repository.
- **What**: `supabase db dump` of roles, schema and data (including `auth.users`), through the Session pooler.
- **Encryption**: 7z AES-256 with hidden file names; the password is a GitHub secret of the private repository and is kept in the owner's password manager. The plain files never leave the runner.
- **Kept**: 30 days, as workflow artifacts of the private repository. Because of this, data a seller deletes can stay in backups for up to 30 days; the privacy policy must say so.
- **Restore drill, every night**: the dump is loaded into a throwaway Supabase database on the runner, and each table's row count is compared with production. A failed restore or a different count fails the run. A failed night opens an issue labelled `backup-failed` in the private repository that mentions the owner, so GitHub emails her (a second failure comments on it); the next night that passes closes it. The issue holds only the date and the run link. Restoring by hand is described in that repository's README: always into a new project first, never straight into production.

### Restore drill log

Record here the first drill and each drill done by hand (for example before a risky migration). The nightly ones are in the private repository's Actions tab.

| Date | Kind | Result |
|---|---|---|
| 2026-12-07 | First run of the nightly workflow (started by hand) | Passed: roles, schema and data restored into a local Supabase database (Postgres 17); all 14 public tables and `auth.users` matched production's row counts; encrypted archive 35 KB |

## Account deletion (LGPD and Google Play)

1. In the app: **Ajustes > Conta > Excluir conta**. A confirmation dialog says it deletes the shop, customers, sales, payments and products for good.
2. The app calls `delete_my_account()` (migration 5). It runs as the function owner but only on `auth.uid()`, and deletes, children first: bot records, payment allocations, payments, installments, sale items, sales, customers, products, the shop, then the `auth.users` row. Sessions, identities, `deleted_rows` lines and rate-limit counters go with it (`on delete cascade`).
3. The app forgets the session and the local copy.
4. Backups that already hold the account expire within 30 days. A deleted account is never restored from a backup unless the seller asks for it.

Still to do:

- **Deletion without the app** (Google Play requires a web page): https://thamyrissantana.github.io/tat-app/excluir-conta/ (source `site/excluir-conta/`) explains the in-app path and offers an email request, answered within 15 days by running `delete_my_account` for that account after checking the request comes from the account's email. The privacy policy is at https://thamyrissantana.github.io/tat-app/privacidade/. Both are published by `.github/workflows/pages.yml`; a change to a retention period or processor here must change the policy too.

## A customer asks to be forgotten (LGPD)

The seller is the controller and answers the request in the app ([ADR 0021](adr/0021-forget-a-customer-and-export.md)):

1. **Clientes > (customer) > Editar > Apagar dados pessoais**. The confirmation says it cannot be undone.
2. The app calls `anonymize_customer(id)` (migration `20261208210000_anonymize_customer.sql`). It runs as the function owner, only on rows of `auth.uid()`, and refuses (hint `customer_has_open_balance`) while a sale that was not cancelled has an open installment.
3. The name becomes "Cliente anônimo"; the WhatsApp number, the customer's notes and the notes of her sales and payments are erased; the customer is hidden. Amounts, dates, products, installments and payments stay, so balances and reports do not change.
4. Backups that still hold the old values expire within 30 days.

A customer removed before this existed no longer shows in the app. For her, the seller asks by email (the contact on the privacy policy) and the team, after checking the request comes from the account's email, runs in the SQL Editor the same updates the function makes, for that `owner_id` and customer.

## Data export (portability)

**Ajustes > Conta > Exportar meus dados** writes the seller's customers, products, sales, sale items, installments and payments as six CSV files in a .zip and opens the share sheet. It is built on the phone from the local copy (sales still waiting to be sent included), so nothing extra leaves the server and it works offline. The file stays in the app's cache until the next export or until Android clears it.

## Open items

| Item | Who | Notes |
|---|---|---|
| 2FA on Supabase, GitHub and Play Console | owner | |
| GitHub secret scanning, push protection, Dependabot alerts and private vulnerability reporting | owner's OK | Repository Settings > Security |
| Leaked-password protection | owner | Needs Supabase Pro |

## Reporting a vulnerability

Please do not open a public issue. Use **Report a vulnerability** on the repository's Security tab (private vulnerability reporting), so only the owner sees it. You will get an answer within 7 days.
