---
name: tat-security-audit
description: Security sweep of TAT - secrets in the public repo, Supabase RLS and function grants, per-seller isolation, Android manifest and logging, dependencies and CI permissions - with LGPD in mind. Use when asked for a security review, before a store release, or after a change to SQL, auth or CI.
---

# TAT security sweep

The repo is **public**, the data is personal (customers' names, phone numbers, debts) and the seller is the LGPD data controller with TAT as processor. Read `docs/security.md` (threat model, limits, backups, account deletion) and `.claude/docs/database.md` first, and update `docs/security.md` in the same PR when a finding changes it. Report to the owner in pt-BR.

## Never during the sweep

- Read, print or copy `android/local.properties`, `.jks` files, `.env` or any password. Check presence only (`test -f`, `Select-String -Quiet`).
- Ask for the service_role key, DB password, Google client secret or keystore passwords.
- Send code or data to an outside scanner without the owner's OK. Ask before downloading a tool.

## 1. Secrets and history

- `git ls-files | rg -i "local.properties|\.jks|\.keystore|\.env$|service.?account|backup|\.sql\.gz"` must be empty (except `.env.example`).
- `git log -p --all -S "service_role" -S "eyJ" -S "BEGIN PRIVATE KEY" -- . ':!*.md'` and `rg -n "eyJ[A-Za-z0-9_-]{20,}|sk_live|AIza[0-9A-Za-z_-]{30}|-----BEGIN" --hidden -g '!.git'`. The anon key is meant to be public but still never belongs in the repo (it lives in `local.properties`).
- `.gitignore` still covers `local.properties`, `*.jks`, `*.keystore`, `*.apk`, `*.aab`, `.env*`.
- A real secret found in history: tell the owner at once to **rotate it**; deleting the commit is not enough.

## 2. Database (`supabase/migrations/`)

For every table: `enable row level security` and policies by `owner_id = auth.uid()` for select/insert/update/delete (select only on the money tables). Bot tables have RLS and no policies on purpose.

For every function:
- `set search_path = ''` and fully qualified names.
- `revoke all on function … from public, anon;` then `grant execute … to authenticated, service_role;` (pattern from migration 1).
- `security definer` only where needed (`delete_my_account`, the sync and write-limit triggers, and the seven money functions of [ADR 0019](../../../docs/adr/0019-money-writes-only-through-functions.md)), and then it filters by `auth.uid()` (money functions: `public.money_caller()`) itself.
- Money tables (`purchases`, `purchase_items`, `installments`, `payments`, `payment_allocations`): select-only policy, no insert/update/delete/truncate for `anon` or `authenticated` (`money-writes.test.mjs`).
- Locks (`for update`) on rows whose money changes; amounts validated (`> 0`, not above what is open).
- Composite foreign keys keep a row from pointing at another seller's row.
- A new table that sellers insert into and that can grow without bound gets the `count_seller_write` trigger (write limits, [ADR 0010](../../../docs/adr/0010-write-rate-limits.md)), with a case in `rate-limits.test.mjs`.

Prove isolation with tests: `supabase/tests/rls.test.mjs` must have a case for each new table or function where seller B cannot read, change or call on seller A's rows. Run `npm test` in `supabase/tests`.

Open item to keep flagging until done: direct insert/update/delete on the money tables is not revoked yet (roadmap phase 4).

## 3. Android app

- `AndroidManifest.xml`: `allowBackup="false"`, no `usesCleartextTraffic`, only needed permissions, `exported` set explicitly, `FileProvider` paths narrow (receipt images only).
- Release: `isMinifyEnabled = true`; no debug-only code or demo data reachable when Supabase is configured.
- Logs: `rg -n "Log\.|println" android --glob '*/src/main/java/**'`. No customer names, phone numbers, amounts, tokens or emails in logs; keep only error types.
- Auth: Google sign-in uses a nonce; tokens stay in supabase-kt's storage; sign-out deletes the Room copy; a different account wipes it.
- Intents to WhatsApp carry only what the seller chose to send.

## 4. Dependencies and CI

- Versions in `android/gradle/libs.versions.toml` and `supabase/tests/package.json`: note anything with a known advisory (check with a web search, do not install scanners without OK).
- `.github/workflows/*.yml`: `permissions: contents: read` by default; third-party actions pinned to a major version or SHA; secrets only in the manual release workflow, never echoed; no `pull_request_target`.
- GitHub settings the owner can turn on (needs her OK): secret scanning, push protection, Dependabot alerts, 2FA.

## 5. LGPD

- Data export and account deletion exist and remove everything (`delete_my_account`), and the store's deletion web page is still due.
- Privacy policy and terms (phase 4) describe exactly what is stored.

## 6. Output

A table: finding, where (file:line or setting), severity (critical / high / medium / low), fix, who acts (Claude or owner). Fix what is clearly safe on a branch (`fix(security): …`) with a test; anything that changes behaviour or needs the owner goes in the list. Never paste a secret value in the report, only its location.
