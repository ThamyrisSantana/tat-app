# 0020. "Today" and the translated texts are injected, not global

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Much of TAT depends on the date: what is overdue, what is due this week, which month the reports open on, the demo data. Until 0.12.0 every one of those places called a global `today()` (`LocalDate.now` in the shop's time zone). ViewModels and helpers outside the screens also built their messages through a global `AppText` object that `VendasApplication` set up and unit tests replaced through `useForTests`.

Both were hidden inputs. A ViewModel test could not choose the day, so a test about "late" installments had to build dates around the real calendar and could start failing on another day; and a test that forgot `MainDispatcherRule` crashed on the uninitialised `AppText` instead of failing clearly. The UI tests had the same gap: no way to fix the day the app thinks it is.

## Options

1. **Keep the globals, add setters for tests.** Good: no constructor changes. Bad: global mutable state shared between tests, and nothing in a constructor says what a class depends on.
2. **Inject `java.time.Clock` and an `AppText` interface through Hilt.** Good: standard Java and Hilt, each dependency visible in the constructor, a test passes its own values. Bad: every ViewModel and repository that uses them gets one or two more constructor parameters.
3. **A custom `TimeSource` interface.** Good: could return `LocalDate` directly. Bad: reinvents `Clock`, which `java.time` already accepts everywhere (`LocalDate.now(clock)`, `OffsetDateTime.now(clock)`).

## Decision

Option 2. `Clock` (provided by `di/ClockModule` in `core/data` as `SHOP_CLOCK`, the system clock in the shop's time zone) and `AppText` (an interface in `core/ui`, bound to `ResourceText` by `di/TextModule`) are constructor parameters of the ViewModels, repositories and workers that need them. Composables read the day from `LocalClock` (provided in `MainActivity` from the same injected clock) and build texts outside `stringResource` through `rememberAppText()`.

## Consequences

- Unit tests pass `TestTexts` and `fixedClock()` (`core/testing`, `TEST_TODAY`); `FakeSalesRepository` uses a fixed clock by default. No test depends on the real date, and `MainDispatcherRule` no longer touches texts.
- There is no global `today()` or `AppText` object left: `Clock.today()` (domain) for code that has a clock, `today()` in `ui.common` for composables. `friendlyError` is an extension on `AppText`, and `AutoLoader` and `failureOf` take one.
- `OfflineFirstRepository` also reads its sync times from the clock. The reminder schedule still uses the phone's own time zone for the hour the seller chose.
- `DemoRepository` and previews keep a default of `SHOP_CLOCK`, so previews need no setup.
- A new ViewModel that shows a message or needs the date takes `AppText` and/or `Clock` in its `@Inject` constructor; `tat-code-review` checks for direct `LocalDate.now()` or `Clock.systemDefaultZone()` calls.
