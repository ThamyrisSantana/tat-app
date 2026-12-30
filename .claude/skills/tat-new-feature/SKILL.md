---
name: tat-new-feature
description: Build a new TAT feature or screen end to end following the project's patterns - route, Hilt ViewModel with AutoLoader, repository in all three implementations, domain rule with tests, design-system components, strings in pt-BR and en, accessibility, docs and PR. Use when adding a screen, a button that does something new, or any user-facing feature.
---

# TAT new feature

Read `.claude/docs/product.md`, `architecture.md` and `design-system.md` first; `business-rules.md` if money is involved. Talk to the owner in pt-BR.

## 1. Agree on behaviour

Write down in pt-BR, in 3 to 6 lines, what the seller sees and can do, and the edge cases (no internet, demo mode, a customer who owes nothing, a canceled sale, a sale with payments). If the feature changes a rule or what a seller pays, it is the owner's decision: ask once with a decision card and keep working on the recommended option.

## 2. Data first

- Needs a new SQL function or table → follow `tat-db-change` first.
- Rule with numbers → pure function in `domain/` (or `SalesSnapshot` for indexes over the cached data) with JUnit tests.
- Repository: add to `SalesRepository`, then `OfflineFirstRepository` (Supabase, then refresh) and `DemoRepository` (in-memory mirror).

## 3. Screen

- Route: `@Serializable` in `ui/navigation/Routes.kt`, wired in `VendasApp.kt`.
- A new screen area is a new module `android/feature/<area>/` (`build.gradle.kts` with `id("tat.android.feature")` and namespace `br.vendas.app.feature.<area>`, an `include` in `settings.gradle.kts`, a line in `appModules` in `app/build.gradle.kts`); a screen in an existing area goes into that module. A feature never imports another feature: move shared pieces to `core/ui`. Package `ui/<area>/` with `<Name>Screen.kt` and one `@HiltViewModel` in `<Name>ViewModel.kt` exposing `loader` (`AutoLoader`/`LoadState`); heavy work on `Dispatchers.Default`.
- Errors through `text.friendlyError(e)` with `AppText` and the date from `Clock`, both in the `@Inject` constructor; confirmations and undo through `UserMessages` and `ConfirmDialog`.
- Components from `ui/design/` (module `core/designsystem`) only: `Panel`, `ListRow`, `PrimaryButton`/`SecondaryButton`, `PillTabs`, `SegmentedChoice`, `AddButton`, `DialogTitle`/`DialogConfirmButton`/`DialogDismissButton`, `DateChip`. Tokens only (`AppTheme.colors.*`, `AppTheme.type.*`).
- Save buttons: busy and disabled states; a hint says what is missing.
- Leaving a screen with typed data asks first (like "Descartar esta venda?").
- Keep files small: split a screen over about 400 lines into composables in the same package.

## 4. Text and accessibility

- Every text in `core/ui/src/main/res/values/strings.xml` (pt-BR, the main language) and `values-en/strings.xml` (import `br.vendas.app.core.ui.R`); `<plurals>` for counts; money with `Money.format()`, dates with `formatShort/formatFull/formatLong`.
- Roles on clickables, `selectable` for choices, 48dp targets, `contentDescription` on icon buttons, `heading()` on titles. Run `tat-a11y-audit` on the new files.

## 5. Tests and checks

- Unit tests for the rule and for any ViewModel decision; a demo test (`Demo*Test`) when the demo mirrors SQL; add a step to `AppFlowTest` for a main flow.
- `tat-tests` for where to run them. CI must be green.

## 6. Finish

- `tat-docs-sync`: `product.md` row for the screen, rules, roadmap item ticked, and a line in the version's `docs/releases/<versionName>.md` when the PR goes to a `release/v*` branch.
- Commits: `feat(db)`, `feat(data)`, `feat(<area>)`, `test`, `docs`. PR to `master` with what to test on the phone (`tat-phone-test-plan`).
- Run `tat-code-review` on the branch before saying it is ready.
