---
name: tat-tests
description: Write and run TAT tests - which kind of test a change needs (Kotlin unit, Compose UI, PGlite database), where each runs (cloud, CI, owner's PC), and how to re-run only what failed. Use when adding tests, running them, or checking a change is covered.
---

# TAT tests

Read `.claude/docs/testing.md` first. Talk to the owner in pt-BR; code and test names in English.

## 1. Pick the tests the change needs

| The change touches… | Add or update |
|---|---|
| A SQL function, table, view or RLS rule | `supabase/tests/*.test.mjs` (and follow `tat-db-change`) |
| A rule in `domain/` or `SalesSnapshot` | JUnit test in `android/core/domain/src/test/java/br/vendas/app/domain/` or `android/core/data/src/test/java/br/vendas/app/data/` |
| A rule that exists in SQL **and** in the app | the **same cases** on both sides (e.g. `PaymentAllocatorTest` ↔ `payments.test.mjs`) |
| `DemoRepository` behaviour | `test/.../data/demo/Demo*Test.kt` |
| A ViewModel decision (what the screen allows, e.g. `UnsavedSaleTest`) | pure helper + JUnit test next to the screen's package |
| A ViewModel's loading, errors, saving or undo | `<Name>ViewModelTest` with `FakeSalesRepository`, `MainDispatcherRule` and Turbine (see "ViewModel tests" in `testing.md`) |
| A whole user flow | `android/app/src/androidTest/.../AppFlowTest.kt` (demo data; runs on an emulator in CI, never on the owner's PC) |

Each test case names the rule in plain words (`fun extraMoneyIsSplitOverFutureInstallments()`), covers the edges (zero, exact amount, leftover cents, last installment, month end, other seller's rows) and asserts exact `Money` values, never floating-point.

## 2. Run them

| Tests | Where | Command |
|---|---|---|
| Database | cloud or PC | `cd supabase/tests && npm install --no-audit --no-fund && npm test` |
| One database file | cloud or PC | `node payments.test.mjs` (inside `supabase/tests`) |
| Kotlin unit | owner's PC via Remote Control, or CI | `./gradlew.bat testDebugUnitTest :core:domain:test --no-build-cache` |
| One Kotlin class | owner's PC | `./gradlew.bat :core:domain:test --tests "br.vendas.app.domain.PaymentAllocatorTest"` (a ViewModel test: `:feature:<area>:testDebugUnitTest --tests ...`) |
| UI | a real phone over USB, or Firebase Test Lab, only with the owner's OK | `./gradlew.bat :app:connectedDebugAndroidTest` |

- The cloud container cannot run Gradle (dl.google.com is blocked). For Kotlin tests from the cloud, push the branch and read the CI result: `gh api "repos/ThamyrisSantana/tat-app/commits/<sha>/check-runs" --jq '.check_runs[] | "\(.name) \(.conclusion)"'`. On failure, download the `android-reports` artifact of that run.
- A new database test file must be added to the `test` script in `supabase/tests/package.json`, or it silently never runs. Migrations are loaded from the folder by themselves.
- A mirrored rule's cases go in `shared/rule-cases/*.json` (read by `SharedRuleCasesTest` and `shared-cases.test.mjs`).
- For a failed CI run, read the annotations (`file:line` per problem) instead of the whole log; the command is in `.claude/docs/build-and-release.md`.
- After a failure, re-run only what failed while fixing it. Say so in one line.
- Never skip, `@Ignore` or delete a test to get green.

## 3. Report

Say how many tests ran and passed per kind, what is new, and what was not run (for example "UI tests not run: no phone"). Update the counts in `.claude/docs/testing.md` when they change.
