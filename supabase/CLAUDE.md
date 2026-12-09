# supabase/: rules for SQL and database tests

Loaded when you work under `supabase/`. The full picture is in [`.claude/docs/database.md`](../.claude/docs/database.md) and [`.claude/docs/business-rules.md`](../.claude/docs/business-rules.md). For any change, follow the `tat-db-change` skill.

- **Migrations are append-only** (CI's `check-migrations.sh` and the Claude hook enforce it). Never edit a migration that is already in `master`; add a new file `YYYYMMDDHHMMSS_<what>.sql` with a timestamp after the last one.
- Replace functions with `create or replace function ... set search_path = ''` and fully qualified names (`public.purchases`). Functions run as the caller, so RLS by `owner_id` does the per-seller filtering, except the money functions: sellers cannot write the money tables (select-only policy, no write grants), so the functions that write them are `security definer`, start with `v_uid uuid := public.money_caller();` and filter the row they start from by `owner_id = coalesce(v_uid, owner_id)` ([ADR 0019](../docs/adr/0019-money-writes-only-through-functions.md)); every new table gets RLS by `owner_id`.
- After each function: `revoke all on function public.<name>(<args>) from public, anon;` and `grant execute on function public.<name>(<args>) to authenticated, service_role;`.
- Money tables change only through SQL functions. Raise errors with an `errcode` and, for a case the app must explain, a `hint` (for example `purchase_has_paid_installments`) that `data/supabase/SupabaseRemoteDataSource.kt` maps to an exception.
- The owner runs each migration by hand in the Supabase SQL Editor. Never ask for the service_role key or the DB password.
- Tests run in the cloud: `cd supabase/tests && npm install && npm test` (PGlite). `helpers.mjs` loads every migration in this folder by name order. Add cases to `payments.test.mjs`, `purchases.test.mjs` or `rls.test.mjs`; for a rule mirrored in the app, add them to `shared/rule-cases/` instead.
- A rule mirrored in the app (`domain/`, `DemoRepository`) gets the same test cases on both sides.
