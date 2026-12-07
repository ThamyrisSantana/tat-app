# Architecture decision records

Each file here records one decision that shaped TAT: the problem, the options that were on the table, what was chosen and what it costs. They are short on purpose, so a new contributor (or a reviewer) can learn why the app looks the way it does without reading the whole history.

A record is never rewritten once accepted. When a decision changes, a new record is added and the old one is marked **Superseded by** the new one. Use [`template.md`](template.md) for a new record and number it after the last one.

| # | Decision | Status |
|---|---|---|
| [0001](0001-supabase-backend.md) | Supabase (Postgres, Auth, RLS) as the backend | Accepted |
| [0002](0002-money-in-cents.md) | Money as whole cents, never floating point | Accepted |
| [0003](0003-money-rules-in-sql.md) | Money changes go through SQL functions; the app mirrors them with shared test cases | Accepted |
| [0004](0004-row-level-security-per-seller.md) | Each seller's data is isolated by Row Level Security | Accepted |
| [0005](0005-offline-first-reads.md) | Reads come from a local copy; writes need internet | Accepted (writes to be revisited) |
| [0006](0006-incremental-sync.md) | Incremental sync with a time cursor and a deleted-rows log | Accepted |
| [0007](0007-demo-mode-repository.md) | Demo mode as a full in-memory repository | Accepted |
| [0008](0008-crash-reports-without-personal-data.md) | Crash reports with Sentry, personal data removed on the phone | Accepted |
