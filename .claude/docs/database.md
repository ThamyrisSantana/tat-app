# Supabase and the database

Read this when a task touches SQL, migrations, RLS, Supabase Auth settings or the Google OAuth clients. Migration rules also live in [`supabase/CLAUDE.md`](../../supabase/CLAUDE.md), which loads by itself when you work under `supabase/`. To change a function or table, follow the `tat-db-change` skill.

## Project

- Region: São Paulo.
- The app holds only the URL and the **anon key**, in `android/local.properties` (never committed, never read by Claude). Without them the app builds in demo mode.
- Every table has RLS by `owner_id` (one seller sees only her rows).
- Money tables (purchases, purchase_items, installments, payments, payment_allocations) are written only by SQL functions: sellers have a select-only policy and no write grants, and the seven money functions are `security definer` and filter by `public.money_caller()` themselves (migration 13, [ADR 0019](../../docs/adr/0019-money-writes-only-through-functions.md)). Customers, products and shops are still written by the app directly.
- Writes are limited per seller (migration 11): 120 new customers, products, sales or payments a minute and 2000 a day, refused with HTTP 429. Threat model, limits, backups and account deletion: [`docs/security.md`](../../docs/security.md).

## Migrations (`supabase/migrations/`, run in order)

The owner runs each one by hand in the Supabase SQL Editor. "Run on server" is what Claude last heard from her; ask before relying on it.

