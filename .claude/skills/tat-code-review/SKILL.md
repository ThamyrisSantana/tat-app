---
name: tat-code-review
description: Review a TAT change (branch, PR or working tree) for bugs and for breaking any of the project's fixed rules - business rules, SQL/app mirror, design tokens, strings in both languages, accessibility, security, docs and commit style. Use when asked to review code, before opening or merging a PR, or to check that a change breaks no predefined rule.
---

# TAT code review

Goal: find real bugs and every place the change breaks a rule the owner has fixed. Report to the owner in pt-BR; comments on GitHub only if she asks, in English, ending with the Claude Code footer.

## 1. Get the change

- PR: `gh api repos/ThamyrisSantana/tat-app/pulls/<n>` and `gh api repos/ThamyrisSantana/tat-app/pulls/<n>/files --paginate`, or fetch the branch and `git diff origin/master...<branch>`.
- Read `CLAUDE.md` and the topic files the index names for the areas touched. Read the changed files whole, not only the hunks.

## 2. Correctness

- Trace each changed path with real values: money in cents, the last installment, month ends (31st → 28/29 Feb), leftover cents, partial payments, overdue vs future, a canceled sale, a sale with payments, offline, demo mode, a different signed-in account.
- Coroutines: work off the main thread (`AutoLoader` on `Dispatchers.Default`), no blocking calls in composition, errors through `text.friendlyError`; the date from an injected `Clock` or `LocalClock`, never `LocalDate.now()` (ADR 0020).
- State: what survives a trip to the background, rotation, process death (the sale being typed is kept in `SavedStateHandle`, see architecture.md).
- Every new repository operation exists in `SalesRepository`, `OfflineFirstRepository` and `DemoRepository`, and refreshes the local copy after a write.

## 3. Rule checklist (each item: pass, fail with file:line, or n/a)

| # | Rule | Source |
|---|---|---|
| 1 | Business rule matches `business-rules.md`; SQL is the source of truth and the app mirror computes the same result | business-rules.md |
| 2 | Same test cases in Kotlin and in `supabase/tests` for a mirrored rule (in `shared/rule-cases` where the rule has a file); new database test files in `package.json` | testing.md |
| 3 | No old migration edited; new migration has `search_path = ''`, revoke/grant, RLS by `owner_id`, hints mapped in `SupabaseRemoteDataSource` | supabase/CLAUDE.md |
| 4 | Money only through SQL functions; `Money.format()` for display; no `Double` for money | architecture.md |
| 5 | Tokens only: no `Color(0x…)`, `Color.White`, inline `fontSize` in screens | design-system.md |
| 6 | Every modal is a bottom panel: confirmations use `ConfirmDialog`, forms and pickers `AppSheet` + `FormField` + `SheetActions`, no centred dialogs; save buttons show busy and disabled | design-system.md |
| 7 | Accessibility: roles, `selectable`, 48dp, `contentDescription`, headings (run `tat-a11y-audit` on the changed files) | design-system.md |
| 8 | Every new text in `values/strings.xml` **and** `values-en/strings.xml` (in `core/ui`, or `core/designsystem` for a component), counts with `<plurals>`, no hard-coded user text, `stringResource` in composables | android/CLAUDE.md |
| 9 | Dates with `formatFull/Short/Long`, locale from `LocalLocale.current.platformLocale` | architecture.md |
| 10 | One `@HiltViewModel` per screen; business logic in `domain/` or `SalesSnapshot` with tests; composables only format; module rules: no Android in `core/domain`, no feature importing another feature, shared build settings in `build-logic` | architecture.md, ADR 0014 |
| 11 | No secrets, no `local.properties`, no personal data in logs (run the quick part of `tat-security-audit`) | CLAUDE.md |
| 12 | "Credit sale, not a loan" wording in any user or store text | product.md |
| 13 | Docs updated in the same PR for every changed fact (`tat-docs-sync`); no new lines in the frozen `history.md` | CLAUDE.md |
| 14 | Commits small, Conventional Commits, English, attribution lines; version bump in its own commit | CLAUDE.md |
| 15 | A new migration is called out in the PR body and in `roadmap.md` as an owner step | CLAUDE.md |
| 16 | CI green on the head commit | build-and-release.md |
| 17 | A change to a business rule, technology or architecture decision has a new, superseding or updated record in `docs/adr/` (`tat-adr`); no accepted record contradicts the code | docs/adr/README.md |

## 4. Verify before reporting

Each finding needs a concrete failure: inputs → wrong result, or the exact rule and line it breaks. Drop anything you cannot show. Run what runs in the cloud (`npm test` in `supabase/tests`) and read CI for the Kotlin side.

## 5. Output

Findings first, most severe first: severity (bug / rule broken / nit), file:line, what goes wrong, suggested fix. Then the rule checklist as a compact table. When asked to fix, fix on the PR's branch in small commits and re-check the affected rules.
