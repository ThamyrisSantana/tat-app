# 0010. Per-seller write limits in the database

- **Status:** Accepted
- **Date:** 2026-12-07

## Context

The app talks to Supabase's public API with the anon key and the seller's session, both of which any APK carries. RLS ([0004](0004-row-level-security-per-seller.md)) keeps a seller inside her own rows, but nothing stopped her session from writing as fast as the network allows: a stolen token, a script or a bug that loops could insert thousands of rows a minute, fill the free plan's 500 MB and make her account unusable. Supabase limits its Auth endpoints, not database writes. The offline queue ([0009](0009-offline-writes.md)) also means a phone can legitimately send a burst of a day's sales at once.

## Options

1. **Edge Function or API gateway in front of the database** that counts requests. Good: limits reads too. Bad: every call changes path, a new service to run and pay for, and the app keeps direct PostgREST access unless that is closed too.
2. **Count in the database, in a trigger on the tables that grow** (customers, products, sales, payments). Good: applies to every path (app, functions, the future bot), one migration, testable in PGlite, no app change since the queue already retries 429. Bad: reads are not limited; one extra row update per insert.
3. **Count in each SQL function.** Good: precise per operation. Bad: customers and products are inserted directly, and every function would have to be rewritten in the migration.

## Decision

Option 2. A `before insert` trigger (`count_seller_write`, security definer, acting only on the row's `owner_id`) counts each new customer, product, sale and payment in fixed windows per seller: 120 a minute and 2000 a day. Past a limit it raises `PT429` with hint `rate_limited`, which PostgREST returns as HTTP 429.

## Consequences

- Real use is far below the limits (a seller records a few dozen rows a day); a day of offline sales sent at once fits in a minute's window, and anything above it is retried by the queue's backoff.
- Limits live in `rate_limit_settings`, so the owner can change them in the SQL Editor without a migration. Counters (`rate_limits`) are invisible to sellers and go away with the account.
- A sale or payment repeated with the same `p_id` inserts nothing, so it does not count.
- Reads are not limited (accepted risk in `docs/security.md`).
- Files: `supabase/migrations/20261208000000_write_rate_limits.sql`; tests: `supabase/tests/rate-limits.test.mjs`. The app needs no change: `PendingQueue.isRetryable` already treats 429 as temporary; a direct online write past the limit shows the generic error.
