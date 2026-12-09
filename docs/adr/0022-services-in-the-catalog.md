# 0022. Services share the catalog with products, and texts are gender-neutral

- **Status:** Accepted
- **Date:** 2026-12-09

## Context

The owner widened TAT's audience from resellers to anyone self-employed who sells on credit, service providers included (manicurists, hairdressers, builders). The app spoke only of "produtos" and assumed a woman seller and women customers ("Obrigada", "das clientes", "a cliente", "sua loja"). A service has no stock and is usually sold once per sale.

## Options

1. **A product/service type on each item** (new column, migration, a switch in the dialog, quantity hidden for services). Good: the app can treat services differently later. Bad: a migration the owner must run, a change in three repositories and the database, for no behaviour that needs it today.
2. **One catalog for both, with neutral words.** Good: no migration and no code path change; TAT has no stock, and quantity already defaults to 1, so a service is just an item sold once. Bad: the app cannot tell a product from a service (reports show them together).

## Decision

Option 2. The "Produtos" tab becomes "Catálogo", and texts say "item" or "produto ou serviço". Every user-facing text is gender-neutral: "você", "seu negócio", "quem compra", "a pessoa", "clientela"; "cliente" and "venda" stay.

## Consequences

- No migration; the code name `products` stays (internal).
- The rule on neutral wording lives in [product.md](../../.claude/docs/product.md) and applies to every new text in `core/*/res/values*/strings.xml`.
- Demo data has two services (Escova sold in 2x, Manicure paid in cash) in `DemoRepository.seed()`; UI tests that click "Camiseta" or "2x Caneca + 1 item" still find them.
- "Cliente anônimo" stays: it is the name written by the database function `anonymize_customer` (migration 13), so changing it needs a migration.
- If a real difference between products and services is ever needed (stock, duration, scheduling), supersede this record with option 1.
