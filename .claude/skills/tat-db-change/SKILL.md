---
name: tat-db-change
description: Change a TAT database function or table end to end - new Supabase migration, database tests, the app mirror (repository, demo mode, domain), docs, and the owner's SQL Editor step. Use for any new or changed SQL function, table, view or RLS rule.
---

# TAT database change

Every money rule in TAT lives in a SQL function (source of truth) and is often mirrored in the app for previews and demo mode. Migrations 6, 7 and 8 all followed these steps. Talk to the owner in Portuguese (pt-BR); code, commits and docs in English.

Before starting, read `.claude/docs/business-rules.md` and `.claude/docs/database.md`.

## Steps

1. **Decide the rule with the owner** when it changes what a seller sees or pays. Write the decision and its date into `.claude/docs/business-rules.md`. If it changes how rules are enforced or where they live (see [ADR 0003](../../../docs/adr/0003-money-rules-in-sql.md)), follow `tat-adr` too.

2. **Migration** (cloud is fine):
   - New file `supabase/migrations/YYYYMMDDHHMMSS_<what>.sql`, timestamp after the last one. Never edit an older migration.
   - Start with a comment block that explains the rule in plain words.
   - `create or replace function public.<name>(...) ... set search_path = ''`, fully qualified names, row locks (`for update`) where money moves. RLS by `owner_id` filters per seller; a new table gets RLS and an `owner_id`. A function that writes a money table (purchases, items, installments, payments, allocations) is the exception: sellers cannot write those tables, so it is `security definer`, starts with `v_uid uuid := public.money_caller();` and filters the row it starts from by `owner_id = coalesce(v_uid, owner_id)` ([ADR 0019](../../../docs/adr/0019-money-writes-only-through-functions.md)); `money-writes.test.mjs` fails if one is not.
   - `revoke all on function … from public, anon;` then `grant execute … to authenticated, service_role;`.
   - Errors: `raise exception '...' using errcode = 'P0001', hint = '<snake_case_reason>'` for cases the app must explain.

3. **Database tests** (cloud is fine):
   - Add cases to `payments.test.mjs`, `purchases.test.mjs` or `rls.test.mjs`, including one that proves another seller cannot reach the rows. For a rule the app mirrors (installment plan, payment split), add the cases to `shared/rule-cases/*.json` so both sides run them.
   - A new test file also goes into the `test` script of `supabase/tests/package.json`.
   - `cd supabase/tests && npm install && npm test`. All must pass.

4. **App side** (`data/` is in `android/core/data`, `domain/` in `android/core/domain`, screens in `android/feature/<area>`):
   - `data/SalesRepository` gets the operation; `OfflineFirstRepository` / `data/supabase/SupabaseRemoteDataSource` call the RPC and map each `hint` to an exception; then the local copy is refreshed.
   - `data/demo/DemoRepository` mirrors the rule in memory. If the rule computes amounts, put it in `domain/` as a pure function and use it from the demo and any preview.
   - Unit tests with **the same cases** as the database tests: through `shared/rule-cases` (`SharedRuleCasesTest`) where the rule has a file there, otherwise by hand (for example `DemoEditPurchaseTest` ↔ `purchases.test.mjs`).
   - Texts in both `core/ui/src/main/res/values/strings.xml` and `values-en/strings.xml`; confirmations through `ConfirmDialog`.
   - The cloud cannot build Android: rely on CI, or build on the owner's PC through Remote Control (`.claude/docs/build-and-release.md`).

5. **Docs, same PR**: the rule in `business-rules.md`, the migration row (status **pending**) in `database.md`, the owner's step in `roadmap.md` ("Waiting on the owner"), a line in `history.md`, and the screen in `product.md` if it changed.

6. **PR**: commits split as `feat(db): …`, `feat(data): …`, `feat(<area>): …`, `docs: …`. In the PR body, say plainly that **the owner must run the migration in the Supabase SQL Editor before installing the build**, and put a copy of the `.sql` in the project files under `migrations/` so she can paste it.

7. **After she confirms she ran it**, mark the migration as run in `database.md` and remove it from "Waiting on the owner".

## Never

- Ask for or handle the service_role key or the DB password; the owner runs SQL herself.
- Change money tables from the app with direct inserts or updates; always through a function.
