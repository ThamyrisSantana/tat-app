# 0001. Supabase (Postgres, Auth, RLS) as the backend

- **Status:** Accepted
- **Date:** 2026-11-25 (recorded 2026-12-07)

## Context

TAT keeps money records for many sellers, built and run by one person with no budget for servers. The data is relational by nature: a customer has sales, a sale has items and installments, a payment is split over installments. Totals must always add up, and one seller must never see another's customers.

## Options

1. **Firebase (Firestore + Auth)**. Good: mature Android SDK, offline cache built in. Bad: a document store makes "a payment split over installments of several sales" a multi-document transaction written in app code; rules for money live in the client or in Cloud Functions; queries for totals per customer need denormalised copies.
2. **Own server (for example Ktor + Postgres on a VPS)**. Good: full control. Bad: one person would have to run, patch, back up and secure a server, and write auth from scratch.
3. **Supabase (hosted Postgres + Auth + PostgREST)**. Good: real Postgres with constraints, transactions, views and SQL functions; Row Level Security ties every row to the signed-in user; e-mail and Google sign-in included; free plan; São Paulo region. Bad: smaller Kotlin SDK than Firebase; no offline layer, so the app builds its own; the free plan has no downloadable backups.

## Decision

Supabase. The database enforces the money rules and the per-seller isolation; the app talks to it through supabase-kt (PostgREST, Auth) and Ktor.

## Consequences

- Business rules can live in SQL functions that run in one transaction ([0003](0003-money-rules-in-sql.md)), and isolation is a database rule, not an app rule ([0004](0004-row-level-security-per-seller.md)).
- The app owns its offline copy and sync ([0005](0005-offline-first-reads.md), [0006](0006-incremental-sync.md)).
- Schema changes are SQL migrations in `supabase/migrations/`, append-only (checked by `scripts/check-migrations.sh`), run by hand in the SQL Editor; database tests run on PGlite in `supabase/tests`.
- Backups must be set up separately (roadmap, `tat-db-backup` skill).
- Only the URL and the anon key ship in the app; everything else depends on RLS being right.
