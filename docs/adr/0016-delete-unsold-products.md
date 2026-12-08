# 0016. A product never sold can be deleted; a sold one is only turned off

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Products used to be turned off ("Ativo" off), never deleted. Testing 0.10.0 on her phone, the owner asked for a way to delete a product, for example one created by mistake. A product that is in a sale cannot go: `purchase_items.product_id` points to it, the receipt and reports read its name from there, and the database refuses the delete (foreign key, error `23503`).

## Options

1. **Keep "turn off only"**. Good: nothing to build. Bad: test and mistaken products stay in the list forever.
2. **Delete only products that no sale has (cancelled sales included)**; for the others, explain and point to "Ativo". Good: no history is lost, the database already enforces it, no migration. Bad: the seller learns a product is in use only when she tries.
3. **Delete any product and keep its name on the sale items**. Good: always works. Bad: needs a migration (copy the name onto `purchase_items`), changes how receipts and reports read names.

## Decision

Option 2. "Apagar produto" in the edit dialog asks first; a product in any sale stays and the message says to turn off "Ativo" instead.

## Consequences

- `SalesRepository.deleteProduct` throws `ProductInUseException` when a sale has the product. `OfflineFirstRepository` checks the local copy first, so a sale still waiting to be sent also keeps its product; `SupabaseRemoteDataSource` turns the foreign key error into the same exception; demo mode and `FakeSalesRepository` follow `SalesSnapshot.productInUse`.
- The delete is recorded in `deleted_rows` by the existing trigger (migration 9), so other phones drop the product on their next sync. No migration.
- Tests: `ProductListViewModelTest` (deleted when never sold; kept, with the reason, when in a sale).

## Updates

- 2026-12-08 (PR #57): the owner preferred not offering a delete that will fail, so the app now knows beforehand. The products screen reads `SalesSnapshot.productIdsInSales` (local copy, sales still waiting to be sent included) and shows "Apagar produto" off and grey for a product in any sale, with the reason under it and read with it by TalkBack. This removes the downside of option 2 above (learning only on the attempt). The checks in the repositories and the database foreign key stay, for a sale made on another phone since the last sync. Tests: `ProductListViewModelTest` (button off for a sold product; error kept for the sync race) and `SalesSnapshotTest`.
