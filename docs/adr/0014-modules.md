# 0014. The app is split into core and feature modules

- **Status:** Accepted
- **Date:** 2026-12-07

## Context

Until version 0.9.0 all the Kotlin code lived in one Gradle module, `:app`, about 17 500 lines with tests in packages (`domain/`, `data/`, `ui/<area>/`). Packages are only a naming convention: nothing stopped a screen from reaching into another screen's internals, or the business rules from importing Android. Every edit also recompiled and re-ran Hilt's and Room's code generation over the whole app, because Gradle and Kotlin only skip work at module boundaries. The owner builds on a PC with about 6 GB of RAM, so build time is felt every day.

## Options

1. **Keep one module, guard the packages with a lint or detekt rule.** Good: no build change. Bad: the rule only warns after the fact, and the build stays as slow as it is.
2. **Split by layer only** (`:domain`, `:data`, `:ui`). Good: few modules. Bad: every screen still lives in one big `:ui` module, so a change to any screen rebuilds all of them.
3. **Split by layer and by screen area** (`:core:*` shared below, one `:feature:*` per area above, `:app` on top), with the shared build settings in convention plugins. Good: dependencies are checked by the compiler, a feature edit rebuilds only that feature and the app, the business rules compile and test on a plain JVM. Bad: more build files, per-module overhead (measured below: at today's size it outweighs the saved work), and texts and test helpers that need a home every module can reach.

## Decision

Option 3. Modules, with the Kotlin packages unchanged:

| Module | Holds | Depends on |
|---|---|---|
| `:core:domain` | Business rules (`domain/`), pure Kotlin: no Android | nothing |
| `:core:data` | Repository, sync, Room copy, offline queue, Supabase and demo (`data/`), `AppConfig` | domain |
| `:core:crash` | Sentry and the personal-data scrubber (`crash/`) | nothing |
| `:core:reminders` | The daily charge reminder ([ADR 0013](0013-daily-reminders.md)): settings, WorkManager job, notification and its texts (`reminders/`) | domain, data, ui |
| `:core:designsystem` | Theme, fonts, shared components (`ui/theme`, `ui/design`) and their few texts | domain |
| `:core:ui` | The app's texts, loading states, errors, formatting, WhatsApp, routes, the payment sheet (`ui/common`, `ui/navigation`, `ui/payments`) | domain, data, designsystem, crash |
| `:core:testing` | Fakes and rules for unit tests (`testing/`), only a test dependency | domain, data, ui |
| `:feature:<area>` | One per screen area: login, dashboard, customers, purchases, receipt, receivables, reports, products, notices, settings | the core modules, never another feature |
| `:app` | `Application`, `MainActivity`, navigation host, bottom bar, Hilt wiring of demo or Supabase (`di/`) | everything |

The shared settings (SDK levels, Java 17, Compose, Hilt, Kover) live in convention plugins in `android/build-logic` (`tat.jvm.library`, `tat.android.library`, `tat.android.compose`, `tat.android.hilt`, `tat.android.feature`), so a module's own `build.gradle.kts` is a few lines.

## Consequences

- **Rules the compiler now enforces:** `domain` cannot use Android; a feature cannot import another feature (shared pieces move to `:core:ui` or `:core:designsystem`); `internal` means "this module only".
- **Texts:** almost all texts stay in one file per language in `core/ui/src/main/res` (easy to translate and to review), with the design components' texts in `core/designsystem`. Code imports `br.vendas.app.core.ui.R` (and `br.vendas.app.core.designsystem.R as DesignR` where it needs a component text). Adding a text changes the `R` class every feature reads, so features recompile; editing an existing text does not. `scripts/check-strings.mjs` checks every module's texts and refuses a name defined in two modules.
- **Build time did not get faster at this size.** The Build time workflow (`scripts/build-time.sh`, master against the branch on the same runner) measured a clean build 21% slower (44.7 → 54.2 s), edits inside a screen about the same (5.1 → 5.5 s), an edit inside a business rule 12% faster (5.2 → 4.6 s), and a new public function in a design component twice as slow (4.1 → 9.3 s), because it rebuilds every feature, each running Hilt's KSP. The single module rebuilt in about 5 s already, so per-module overhead outweighs the work saved; the split pays for itself through enforced boundaries and isolated tests now, and in build time only as the code grows. Numbers in `.claude/docs/build-and-release.md`. `org.gradle.parallel` is on, and KSP runs without its incremental mode (`ksp.incremental=false`), which failed in `:app` after a feature edit.
- **Coverage:** every module applies Kover and `:app` merges them (`kover(project(...))`) into two report variants every module defines: "core" (its minimum unchanged) and "full" (the whole app, which replaces the old "debug" report, since the JVM module has no debug build).
- **Lint** runs from `:app` with `checkDependencies`, so it still covers every module; ktlint, detekt and the Compose stability report read every module (`config/compose-stability.conf` moved from `app/`).
- **Compose stability:** the Compose compiler only infers stability for classes it compiles, and `:core:domain` is not a Compose module, so `config/compose-stability.conf` declares `br.vendas.app.domain.*` stable (immutable data classes with read-only lists). Without it, seven screen-state classes became unstable in the first CI run of the split; keep domain models immutable.
- `BuildConfig` exists only in `:app`: values a feature needs (demo mode, Google client id, version name) reach it through `AppConfig`, provided in `di/DataModule.kt`.
- A new screen area is a new `:feature:<area>` folder with a three-line `build.gradle.kts`, an `include` in `settings.gradle.kts` and a line in `:app`'s module list.
