# 0023. Component catalog and screenshot tests from the previews

- **Status:** Accepted
- **Date:** 2026-12-09

## Context

The design system (`core/designsystem`, about 25 components) had no previews: to see a component, one opened a screen that used it, in the right state, on a phone. Nobody could see every state of a button or card side by side, check them at 200% text, or notice when a change to a shared component altered screens it was not meant to touch. On the web this is what Storybook (a browsable catalog of components and their states) and Chromatic (screenshots of every story, compared on each pull request) solve. The owner knows both from React Native and asked for the same structure here. Constraints: the cloud container cannot build Android, the owner's PC cannot run an emulator, and the CI emulator job is already the slowest one.

## Options

1. **Previews only** (`@Preview` per component, seen in Android Studio). Good: no new library. Bad: needs Android Studio; nothing checks them.
2. **Previews + Showkase catalog + Roborazzi screenshots.** Showkase (Airbnb) turns every `@Preview` into a browsable app with search and automatic large-text, right-to-left and display-scale variants; Roborazzi generates one Robolectric screenshot test per `@Preview` and compares images, on the JVM. Good: one source (the preview) feeds all three, like a Storybook story; no emulator. Bad: two libraries; Showkase's last release (1.0.5, August 2025) predates Kotlin 2.4, so its KSP processor may need help on a future Kotlin update.
3. **Paparazzi** instead of Roborazzi for screenshots. Good: no Robolectric. Bad: needs a hand-written test per component (no generation from previews) and has had trouble with Gradle 9 / AGP 9.
4. **Google's Compose Preview Screenshot Testing** plugin. Good: official. Bad: still experimental, no catalog app, and its reference images must be committed.

## Decision

Option 2. The previews live in `core/designsystem/.../ui/design/catalog/` (one file per category, each with a 200% text preview). Showkase runs only in debug builds and its browser is a separate app, `:catalog` (`app.tat.catalog`, no release build), so the store app carries none of it. Roborazzi's plugin generates the screenshot tests; CI keeps `master`'s images as an artifact and compares other runs with them instead of committing images to the public repository.

## Consequences

- A new or changed component gets a preview of each of its states in its category file, in the same PR (`design-system.md`). Previews are public functions, because Showkase calls them from `:catalog`.
- Dialogs are previewed through their card without the window (`ConfirmDialogCard`); bottom sheets (`PickerSheet`) are not previewed. Update 2026-12-14: every modal became a bottom sheet (`AppSheet`), previewed without its window through `SheetCard`.
- `testDebugUnitTest` also renders every preview (Robolectric), so a preview that crashes fails the unit tests. The "Screenshots (design system)" job lists changed components but does not fail: a visual change can be intended. Reference images expire with the artifact (90 days); the next `master` run records them again.
- Showkase's processor runs through KSP: on a Kotlin or KSP update, `:catalog:assembleDebug` in CI is where an incompatibility shows. If Showkase stops working, the previews and the screenshot tests still stand on their own.
- Files: `android/catalog/`, `android/core/designsystem/build.gradle.kts` (Showkase metadata, Roborazzi), `.github/workflows/ci.yml` (catalog build, Screenshots job), `gradle/libs.versions.toml`.
