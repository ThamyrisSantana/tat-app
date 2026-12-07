# 0005. Reads come from a local copy; writes need internet

- **Status:** Accepted for reads. The "writes need internet" part is superseded by [0009](0009-offline-writes.md) on 2026-12-07 for sales and payments.
- **Date:** 2026-11 (recorded 2026-12-07)

## Context

Sellers use cheap phones and mobile data, often on the street or at a customer's house. Opening the app to check what a customer owes must work with weak or no signal. Writes are harder offline: a payment recorded on the phone must reach the server exactly once, and two phones could change the same sale.

## Options

1. **Online only**. Bad: the app is useless without signal, exactly when the seller needs to check a balance.
2. **Full offline (reads and writes)**: a queue of pending writes, sent later. Good: best experience. Bad: needs idempotent writes, conflict rules and more tests; too much for the first version.
3. **Offline reads, online writes**: a Room copy of the seller's data, shown at once and refreshed in the background; writes go to the server and then refresh the copy.

## Decision

Option 3 for now. `OfflineFirstRepository` reads from Room (kept in memory as `SalesSnapshot` after the first load), refreshes when the copy is older than 15 seconds, after every change and on pull to refresh, and shows a red banner with the last update time when offline. Writes call the SQL functions first.

## Consequences

- Balances and lists open instantly and work offline; `OfflineFlowTest` checks the banner with saved data still on screen.
- A sale or payment cannot be saved without internet; the seller sees a clear error and can try again.
- Signing out deletes the copy, and the copy records its owner so it is wiped if another account signs in.
- Moving to option 2 needs an operation id generated on the phone, so a retried write is not applied twice.
