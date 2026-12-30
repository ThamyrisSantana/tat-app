# Roadmap and open items

Read this when a task asks what is planned, pending or waiting on the owner, or before starting a planned item. Update it in the same PR that finishes an item.

## Waiting on the owner

1. **Register the upload key SHA-1** as a Google Android OAuth client, and later the Play App Signing SHA-1.
2. **Test on the phone** what [testing.md](testing.md) lists as not yet checked.
3. **Permission to download the npm package `subset-font`** to shrink the Inter font (about 300 KB).
4. **Selling TAT Pro without showing her home address**: Google Play shows the full address of an account that sells ([Play help](https://support.google.com/googleplay/android-developer/answer/13634081)). Do not create the payments profile before this is settled. Also declare the trader status in Play Console by 2027-02-01 ([Play help](https://support.google.com/googleplay/android-developer/answer/17594752)).

## Launch checklist

The source of truth for what is ticked is the artifact https://claude.ai/artifact/GyP4C71RrSJoNAd1Y37KHU. Update it when an item changes.

**Done:** applicationId; sign-up, password reset, first access, shop on the server, Google sign-in; per-seller RLS with tests; no secrets in the repo; R8; developer account; CI on GitHub Actions; upload key created (2026-12-03); `feature/payments-reports-redesign` merged into `master`.

### Phase 1: technical base

| Task | Owner | Notes |
|---|---|---|
| Turn on Play App Signing | owner | Happens with the first `.aab` upload |
| Build the signed `.aab` | Claude | `tat-store-release` skill; CD workflow once PR #9 merges |
| ~~Nightly DB backup to a private place~~ | Claude | Done 2026-12-07: private `tat-backups` repo, nightly restore drill, first run passed ([security.md](../../docs/security.md#backups-and-the-restore-drill)) |
| Custom SMTP: Gmail (tat.app.contact) and the code templates set up 2026-12-08; move to Resend or Brevo with an own domain later | owner | Gmail is fine for the closed test (about 500 e-mails a day); Supabase warns it is meant for personal mail |
| Watch Supabase usage | owner | Move to Pro (US$ 25/month) with the first subscribers or above 70% of a limit |

### Phase 2: account

| Task | Owner | Notes |
|---|---|---|
| Finish Supabase setup | owner | Migration 5, sign-ups on, confirm email on (verify) |
| ~~Account-deletion web page~~ | Claude | Done 2026-12-07: https://thamyrissantana.github.io/tat-app/excluir-conta/ (owner turns on Pages, source GitHub Actions, and gives the contact email) |
| Google Android clients for the upload key and the Play signing key | both | |

### Phase 3: subscription (Google Play Billing, Google keeps 15%)

| Task | Owner |
|---|---|
| ~~Define price, trial and limits~~ (2026-12-29: R$ 14,90/month, R$ 119,90/year, 15 days, 30 customers) | owner |
| Payments profile and bank account in Play Console | owner |
| Check MEI or CNPJ with an accountant | owner |
| ~~Plans and subscriptions tables~~ (migration 16) | Claude |
| ~~Server function that records each purchase~~ (built 2026-12-29, not deployed) | Claude |
| ~~Connect the app to RevenueCat~~ (built 2026-12-29; not tried with a real purchase) | Claude |
| Play subscription products (Play only allows them after a build with Play Billing is uploaded), RevenueCat account, webhook and key ([SETUP](../../docs/SETUP.md), "Selling TAT Pro") | owner |
| Buy, cancel and restore with a Play license tester before switching Pro on | owner |
| Play Console Data safety form: purchase history and account id, shared with RevenueCat | owner |
| Name the billing service in the privacy policy, and the subscription in the terms, before switching Pro on | both |
| Confirm `trial_days = 15` on the server (`select * from plan_settings`) | owner |
| Real-time developer notifications (Google Cloud) | both |
| ~~Customer limit enforced in the DB~~ (migration 16) | Claude |
| ~~Plans, trial and restore-purchase screens, with a pending-payment notice~~ (built 2026-12-29, hidden while Pro is off) | Claude |
| Pix QR code and custom receipt (Pro) | Claude |

### Phase 4: security and LGPD (the seller is the data controller, TAT is the processor)

| Task | Owner |
|---|---|
| Money tables changed only through DB functions (revoke direct insert/update/delete): migration 13, ADR 0019; owner runs it | Claude |
| 2FA on Supabase, GitHub and Play Console | owner |
| GitHub secret scanning and Dependabot alerts (needs her OK; Dependabot version updates are on since 2026-12-07) | Claude |
| Privacy policy (`site/privacidade/`, updated 2026-12-09) and terms of use (`site/termos/`, 2026-12-09), linked from the login forms and Ajustes; owner reviews both, ideally with a lawyer | both |
| Data export and delete: done in 0.13.0 (Exportar meus dados, Apagar dados pessoais, Excluir conta; ADR 0021) | done |
| Crash reporting: Sentry built (2026-12-07); owner creates the Sentry account and adds the `SENTRY_DSN` secret (`docs/SETUP.md`, "Crash reports"). For readable stack traces (0.13.0), she also creates a Sentry organization token and adds it as the `SENTRY_AUTH_TOKEN` secret, with the `SENTRY_ORG` and `SENTRY_PROJECT` variables (step 6 there) | both |
| Leaked-password protection (Supabase Pro) | owner, optional |

### Phase 5: scale and polish

| Task | Owner | Notes |
|---|---|---|
| Incremental sync | Claude | Built on 2026-12-04 (migration 9); the owner runs the migration |
| Design round 3 | Claude | Products, product form, Relatórios, Ajustes, error and notice screens |
| Customer and product pickers as bottom sheets | Claude | Done 2026-12-04 (`PickerSheet`), owner chose it over offline sales |
| Record sales offline | Claude | Sales and payments done 2026-12-07 (owner chose that scope; [ADR 0009](../../docs/adr/0009-offline-writes.md)). New customers, products, edits and deletions still need internet |
| Run the UI tests on a real phone or Firebase Test Lab | both | |

### Phase 6: Play Store

| Task | Owner | Notes |
|---|---|---|
| 12 testers in a closed test for 14 days in a row | owner | Mandatory for new personal accounts |
| Store graphics | Claude | Icon 512×512, feature graphic 1024×500, 4 to 8 screenshots (demo mode only) |
| Short and full descriptions, Business category | both | Claude writes, owner reviews |
| Publish the privacy and account-deletion pages | both | `pages.yml`; owner sets Settings > Pages > Source to GitHub Actions; URLs go in Play Console (App content > Privacy policy, and Data safety > Delete account URL) |
| Play Console forms | both | Data safety, content rating, audience, ads |
| Make clear it is credit sales, not lending | both | |
| Submit: closed test, then production | owner | |
| Check the "Atualização disponível" line on a phone that installed TAT from a Play track, after a higher versionCode is published there | owner | [ADR 0017](../../docs/adr/0017-in-app-updates.md); the test APK never shows it |

## Code quality review

Full document: https://claude.ai/artifact/3tLfPP3gjw1hwoSGo6eat6. Overall **7/10** (security 8, performance 8, accessibility 7, design system 7, code quality 7, componentisation 6.5, tests 5.5).

Improvements in priority order:

1. ~~CI on GitHub Actions~~ (done, PR #2).
2. ViewModel and repository unit tests (fake `SalesRepository`, coroutines test).
3. ~~ktlint or detekt, enforced in CI~~ (done: ktlint, 2026-12-04).
4. ~~Run the UI tests~~ (done: 20 tests on an emulator in CI, PR #14 and the payment, edit, delete and offline flows after it).
5. Split big ViewModels and screens into smaller files: NewPurchaseScreen and `design/Components.kt` done (2026-12-04); PurchaseDetailScreen and CustomerDetailScreen next.
6. One generic picker component, and a single due-date formatter.
7. Typography tokens: remove inline `fontSize`/`copy(...)` from screens.
8. TalkBack and large-font testing on a phone.
9. Incremental sync (same as phase 5).
10. Subset the Inter font (needs the download permission).
11. Security items: 2FA, GitHub alerts (direct writes on the money tables revoked in migration 13).
12. SEO/ASO: store listing text and the privacy and deletion pages.

## Known gaps and small follow-ups

- README sections "What the app does" and "Design" should mention Relatórios, A receber, Comprovante, editing and deleting a sale, and `ConfirmDialog` the next time public docs are touched.
- The WhatsApp bot (phase 2) is only discussed; do not build it until the owner asks.
