# android/: rules for Kotlin and resources

Loaded when you work under `android/`. The full picture is in [`.claude/docs/architecture.md`](../.claude/docs/architecture.md) and [`.claude/docs/design-system.md`](../.claude/docs/design-system.md).

- **This folder cannot build in the cloud container** (dl.google.com is blocked). Build on the owner's PC through Remote Control or rely on CI; never start an emulator there (the UI tests run on one in CI). See [`.claude/docs/build-and-release.md`](../.claude/docs/build-and-release.md).
- Never read, print or commit `local.properties`.
- One `@HiltViewModel` per screen, in its own `<Name>ViewModel.kt`; the screen observes `loader` (`AutoLoader`/`LoadState`). Errors through `text.friendlyError(e)`, messages through `UserMessages`. The date comes from an injected `Clock` (`clock.today()`; `today()` from `ui.common` in composables) and texts outside composables from an injected `AppText`, never `LocalDate.now()` or a global (ADR 0020).
- Business rules go in `domain/` or `SalesSnapshot` as pure functions with unit tests. Composables only format. A rule the database also has must match its SQL function (see [`.claude/docs/business-rules.md`](../.claude/docs/business-rules.md)).
- A new repository operation goes into `SalesRepository`, `OfflineFirstRepository` and `DemoRepository`.
- Colours and type through `AppTheme.colors.*` / `AppTheme.type.*` only. Every modal is a panel from the bottom: confirmations use `ConfirmDialog`, forms and pickers `AppSheet` with `FormField` and `SheetActions`; never a centred dialog.
- Modules (see `architecture.md`): business rules in `core/domain` (no Android), data in `core/data`, shared UI in `core/ui` and `core/designsystem`, one `feature/<area>` per screen area. A feature never imports another feature. Shared build settings go in the convention plugins in `build-logic/`, not in a module's `build.gradle.kts`.
- Every new text in `core/ui/src/main/res/values/strings.xml` (pt-BR) **and** `values-en/strings.xml` (a design component's text in `core/designsystem` instead); counts use `<plurals>`. Use `stringResource` in composables.
- Money with `Money.format()`, dates with `formatFull/formatShort/formatLong`, locale with `LocalLocale.current.platformLocale`.
- Every clickable has a `role`, touch targets are at least 48dp, icon buttons have `contentDescription`, headings use `semantics { heading() }`.
- Style is checked by ktlint in CI (`scripts/ktlint.sh`, rules in `android/.editorconfig`); the Claude hook formats each edited file when the jar is present. No inline fully qualified names. Lint must report no errors, and detekt (`scripts/detekt.sh`, rules in `android/config/detekt/`) no new findings.
- Version bumps (`versionCode`/`versionName` in `app/build.gradle.kts`) are their own commit.
- Unit tests: `testDebugUnitTest` runs the Android modules, `:core:domain:test` the pure Kotlin one; run both.
