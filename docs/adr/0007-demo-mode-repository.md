# 0007. Demo mode as a full in-memory repository

- **Status:** Accepted
- **Date:** 2026-11 (recorded 2026-12-07)

## Context

The app needs to be shown and tested without a real account: in screenshots for the store and the README, in UI tests on a CI emulator, in Compose previews, and by anyone who clones this public repository without the Supabase keys. None of these may contain real customer data.

## Options

1. **A test Supabase project**. Bad: needs keys and network in CI and for every visitor; data can leak into screenshots.
2. **Mock only in tests**. Bad: previews, screenshots and visitors still need a backend.
3. **A third implementation of `SalesRepository`**, `DemoRepository`, holding sample data in memory and applying the same rules as the SQL functions, picked by Hilt when the build has no Supabase URL.

## Decision

Option 3. `SalesRepository` has three implementations: `OfflineFirstRepository` (Room + Supabase), `DemoRepository` (in memory) and, in tests, `FakeSalesRepository`.

## Consequences

- The app builds and runs from a fresh clone; UI tests and previews use demo data only.
- Every new repository operation is written three times, and demo rules are mirrors of SQL rules, so they share test cases ([0003](0003-money-rules-in-sql.md)).
- A banner says when the app is in demo mode, so nobody records real sales there.

## Updates

- 2026-12-08: demo mode is also how the public tries the app. Each latest GitHub release carries `TAT-demo.apk`, built with `-Ptat.demo=true`, which blanks the Supabase, Google and Sentry settings whatever `local.properties` holds, installs as `app.tat.demo` beside the store app, and is signed with a throwaway debug key, never the upload key. The same demo data is filmed on the CI emulator (`DemoTourTest`) for the README's GIF.
