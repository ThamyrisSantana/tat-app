# 0019. Money tables are written only by the database functions

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

[ADR 0003](0003-money-rules-in-sql.md) put every money rule in SQL functions, and the app only calls them. But the per-seller policy of [ADR 0004](0004-row-level-security-per-seller.md) was `for all`: a signed-in seller could still insert, update and delete her own sales, items, installments, payments and payment splits straight through the public API. The app never does, yet anyone holding a seller's session (a stolen token, a script) could mark an installment as paid with no payment, change a sale's total without its items, or record a payment larger than what is open. That also skipped the write limits of [ADR 0010](0010-write-rate-limits.md) on the child tables. The rules were only as strong as the client's good behaviour.

## Options

1. **Read-only policy and no write grants for sellers; the money functions become `security definer` and check the seller themselves.** Good: the standard Supabase pattern; privileges make the rule plain to any reviewer; no new roles. Bad: RLS no longer filters inside those functions, so each one must filter by the caller's id, and a missed filter would cross sellers.
2. **A dedicated `nologin` role that owns the functions** and is the only one with write grants and write policies, so RLS still filters inside them. Good: function bodies unchanged. Bad: needs role creation, membership and ownership changes that Supabase's managed `postgres` role may not be allowed to do, and that cannot be tried before running it on the real project.
3. **Write policies that only pass while a function has set a private setting** (`set_config('tat.in_function', …)`). Good: smallest change. Bad: authorization rests on "clients cannot run `SET`", an argument a reviewer has to trust instead of read.

## Decision

Option 1 (migration 13, `20261208200000_money_writes_only_through_functions.sql`). Sellers have a select-only policy and no insert, update, delete or truncate on `purchases`, `purchase_items`, `installments`, `payments` and `payment_allocations`. The seven functions that write them (`create_purchase`, `update_purchase`, `update_purchase_details`, `cancel_purchase`, `delete_purchase`, `register_payment`, `delete_payment`) are `security definer` and start from `public.money_caller()`, which returns `auth.uid()` and refuses a call with no seller unless it comes from the service role. Customers and products stay writable by the app: they hold no money.

## Consequences

- Each money function filters the row it starts from (customer, sale or payment) with `owner_id = coalesce(v_uid, owner_id)`; the composite foreign keys keep every item, installment and split with its parent's owner, so the rows reached from there are the same seller's. The offline-id checks (`p_id`) filter by seller too, so another seller's id is never taken as "already done".
- `cancel_purchase` and `delete_payment` look the row up first, so another seller's row is "not found" before anything else is said about it. The error messages the app maps do not change.
- The service role (the future WhatsApp bot) keeps its direct access and may call the functions for any seller, as before.
- A new function that writes a money table must be `security definer`, call `money_caller()` and filter by it; a new money table gets a select-only policy and no write grants. `money-writes.test.mjs` checks the grants, the policies and that every money function is `security definer`, and `rls.test.mjs` keeps the cross-seller cases.
- The owner runs migration 13 in the SQL Editor after migration 12 (it replaces the functions with their migration 12 signatures). Older app versions keep working: they only call the functions.
