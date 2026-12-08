# Shared rule cases

The database functions are the source of truth for money rules, and the app mirrors some of them in
`android/app/src/main/java/br/vendas/app/domain/` for previews and demo mode. The cases here are read
by **both** test suites, so the two sides cannot drift apart:

| File | Database test (cloud and CI) | App test (CI and the owner's PC) |
|---|---|---|
| `installment-plan.json` | `supabase/tests/shared-cases.test.mjs` | `SharedRuleCasesTest` |
| `payments.json` | `supabase/tests/shared-cases.test.mjs` | `SharedRuleCasesTest` |
| `interest.json` | `supabase/tests/shared-cases.test.mjs` | `SharedRuleCasesTest` |

To change a mirrored rule, change the cases here first, then the SQL function and the Kotlin mirror
until both test suites pass. Amounts are strings in reais (`"20.00"`) so neither side rounds them.
