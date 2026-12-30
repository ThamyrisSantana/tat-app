# 0025. Free and Pro plans, enforced in the database

- **Status:** Accepted (owner, 2026-12-29: RevenueCat, 30 free customers, R$ 14,90 a month or R$ 119,90 a year, 15-day trial)
- **Date:** 2026-12-11

## Context

TAT launches free and will charge through a subscription (phase 3 of the launch plan). The owner wants a free plan that stays useful and paid features on top. Google Play requires Play Billing for digital features (15% fee in Brazil), an iPhone version may come later, and the repository is public, so anything enforced only by the app can be unlocked by a modified APK. Customers, products and shops are written by the app directly (migration 13 left them out of the functions).

## Options

1. **Pay per feature** (one-time unlocks for reports, receipts…). Good: looks fair. Bad: many products to maintain, little revenue, confusing.
2. **One subscription, checked only in the app** (Play Billing Library). Good: no server work. Bad: a modified app unlocks everything; no shared state for an iPhone version.
3. **One subscription ("TAT Pro"), verified on a server and stored in the database**, with RevenueCat talking to Google and Apple and calling a Supabase Edge Function. Good: one source of truth for both stores; limits that matter are enforced by Postgres; the package can change without a release. Bad: one more service (free under US$ 2,500 a month of revenue) and a first Edge Function.

## Decision

Option 3. A free plan (customer limit, default 30) and TAT Pro. The receipt sent over WhatsApp stays free and unlimited, because it carries the TAT mark and brings new users; only its customisation is Pro. Data is never hidden from an account that loses Pro, and the LGPD tools stay free.

## Consequences

- Migration `20261211000000_plans_and_entitlements.sql`: `plan_settings` (switch, limit, trial days), `plan_features` (feature to plan), `entitlements` (read-only for sellers), `billing_events`, `current_plan()`, a 15-day trial created with the shop (decided by the owner on 2026-12-11), the customer limit trigger (`PT402` / `plan_limit`), Pix and receipt columns on `shops` (`PT402` / `plan_feature`), and `apply_billing_event` for the service role. Tests: `supabase/tests/plans.test.mjs`.
- `pro_enabled` starts false: everyone is treated as Pro until the owner switches it on, so the code can ship before the launch date.
- Features the phone computes from data it already holds (reports, the Pix QR) are gated in the app only; a modified APK could unlock them, which is accepted.
- Deleting the account removes the plan rows but does not cancel a Play subscription: the app must say so.
- Still to come: the terms of use and privacy policy, and the RevenueCat and Play Console products.

## Update, 2026-12-29: the server function and the app side

- `supabase/functions/revenuecat-webhook` receives the store's notices and calls `apply_billing_event`. It checks a shared secret, answers 500 only when a retry can help, and is one file without imports, so it can be deployed from the Supabase dashboard. The RevenueCat project must keep a purchase with the account that made it ("Keep with original App User ID"), because transfers are ignored.
- The app asks the server for the plan (`PlanRepository`, `current_plan()`), keeps a copy for offline use, and lets a saved Pro last 3 days past its end. When the plan is unknown, nothing is locked. A purchase never makes an account Pro in the app: after paying, the screen asks the server again for about 20 seconds, so there is no second function to refresh the plan.
- The app talks to a store only through `BillingSource` (`:core:billing`). The store is RevenueCat over Google Play (`RevenueCatBilling`, chosen by the owner on 2026-12-29); without its public key in the build, and in demo mode, it is `NoBilling`, which sells nothing. RevenueCat gets the account's id and the purchase, never a name, e-mail, phone or advertising id. A purchase always uses the base plan at the price on screen: the free trial is the server's. The store is never opened while `pro_enabled` is false.
- The Pix QR code and the custom receipt are not built yet, so the TAT Pro screen does not promise them.
