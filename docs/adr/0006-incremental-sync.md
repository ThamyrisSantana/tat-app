# 0006. Incremental sync with a time cursor and a deleted-rows log

- **Status:** Accepted
- **Date:** 2026-12-04 (migration 9, PR #12; recorded 2026-12-07)

## Context

Each refresh used to download all of the seller's data. With hundreds of sales that is slow on mobile data and costs the seller money, while usually nothing or one row changed. A changed row is easy to find by its time; a deleted row leaves nothing to find.

## Options

1. **Always download everything**. Good: simple, always correct. Bad: data use grows with the history.
2. **Realtime subscriptions** (Supabase Realtime). Good: instant updates. Bad: a socket kept open on a phone that is mostly in a pocket; still needs a catch-up after being offline.
3. **Ask only for rows changed after a cursor, plus a log of deletions**: `updated_at` on every table, triggers that move a sale's time when its items or installments change, and a read-only `deleted_rows` table filled by triggers.

## Decision

Option 3. The cursor is the latest server change time in the copy minus a 10-minute margin, for transactions that committed late with an earlier time. Changes are merged with `SalesSnapshot.withChanges` (`data/SyncChanges.kt`).

## Consequences

- Most refreshes download a few rows instead of the whole history.
- The margin means some rows come twice; the merge is idempotent, so that is harmless.
- A full download still happens when the copy is new, on pull to refresh, once a day, and when the server lacks migration 9, so any drift heals itself.
- Tests on both sides: `SyncChangesTest` (merge) and `sync.test.mjs` (triggers and `deleted_rows` per seller).
