# 0026. A payment can pay exactly the installments the seller ticks

- **Status:** Accepted
- **Date:** 2026-12-15

## Context

The payment panel ("Registrar pagamento") lists the open installments under "Por parcela". Customers often pay a chosen set: "the first and the third", or a later one before an older one. Until now a payment only knew one installment to pay first ([ADR 0003](0003-money-rules-in-sql.md), payment rule of migration 6): whatever was left over was split equally over the future installments. So the panel could pay one installment or all of them, never "1 and 3": the extra would have been spread over 2, 3 and 4 instead of paying 3. The owner asked on 2026-12-15 for free ticking, in any order, with each payment still being one record.

## Options

1. **A list of installments on `register_payment`**: with the list, only those installments get money, each in full, in due order; without it the old rule is untouched. Good: one payment, one receipt line ("Pagou parcelas 1 e 3"), works offline as one queued write, old callers keep working. Bad: a new migration the owner runs, and a second mode to mirror in the app.
2. **One payment per ticked installment**, using the existing "installment to pay first". Good: no database change. Bad: several payment rows for one sum of money, several receipts and messages, and offline several writes that can half fail.
3. **Change the split rule** so extra money never spreads. Bad: changes what every "Outro valor" payment does, which the owner did not ask for.

## Decision

Option 1. `register_payment` gets `p_installment_ids uuid[] default null`. With a non-empty list the payment goes only to those installments, in order of due date, sale and number, each paid in full before the next; nothing is split over the others, and overdue installments that were not ticked are left as they are. The amount cannot exceed what the ticked installments still owe (`payment_exceeds_open_amount`); a smaller amount leaves the last one partly open. An id that is not an open installment of that customer (and sale, when given) refuses the payment (`installment_not_open`); the list together with `p_installment_id` is refused. Without the list, nothing changes. "Outro valor" keeps the old rule.

## Consequences

- Migration `20261215000000_pay_chosen_installments.sql` (drops the 7-argument function and creates the 8-argument one, with the same `security definer`, `money_caller()`, `search_path`, grants and idempotent `p_id`). The owner runs it in the SQL Editor before installing the build with free ticking; an older build keeps working on the new function.
- The app mirrors it in `PaymentAllocator.allocate(chosenInstallmentIds = …)`, used by `SalesSnapshot.withPayment` (demo mode, the offline copy and the fakes). `NewPayment.installmentIds` carries the list; the offline queue stores it in the payment's JSON (`PendingWriteCodec`, absent in older rows means none), and `OfflineFirstRepository` swaps installment ids made on the phone for the server's when the sale was still in the queue. `InstallmentNotOpenException` and `Refusal.INSTALLMENT_NOT_OPEN` carry the new refusal.
- Shared cases in `shared/rule-cases/payments.json` (field `installments`) run on both sides; refusals in `payments.test.mjs` and `PaymentAllocatorTest`.
- The rule is written in `.claude/docs/business-rules.md` (Payments).
