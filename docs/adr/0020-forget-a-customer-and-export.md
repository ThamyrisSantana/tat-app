# 0020. A customer can be anonymised for good; the seller exports her data as spreadsheets

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Under the LGPD the seller is the controller of her customers' data and TAT the processor. Two rights had no answer in the app:

1. **A customer asks to be forgotten.** "Remover cliente" only sets `deleted_at`: name, WhatsApp number and notes stay on the server. Deleting the row is not possible either: sales, installments and payments point to it, and the seller's balances and reports need those amounts.
2. **The seller wants her data** (portability). Only "Excluir conta" existed.

## Options

For forgetting a customer:

1. **Delete the customer with her sales and payments.** Good: nothing left. Bad: reports and totals of past months change, and the money history the seller relies on is lost.
2. **Hide the data and keep it** (a flag). Good: can be undone. Bad: the data is still there, so it does not answer the request.
3. **Overwrite the personal fields for good and keep the amounts.** Good: reports stay right, the personal data is gone. Bad: cannot be undone.

For the export:

1. **A server function that returns JSON.** Good: always complete. Bad: JSON means nothing to a seller, and it needs a connection.
2. **Spreadsheets (CSV in a .zip) built on the phone from the local copy.** Good: opens in Excel or Google Sheets, works offline, no migration. Bad: holds only what the phone has synced.

## Decision

Option 3 for customers and option 2 for the export (proposed to the owner on 2026-12-08).

- `public.anonymize_customer(id)` (migration `20261208210000_anonymize_customer.sql`) sets the name to "Cliente anônimo", the phone to `''`, removes the customer's notes and the notes of her sales and payments, sets `deleted_at` and the new `anonymized_at`. Amounts, dates, products and installments do not change. It refuses with hint `customer_has_open_balance` while a sale that was not cancelled has an open installment: the seller still needs the name and number to collect. It runs as the function owner (only on rows of `auth.uid()`), so it keeps working when sellers lose direct writes on the money tables.
- The phone check now accepts `''` only when `anonymized_at` is set. The app reads an empty phone as "anonymised" (`Customer.isAnonymized`), so the local database needs no new column.
- "Apagar dados pessoais" sits under "Remover cliente" on the customer form, behind a confirmation that says it cannot be undone.
- "Exportar meus dados" in Ajustes > Conta writes six CSV files (customers, products, sales, sale items, installments, payments) into a .zip in the app's cache and opens the share sheet. Column titles follow the app's language; with a comma decimal mark the columns are split by `;`, as Brazilian spreadsheets expect. Each file starts with a UTF-8 BOM, and a cell that starts like a formula is written as text.

## Consequences

- No undo: the old values are not kept anywhere. Backups that still hold them expire within 30 days ([ADR 0011](0011-nightly-backups.md)).
- The anonymised name is stored in Portuguese and shown as is, in English too, like any customer name.
- A customer removed before this version cannot be reached in the app to be anonymised; the seller asks by email and the team runs the same update by hand in the SQL Editor (see `docs/security.md`).
- Older app versions read the empty phone without error; they only show the customer if she is active, and an anonymised one never is.
- The export holds what the phone has synced, plus sales waiting to be sent. A phone that never synced exports nothing.
- Tests: `supabase/tests/privacy.test.mjs` and the same cases in `DemoAnonymizeCustomerTest`; `DataExportTest` for the files.
