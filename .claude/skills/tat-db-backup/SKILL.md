---
name: tat-db-backup
description: Set up, check and restore TAT's Supabase database backups - a nightly encrypted dump kept in a private place (never the public repo), a restore drill, and what to do after data loss. Use when asked about backups, restoring data, or before a risky migration.
---

# TAT database backup

The data is personal (customers, phone numbers, debts) and the repo is **public**. Read `.claude/docs/database.md` first. Talk to the owner in pt-BR. Supabase's own options change: check the current Supabase docs (backups, `supabase db dump`, plans) with a web search before giving steps.

## Hard rules

- Claude never sees the database password, the connection string with the password, or the service_role key. The owner types them into her own tools or secrets.
- A dump never goes into `tat-app` (public), its Actions artifacts, its issues or any chat. Public repo artifacts can be downloaded by others.
- Every dump is **encrypted** before it leaves the machine that made it, and the owner keeps the key in her password manager.
- Ask before downloading any tool.

Chosen on 2026-12-07: route **B**, repository `ThamyrisSantana/tat-backups`, with a restore drill every night ([ADR 0011](../../../docs/adr/0011-nightly-backups.md), `docs/security.md`). Use the routes below only to revisit that choice.

## 1. Pick the route with the owner (decision card)

- **A. Nightly on her PC** (Windows Task Scheduler): `pg_dump` (from the PostgreSQL client tools) or `supabase db dump`, then encrypt with `age` or 7-Zip AES-256, keep 30 days locally in a folder outside the repo (for example `C:\backups\tat\`) and copy to her private cloud drive. Works only when the PC is on.
- **B. Nightly in GitHub Actions in a separate _private_ repository** (for example `tat-backups`, created only with her OK): the DB URL as a secret, dump, encrypt with a public `age` key (the private key stays with her), upload to private storage (her Google Drive via rclone, or a private bucket). The private repo holds only the workflow, never dumps.
- **C. Supabase Pro** daily backups (and PITR as an add-on), once the paid plan starts. Still keep A or B: a plan backup cannot be downloaded on a schedule by itself.

## 2. What the dump must cover

- Schema and data of `public` (all tables in `.claude/docs/database.md`), and `auth.users` (accounts), with roles and policies.
- Dump schema and data separately (`--schema-only`, `--data-only`) so a schema restore can be tested on its own.
- File name `tat-YYYY-MM-DD.sql.age`. Log size and row counts per table to spot a broken night.

## 3. Restore drill (monthly, and before a risky migration)

- Restore the latest dump into a scratch database: a free throwaway Supabase project or a local Postgres on her PC. Never into production.
- Compare row counts per table with production (counts only, no data in the chat).
- Run `supabase/tests` logic against it if useful, or open the app in a debug build pointed at the scratch project.
- Write the date and result in the restore drill log of `docs/security.md`, via `tat-docs-sync`.

## 4. After data loss

1. Stop writes if possible (tell the sellers to wait); do not run more migrations.
2. Find the last good dump; restore into a scratch project first and check it.
3. With the owner's explicit OK, restore into production (she runs it). Payments recorded after the dump must be re-entered: list them from sellers' receipts.
4. Write a short incident note in `docs/security.md` ("Restore drill log").

## 5. Output

The chosen route, the scripts or workflow (no secrets in them, only placeholders like `$env:TAT_DB_URL`), where backups live, the next restore-drill date, and the roadmap item "Nightly DB backup" ticked when the first encrypted backup and one restore drill both worked.
