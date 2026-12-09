# 0011. Nightly encrypted backups with a restore drill, in a private repository

- **Status:** Accepted
- **Date:** 2026-12-07

## Context

TAT runs on Supabase's free plan, which keeps no backup the owner can download. All of the sellers' records (who owes what) live in that one database; losing it means sellers lose track of real money. The app repository is public, so no dump may ever touch it, its Actions artifacts or its logs. A backup that has never been restored is not proof of anything.

## Options

1. **Supabase Pro daily backups.** Good: managed, point-in-time recovery as an add-on. Bad: US$ 25 a month before there is any revenue, and the backups cannot be downloaded on a schedule or tested by us.
2. **Nightly script on the owner's PC** (Task Scheduler, `pg_dump`, 7-Zip). Good: the data never leaves her machine. Bad: runs only when the PC is on, needs PostgreSQL tools installed, and no automatic restore test.
3. **Nightly GitHub Actions workflow in a separate private repository**, following Supabase's "Automated backups using GitHub Actions" guide, with an encrypted archive kept as an artifact and a restore into a local Supabase database on the runner every night. Good: free (a few minutes a night of a private repo's 2000 free minutes), runs with the PC off, proves the restore every time. Bad: the encrypted dumps live on GitHub, protected by her account and the archive password.

## Decision

Option 3, chosen by the owner on 2026-12-07. Repository `ThamyrisSantana/tat-backups` (private), workflow `Nightly backup` at 03:30 Brasília: `supabase db dump` of roles, schema and data through the Session pooler; restore into a throwaway `supabase db start` database and compare every table's row count with production; encrypt with 7z AES-256 (file names hidden) using a password kept as a secret and in her password manager; keep 30 days.

## Consequences

- The database password (Session pooler string) and the archive password are typed by the owner into the private repository's secrets; Claude never sees them.
- Deleted data can stay in a backup for up to 30 days; the privacy policy must say so.
- A failed dump or restore fails the run and GitHub emails the owner. Drills done by hand are logged in `docs/security.md`.
- When the paid plan starts, Supabase's own backups can be added; this workflow stays, since it is the only one tested by restoring.
- The private repository must never be made public. Files: `tat-backups/.github/workflows/backup.yml`, `scripts/row-counts.sql`, and its README for restoring by hand.

## Updates

- 2026-12-08: a failed night also opens an issue labelled `backup-failed` in the private repository that mentions the owner (or comments on the open one), and the next night that passes closes it. GitHub's own failure e-mail reaches only whoever last changed the schedule, so the issue is the alert.
