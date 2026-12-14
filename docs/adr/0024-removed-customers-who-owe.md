# 0024. A removed customer who still owes stays in the lists

- **Status:** Accepted
- **Date:** 2026-12-09

## Context

Removing a customer sets `deleted_at` and hid them from every customer list, even with installments still open. Início and A receber read the open installments directly, so they kept showing the late installment, while Clientes and Clientes com atraso (built from the balances) showed nobody: the owner saw "0 com parcela vencida" next to a late customer on the home screen. A debt does not stop existing because the customer was removed, and the seller still needs to charge and receive it.

## Options

1. **Keep a removed customer who owes in the balances**, marked removed, until paid off. Good: every screen agrees, existing data is fixed without a migration of data, payments keep working. Bad: a removed customer shows in the list for a while.
2. **Refuse removal while the customer owes** (like `anonymize_customer`). Good: no removed debtor ever exists. Bad: does not fix customers already removed with open installments, and needs a database rule on a plain table update.
3. **Hide removed customers everywhere**, Início and A receber included. Bad: hides money the seller is owed.

## Decision

Option 1. `SalesSnapshot.customerBalances` and the `customer_balances` view keep a removed customer whose open amount is above zero, with `removed = true`. Such a customer takes no new sale (the database already refuses it); the app hides them in Nova venda and turns off Nova compra.

## Consequences

- `CustomerBalance.removed`, `SalesSnapshot.customerBalances` and migration `20261209000000_balances_keep_removed_debtors.sql` carry the rule; tests in `SalesSnapshotTest`, `CustomerListViewModelTest`, `NewPurchaseViewModelTest` and `supabase/tests/balances.test.mjs`.
- The remove dialog says a customer with an open installment stays listed until paid off.
- Option 2 can still be added later on top of this one.
