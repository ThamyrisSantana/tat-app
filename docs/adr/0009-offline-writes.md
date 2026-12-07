# 0009. Sales and payments are saved offline and sent later, exactly once

- **Status:** Accepted (the owner chose this scope on 2026-12-07). Supersedes the "writes need internet" half of [0005](0005-offline-first-reads.md).
- **Date:** 2026-12-07

## Context

[0005](0005-offline-first-reads.md) made reads work offline and left writes online only. In practice the seller records a sale or a payment at the customer's door, often with weak or no signal, and today she has to remember it and type it again later. Writes offline bring three problems that reads did not have:

1. **Duplicates.** A request can reach the server while the answer is lost. Sending it again must not record the payment twice.
2. **Order.** A payment can depend on a sale recorded a minute earlier, also offline.
3. **Conflicts.** By the time a payment is sent, the same installments may have been paid from another phone, so the server refuses it ("more than what is open").

## Options

1. **Keep writes online only.** Simple, but the main field use case keeps failing.
2. **Write straight into Room and sync tables both ways** (a general sync engine). Good: every operation works offline. Bad: money rules would run on the phone against stale data, and merging two phones' rows needs conflict rules per table; the SQL functions would no longer be the only way money changes ([0003](0003-money-rules-in-sql.md)).
3. **A queue of operations**: the phone stores "create this sale" or "register this payment" with an id generated on the phone, shows it at once on screen using the app's mirrored rules, and a background job sends the queue in order through the same SQL functions. The server ignores an id it has already applied.

## Decision

Option 3, for new sales and payments first.

- **Operation id.** The phone generates the sale's or payment's UUID. `create_purchase` and `register_payment` take it as `p_id`; when a row with that id already exists for the seller, they return it without doing anything (idempotent). Old app versions still work: `p_id` defaults to a new id.
- **Queue.** A Room table `pending_operations` (id, kind, JSON payload, created at, attempts, last error), sent oldest first, one at a time, stopping at the first failure that is not a network error so a payment never jumps ahead of its sale.
- **Sender.** WorkManager, with a "network connected" constraint and exponential backoff, so the queue is sent even if the app is closed. Saving also tries to send at once when online.
- **On screen.** Pending operations are applied over the saved copy with the app mirrors (`InstallmentPlan`, `PaymentAllocator`), the same code demo mode uses, and marked "Aguardando envio" until the server confirms.
- **Conflicts.** The server stays the source of truth. An operation it refuses stays in the queue as failed, with the reason in plain words, and the seller chooses to discard it; nothing is changed behind her back.

## Consequences

- A new migration (`p_id` on both functions) that the owner must run before installing the build.
- Sign-out with pending operations warns before deleting them, since they exist only on the phone.
- Tests: idempotency on PGlite (calling twice returns the same id and records once), queue order and retry in unit tests, a UI test that records a payment offline and sees it sent once when back online.
- Edits, cancellations, deletions, new customers and new products still need internet; each can join the queue later with the same pattern.
