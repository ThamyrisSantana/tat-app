# 0018. Interest on a sale in installments, as a percent of the total

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Sellers who sell on credit often charge more when the customer pays in installments ("no prazo é 10% a mais"). Until now TAT only split the items' total, so a seller who charges interest had to raise the product prices by hand or not record the extra at all, and the receipt and the reports did not match what the customer owed. The rule moves money, so it must live in the database ([ADR 0003](0003-money-rules-in-sql.md)) and be mirrored in the app for the preview, the offline queue and demo mode.

## Options

1. **Percent of the total, once**: the seller types 10 and R$ 300,00 in 3x becomes R$ 330,00. Good: how these sellers already talk, easy to explain to the customer and to check on the receipt. Bad: the same percent for 2x or 12x, unless she types another.
2. **Percent per month (Price table)**: as stores quote "2,99% a.m.". Good: grows with the number of installments. Bad: compound interest is hard to explain and to check by hand; rounding of each installment needs its own shared cases.
3. **Fixed amount in reais**: she types R$ 30,00. Good: simplest arithmetic. Bad: she has to work out the amount herself for each sale.
4. **Type the price on credit**: she types R$ 330,00 and the difference is the interest. Good: matches a price list "à vista / a prazo". Bad: easy to type a total smaller than the items, and the percent is not visible.

## Decision

Option 1, chosen by the owner on 2026-12-08: an optional percent (0 to 100, at most two decimals) on top of the items' total, only on a sale in installments, rounded half up to the cent. `total_amount` includes it and the installments are split from that total with the usual rule. Late fees are not part of this decision.

## Consequences

- `purchases` has `interest_percent numeric(5, 2)` and `interest_amount numeric(10, 2)`, both 0 by default, so older sales and a sale without interest behave as before; a check keeps them at 0 on a cash sale (migration 12, `20261208180000_purchase_interest.sql`).
- `create_purchase` takes `p_interest_percent` (default 0). `update_purchase` takes it with default null meaning "keep the sale's percent", so an older app editing a sale does not drop its interest; switching the sale to cash drops it.
- Because `total_amount` already includes the interest, balances, payments, reminders and the sales reports need no change; the reports show the period's interest as its own line.
- The app keeps the percent in basis points (1050 = 10.5%) and the interest in cents (`domain/Interest.kt`, `Purchase.interest`, `Purchase.subtotal`). `shared/rule-cases/interest.json` holds the cases both sides run (`shared-cases.test.mjs`, `SharedRuleCasesTest`); `purchases.test.mjs` and `DemoEditPurchaseTest` cover editing.
- The app sends `p_interest_percent` on a new sale only when there is interest, and on an edit always (with a retry without it when the server lacks migration 12 and the sale has none), so the migration must run before the build that uses it.