| # | File | What it adds | Run on server |
|---|---|---|---|
| 1 | `20261125000000_initial_schema.sql` | customers, products, purchases, purchase_items, installments, payments, `customer_balances` view, `create_purchase`, `register_payment`, `cancel_purchase`, bot tables | yes |
| 2 | `20261126000000_flexible_payments.sql` | payment_allocations, partial payments, `delete_payment` | yes |
| 3 | `20261127000000_per_seller_data.sql` | `owner_id` on every row, RLS per seller, composite foreign keys | yes |
| 4 | `20261129000000_drop_single_column_foreign_keys.sql` | fixes PGRST201 | yes |
| 5 | `20261130000000_shops_and_account_deletion.sql` | `shops` table and `delete_my_account()` | yes (checked 2026-12-11) |
| 6 | `20261201000000_spread_extra_payment.sql` | `register_payment` splits extra money over the future installments | yes (2026-12-07) |
| 7 | `20261203000000_edit_purchase.sql` | `update_purchase`, `update_purchase_details` | yes (2026-12-03) |
| 8 | `20261204000000_delete_purchase.sql` | `delete_purchase`; the bot-message link to a sale becomes `on delete set null` | yes (2026-12-07) |
| 9 | `20261205000000_incremental_sync.sql` | `updated_at` on purchases and payments (a change to an item or installment moves its sale's), `deleted_rows` (read-only, per seller) filled by triggers when a customer, product, sale or payment is deleted for good | Run on 2026-12-04 |
| 10 | `20261207000000_offline_operation_ids.sql` | `p_id` on `create_purchase` and `register_payment`: the phone makes the id, and a second call with it (or with an id already deleted, found in `deleted_rows`) returns it without recording anything ([ADR 0009](../../docs/adr/0009-offline-writes.md)). It carries migration 6's payment rule, so it applies that too. Run after 6 and 8 | yes (2026-12-07, after 6 and 8) |
| 11 | `20261208000000_write_rate_limits.sql` | `rate_limit_settings` and `rate_limits` (no access for sellers) and the `count_seller_write` trigger on customers, products, purchases and payments: past 120 inserts a minute or 2000 a day per seller, a write fails with `PT429` / hint `rate_limited` (HTTP 429) ([ADR 0010](../../docs/adr/0010-write-rate-limits.md)) | yes (2026-12-07, seen in the first backup) |

| 12 | `20261208180000_purchase_interest.sql` | `interest_percent` and `interest_amount` on purchases (0 by default, 0 on cash sales); `p_interest_percent` on `create_purchase` (default 0) and `update_purchase` (default null keeps the sale's percent); helper `check_interest_percent` ([ADR 0018](../../docs/adr/0018-interest-on-installments.md)) | yes (checked 2026-12-11) |
| 13 | `20261208200000_money_writes_only_through_functions.sql` | Sellers can only read purchases, items, installments, payments and allocations (select-only policy, insert/update/delete/truncate revoked); `create_purchase`, `update_purchase`, `update_purchase_details`, `cancel_purchase`, `delete_purchase`, `register_payment` and `delete_payment` become `security definer` and check the seller through the new `money_caller()`. Same rules and messages. Run after 12 ([ADR 0019](../../docs/adr/0019-money-writes-only-through-functions.md)) | yes (checked 2026-12-11) |
| 14 | `20261208210000_anonymize_customer.sql` | `anonymized_at` on customers; the phone check accepts `''` only for an anonymised customer; `anonymize_customer(id)` (security definer, only `auth.uid()`'s rows; hint `customer_has_open_balance`) ([ADR 0021](../../docs/adr/0021-forget-a-customer-and-export.md)) | yes (checked 2026-12-11) |
| 15 | `20261209000000_balances_keep_removed_debtors.sql` | The `customer_balances` view keeps a removed customer who still owes, with the new column `removed`, until paid off. Read only; no app build depends on it ([ADR 0024](../../docs/adr/0024-removed-customers-who-owe.md)) | yes (2026-12-11) |
| 16 | `20261211000000_plans_and_entitlements.sql` | Plans: `plan_settings` (Pro switched off by default, free customer limit 30, trial 15 days), `plan_features`, `entitlements` (sellers read their own, only the server writes), `billing_events`, `current_plan()`, `apply_billing_event` (service role), a trial created with the shop, the free customer limit trigger (`PT402` / hint `plan_limit`), Pix key and receipt settings on `shops` (`PT402` / hint `plan_feature`). Changes nothing while `pro_enabled` is false. [ADR 0025](../../docs/adr/0025-free-and-pro-plans.md) | yes (2026-12-11) |

Copies of migrations 6 to 10 and 12 to 16 were also put in the project files (`migrations/`) for the owner to paste.

## Edge Functions (`supabase/functions/`)

| Function | What it does | Deployed? |
|---|---|---|
| `revenuecat-webhook` | Records the store's subscription notices through `apply_billing_event`. Own shared secret instead of a session (`verify_jwt = false` in `supabase/config.toml`). Steps: [`docs/SETUP.md`](../../docs/SETUP.md) | no (needed only to sell TAT Pro) |

## Backups

Nightly, encrypted, with a restore drill every night, in the private repository `ThamyrisSantana/tat-backups` ([ADR 0011](../../docs/adr/0011-nightly-backups.md)). How it works, how long backups are kept, and the log of restore drills: [`docs/security.md`](../../docs/security.md#backups-and-the-restore-drill). Changes follow the `tat-db-backup` skill.

## Bot tables (phase 2)

`authorized_senders`, `whatsapp_messages`, `bot_conversations`: RLS on, no policies, so only the service role reaches them. Direction discussed on 2026-12-03 (one bot number for all sellers, the seller links her WhatsApp with a code from Ajustes, an Edge Function calls `create_purchase` after a "Confirma?"); not approved to build.

## Auth settings

- Sign-ups on, Confirm email on, OTP length 6, minimum password 8 recommended.
- Google provider on with the Web client ID and secret (the secret is typed only by the owner).
- Custom SMTP through Gmail (tat.app.contact, app password) since 2026-12-08, 50 e-mails an hour; the code templates are in `supabase/email-templates/` (steps in `docs/SETUP.md`). Move to Resend or Brevo with an own domain later.

## Google Cloud OAuth clients

- A Web client (its ID goes in `local.properties` as `google.webClientId`).
- An Android client for `app.tat` with the **debug** SHA-1 `22:4D:8C:10:AF:55:2B:F4:C9:2E:FE:A7:41:46:72:AE:4E:25:14:7B`. Since 2026-12-04 debug builds are `app.tat.debug` (they install beside the real app); "Continuar com Google" in a debug build with Supabase settings would need one more client for that package. Release builds are unaffected.
- Still needed: an Android client with the **upload key** SHA-1 `B1:F4:79:AF:F7:FF:E1:AF:D1:9F:C9:62:3C:00:31:5D:0D:09:C0:A7`, and one with the **Play App Signing** SHA-1 (shown in Play Console after the first upload). Without them, "Continuar com Google" fails on release and store builds.

## Tests

PGlite (Postgres in WebAssembly) in Node, in `supabase/tests`: `rls.test.mjs` (access rules), `payments.test.mjs` (payment split), `purchases.test.mjs` (edit and delete), `sync.test.mjs` (what incremental sync relies on), `offline.test.mjs` (a sale or payment sent twice with the same `p_id` is recorded once), `rate-limits.test.mjs` (write limits per seller), `plans.test.mjs` (plans, trial, customer limit, billing events), `webhook.test.mjs` (the Edge Function), shared setup in `helpers.mjs`. Run `npm test`; they work in the cloud container.
