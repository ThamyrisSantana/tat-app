# 0004. Each seller's data is isolated by Row Level Security

- **Status:** Accepted
- **Date:** 2026-11-27 (migration 3, recorded 2026-12-07)

## Context

All sellers share one database. The app ships with the public anon key, so anyone can call the API directly. Customer names and phone numbers are personal data under the LGPD; a leak between sellers would be the worst bug the app could have.

## Options

1. **Filter by seller in the app** (`where owner_id = me`). Bad: the anon key bypasses the app; one missed filter leaks data.
2. **A database or schema per seller**. Good: strong isolation. Bad: migrations multiply; not possible on the free plan at any scale.
3. **An `owner_id` on every row, defaulting to `auth.uid()`, with RLS policies `owner_id = (select auth.uid())` on every table, and composite foreign keys that include `owner_id`**.

## Decision

Option 3 (migration `20261127000000_per_seller_data.sql`). A row can only be read or written by the account that owns it, whatever client calls the API. Composite foreign keys stop a sale of one seller from pointing at a customer of another.

## Consequences

- `(select auth.uid())` is evaluated once per query, not per row, which keeps the policies cheap.
- Every new table needs `owner_id`, its default, RLS enabled and a policy; `rls.test.mjs` signs in as two sellers and checks that neither sees the other.
- Functions run as the caller (security invoker) so RLS still applies inside them; the few `security definer` functions (`delete_my_account` and the sync trigger functions `touch_parent_purchase` and `record_deleted_row`) are reviewed in the `tat-security-audit` skill.
- Tables only the WhatsApp bot uses have RLS on and no policy, so only the service role reaches them.

## Updates

- 2026-12-08: the money tables (`purchases`, `purchase_items`, `installments`, `payments`, `payment_allocations`) now have a select-only policy, and the functions that write them are `security definer` and filter by the caller themselves ([ADR 0019](0019-money-writes-only-through-functions.md)). Customers, products and shops keep their write policies, and the other functions still run as the caller.
