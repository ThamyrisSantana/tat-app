# Roadmap and open items

Read this when a task asks what is planned, pending or waiting on the owner, or before starting a planned item. Update it in the same PR that finishes an item.

## Waiting on the owner

1. **Run migrations 6, 8 and 10, in that order,** in the Supabase SQL Editor and confirm (see [database.md](database.md)); migration 7 was run on 2026-12-03 and 9 on 2026-12-04. Without 6 the new payment rule only shows in the preview; without 8, deleting a sale fails on the server; without 10, a sale or payment sent again after a lost answer could be recorded twice. Run 10 before installing a build with offline sales and payments. Then run migration 11 (write limits per seller); no build depends on it.
2. **Review and merge PR #9** (CD workflow), then add its 7 repository secrets.
3. **Register the upload key SHA-1** as a Google Android OAuth client, and later the Play App Signing SHA-1.
4. **Test on the phone** what [testing.md](testing.md) lists as not yet checked.
5. **Permission to download the npm package `subset-font`** to shrink the Inter font (about 300 KB).
6. **Subscription model**: price, free trial and free-tier limits.

## Launch checklist

The source of truth for what is ticked is the artifact https://claude.ai/artifact/GyP4C71RrSJoNAd1Y37KHU. Update it when an item changes.

**Done:** applicationId; sign-up, password reset, first access, shop on the server, Google sign-in; per-seller RLS with tests; no secrets in the repo; R8; Play subscription product; developer account; CI on GitHub Actions; upload key created (2026-12-03); `feature/payments-reports-redesign` merged into `master`.

### Phase 1: technical base

| Task | Owner | Notes |
|---|---|---|
| Turn on Play App Signing | owner | Happens with the first `.aab` upload |
| Build the signed `.aab` | Claude | `tat-store-release` skill; CD workflow once PR #9 merges |
| Nightly DB backup to a private place | Claude | Built 2026-12-07 in the private `tat-backups` repo, with a nightly restore drill; done once the owner adds its two secrets and the first run passes ([security.md](../../docs/security.md#backups-and-the-restore-drill)) |
| Custom SMTP with own domain + Resend, then the code-based email templates from `docs/SETUP.md` | both | Required before the closed test; without it, sign-up and reset emails don't reach other people |
| Watch Supabase usage | owner | Move to Pro (US$ 25/month) with the first subscribers or above 70% of a limit |

### Phase 2: account

| Task | Owner | Notes |
|---|---|---|
| Finish Supabase setup | owner | Migration 5, sign-ups on, confirm email on (verify) |
| Account-deletion web page | Claude | With the privacy page, on GitHub Pages |
| Google Android clients for the upload key and the Play signing key | both | |

### Phase 3: subscription (Google Play Billing, Google keeps 15%)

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

### Phase 4: security and LGPD (the seller is the data controller, TAT is the processor)

| Task | Owner |
|---|---|
| Money tables changed only through DB functions (revoke direct insert/update/delete) | Claude |
| 2FA on Supabase, GitHub and Play Console | owner |
| GitHub secret scanning and Dependabot alerts (needs her OK; Dependabot version updates are on since 2026-12-07) | Claude |
| Privacy policy (Claude drafts, owner reviews); must name Sentry for crash reports ([architecture.md](architecture.md#crash-reports)) | both |
| Terms of use, accepted at sign-up | both |
| Data export and delete | Claude |
| Crash reporting: Sentry built (2026-12-07); owner creates the Sentry account and adds the `SENTRY_DSN` secret (`docs/SETUP.md`, "Crash reports") | both |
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
| Publish the privacy and account-deletion pages | Claude | |
| Play Console forms | both | Data safety, content rating, audience, ads |
| Make clear it is credit sales, not lending | both | |
| Submit: closed test, then production | owner | |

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
11. Security items: revoke direct writes on the money tables, 2FA, GitHub alerts.
12. SEO/ASO: store listing text and the privacy and deletion pages.

## Known gaps and small follow-ups

- README sections "What the app does" and "Design" should mention Relatórios, A receber, Comprovante, editing and deleting a sale, and `ConfirmDialog` the next time public docs are touched.
- The WhatsApp bot (phase 2) is only discussed; do not build it until the owner asks.
