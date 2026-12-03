# Tests

Read this when a task adds or runs tests, or asks what has been verified.

## Kinds of tests

| Kind | Where | How to run | Runs in the cloud? |
|---|---|---|---|
| Unit (JUnit 4, 64 tests) | `android/app/src/test` | `./gradlew.bat testDebugUnitTest` | No (Android SDK download is blocked); CI and the owner's PC |
| UI (Compose + Hilt on demo data, 14 tests) | `android/app/src/androidTest` (`AppFlowTest`) | `connectedDebugAndroidTest` with a phone | **Never run yet**; never on an emulator |
| Database (PGlite) | `supabase/tests` | `npm test` | Yes |

Unit test files: `MoneyTest`, `PhoneNumbersTest`, `InstallmentPlanTest`, `PaymentAllocatorTest`, `PaymentCoverageTest`, `JoinNumbersTest`, `ReportsTest`, `SalesSnapshotTest`, `AuthStateTest`, `CartOfTest`, `UnsavedSaleTest`, `DemoEditPurchaseTest`, `DemoDeletePurchaseTest`.

Database test files: `rls.test.mjs`, `payments.test.mjs`, `purchases.test.mjs`, with `helpers.mjs`.

## Rules

- A rule mirrored in the app has the **same cases** in the Kotlin test and the database test (for example `PaymentAllocatorTest` and `payments.test.mjs`).
- New business logic goes into `domain/` or `SalesSnapshot` with unit tests; composables only format.
- After a failure, re-run only what failed while fixing it.
- CI (`.github/workflows/ci.yml`) runs unit tests, lint, the release build in demo mode and the database tests on every push to `master` or `feature/**` and every PR to `master`. A red check means not ready.

## Not yet checked on a phone

From 0.8.1 onward: picker X, compact calendar, partial installments, return from background, `ConfirmDialog`, payment texts, the paid-off celebration, the split of an extra payment (after migration 6), editing and deleting a sale (after migrations 7 and 8), sending the receipt to the customer's chat, the discard-sale question. TalkBack and large fonts are untested.

## Gaps (from the quality review, tests 5.5/10)

- No ViewModel or repository unit tests yet (fake `SalesRepository`, coroutines test).
- No ktlint or detekt in CI.
- UI tests never run (USB phone or Firebase Test Lab).
