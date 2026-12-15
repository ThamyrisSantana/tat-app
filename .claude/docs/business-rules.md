# Business rules

Read this when a task touches installments, payments, editing, cancelling or deleting a sale, or balances.

**The database functions are the source of truth.** The app mirrors some rules in `domain/` for previews and demo mode; a mirrored rule must have the same test cases on both sides (see [testing.md](testing.md)). To change a rule, follow the `tat-db-change` skill.

| Rule | Server (SQL) | App mirror | Tests |
|---|---|---|---|
| Installment plan | `public.create_purchase` | `domain/InstallmentPlan.kt` | `shared/rule-cases/installment-plan.json` (both sides), `InstallmentPlanTest` |
| Interest | `public.create_purchase`, `public.update_purchase` | `domain/Interest.kt` (via `buildPurchase`) | `shared/rule-cases/interest.json` (both sides), `InterestTest`, `purchases.test.mjs`, `DemoEditPurchaseTest` |
| Payment split, ticked installments | `public.register_payment` | `domain/PaymentAllocator.kt` | `shared/rule-cases/payments.json` (both sides), `PaymentAllocatorTest`, `payments.test.mjs` |
| Remove payment | `public.delete_payment` | `DemoRepository` | `payments.test.mjs` |
| Cancel sale | `public.cancel_purchase` | `DemoRepository` | |
| Edit sale | `public.update_purchase`, `public.update_purchase_details` | `DemoRepository` | `purchases.test.mjs`, `DemoEditPurchaseTest`, `CartOfTest` |
| Delete sale | `public.delete_purchase` | `DemoRepository` | `purchases.test.mjs`, `DemoDeletePurchaseTest` |
| Balances | `customer_balances` view | `SalesSnapshot.customerBalances(today)` (cached per day) | `SalesSnapshotTest`, `CustomerListViewModelTest`, `balances.test.mjs` |

## Installments

- Total divided by count, rounded down to the cent; the last installment takes the difference.
- Due dates fall on the same day in following months, clamped to the end of shorter months.
- The first due date defaults to one month after the purchase.
- Cash, or 2 to 24 installments.

## Interest (decided 2026-12-08, migration 12, [ADR 0018](../../docs/adr/0018-interest-on-installments.md))

- Optional, only on a sale in installments: a percent from 0 to 100 with at most two decimals, typed in Nova venda ("Juros sobre o total"). Empty or 0 is no interest.
- Interest = items' total x percent / 100, rounded half up to the cent. The sale's total includes it, and the installments are split from that total with the rule above. Example: R$ 300,00 with 10% in 3x is R$ 330,00, 3 x R$ 110,00.
- Stored on the sale (`interest_percent`, `interest_amount`); older sales have 0. A cash sale never has interest.
- Editing (nothing paid) recalculates it over the new items; an edit that does not send the percent keeps it; switching to cash drops it.
- Shown as "Produtos" and "Juros (10%)" lines above the total on the sale and the receipt, and as "Juros nas vendas a prazo" in the reports.
- Late fees or interest for paying late are not part of this rule.

## Payments (decided 2026-12-01, migration 6)

1. What is due now is paid in full, in order: the chosen installment, or without one the oldest open installment, then every installment already overdue on the payment date. A smaller payment leaves the installment partly open.
2. Whatever is left is **split equally over the future installments**, so all of them get smaller. An installment that needs less than its share is settled and the others share the rest. Cents that do not divide go to the earliest ones.

- Order: chosen installment first, then due date, purchase order, installment number.
- A payment can never exceed what is open.
- `PaymentAllocator` takes `paidOn`. Callers: `PaymentSheet` (preview) and `SalesSnapshot.withPayment` (demo mode, the offline copy).
- Payments made before migration 6 keep their old allocation.

### Ticked installments (decided 2026-12-15, migration 17, [ADR 0026](../../docs/adr/0026-pay-ticked-installments.md))

Under "Por parcela" the seller ticks any open installments, in any order, and the payment is their total. `register_payment(p_installment_ids => …)` and `PaymentAllocator.allocate(chosenInstallmentIds = …)`:

- Only the ticked installments get money, in order of due date, sale and number, each in full before the next. Nothing is split over the others, and overdue installments that were not ticked stay as they are. Example: 3 x R$ 20,00, ticking 1 and 3 with R$ 40,00 pays 1 and 3 and leaves 2 open.
- The amount cannot exceed what the ticked ones still owe; a smaller amount leaves the last one partly open.
- A ticked installment that is no longer open for that customer (paid meanwhile, another customer's or seller's, of a cancelled sale) refuses the whole payment (`installment_not_open`, `InstallmentNotOpenException`). A list together with an installment to pay first is refused.
- It is still one payment, one row ("Pagou parcelas 1 e 3"), one queued write offline.
- Without the list (Outro valor, older builds) the two steps above apply as before.

## Remove a payment

The installments it paid go back to open (`public.delete_payment`). The payment row's remove uses it, with a `ConfirmDialog`. (Until 0.13.4 the message after a payment also had Desfazer; the owner removed it.)

## Cancel a sale

Kept, but excluded from balances (`public.cancel_purchase`). Not possible while any amount is paid.

## Edit a sale (decided 2026-12-03, migration 7)

- With **nothing paid**, `public.update_purchase` replaces customer, items, payment plan, date and note, and makes the installments again with the create rule.
- Items already in the sale keep the price they were sold for (even if the product changed price or was deactivated); added products take today's price.
- With **any amount paid**, only `public.update_purchase_details` (date and note) works. To change the rest, remove the payments first, as with cancelling.
- Canceled sales cannot be edited.

## Delete a sale (decided 2026-12-03, migration 8)

- `public.delete_purchase` removes the sale for good, with its items and installments, for a sale recorded by mistake.
- Like cancelling, a sale with any amount paid cannot be deleted until its payments are removed. A canceled sale can be deleted.
- A bot message that created the sale keeps existing, without the link (`on delete set null`).
- The app asks with a `ConfirmDialog` ("Apagar para sempre") that names the amount and the customer and points to Cancelar compra for keeping a record.

## Customers and products

- A customer's WhatsApp number is unique per seller. Removing a customer hides them and keeps their history, **except while they still owe**: a removed customer with an open installment (of a sale not cancelled) stays in Clientes and Clientes com atraso, marked "Cadastro removido", until paid off, so those lists agree with Início and A receber (which read the installments). New sales for them are refused (`create_purchase` / `update_purchase`; the app hides them in Nova venda and turns off Nova compra); payments are accepted. `customer_balances` view (migration 15) and `SalesSnapshot.customerBalances` (`CustomerBalance.removed`), [ADR 0024](../../docs/adr/0024-removed-customers-who-owe.md).
- Anonymising a customer (`anonymize_customer`, 2026-12-08, for a customer who asks to be forgotten) is for good: the name becomes "Cliente anônimo", the phone `''`, and her notes and the notes of her sales and payments are erased; amounts stay. Refused while a sale that was not cancelled has an open installment (mirrored in `SalesSnapshot.owesSomething` / `anonymized`).
- A product no sale has (cancelled ones included) can be deleted; one in a sale is only deactivated (`ProductInUseException`, [ADR 0016](../../docs/adr/0016-delete-unsold-products.md)). A new price does not change past sales.
