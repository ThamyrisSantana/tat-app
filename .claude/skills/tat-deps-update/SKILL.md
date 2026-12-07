---
name: tat-deps-update
description: Update TAT's dependencies safely - Gradle/AGP, Kotlin and KSP, Compose BOM, AndroidX, Hilt, Room, supabase-kt and Ktor, Credentials, GitHub Actions and the database test packages - one group per PR, with release notes read, CI green and docs updated. Use when asked to update libraries, after a security advisory, or when a build warns about outdated versions.
---

# TAT dependency update

Versions live in `android/gradle/libs.versions.toml` (plus `android/gradle/wrapper/gradle-wrapper.properties`), `supabase/tests/package.json` and `.github/workflows/*.yml`. Talk to the owner in pt-BR. **Ask before downloading** anything outside the normal build (the build itself downloads what the version catalog names).

## 1. Find what is outdated

Dependabot (`.github/dependabot.yml`) opens grouped PRs weekly; review them with the steps below instead of opening a duplicate. Tools pinned in scripts (ktlint, detekt in `scripts/*.sh`) are not seen by Dependabot: update their version and SHA-256 by hand.


- For each entry in `[versions]`, look up the latest **stable** release with a web search on the official source (developer.android.com release notes, kotlinlang.org, github.com/supabase-community/supabase-kt releases, ktor.io, dagger.dev). No alpha, beta or RC unless the owner asks.
- Prefer versions at least two weeks old.
- Write a table: library, current, latest stable, kind (patch / minor / major), breaking changes noted in its release notes, security fix (yes/no).

## 2. Group and order

Update in this order, **one group per PR** so a red CI points at one cause:

1. Security fixes, alone and first.
2. Toolchain group, which must move together: Gradle wrapper, AGP, Kotlin, KSP (KSP must match the Kotlin version line), Compose compiler plugin (follows Kotlin).
3. Compose BOM + activity-compose + lifecycle + navigation.
4. Hilt + androidx.hilt; Room (with KSP).
5. supabase-kt BOM + Ktor (supabase-kt states which Ktor it needs) + kotlinx-serialization.
6. Credentials + googleid (re-test Google sign-in on the phone).
7. Test libraries; `@electric-sql/pglite` in `supabase/tests`; GitHub Actions major versions (`actions/checkout`, `setup-java`, `setup-node`, `gradle/actions`).

Majors (for example supabase-kt 3 → 4, Room 2 → 3) get their own PR with the migration guide followed, and need the owner's OK first. Replacing a library with another, or adding one that changes the architecture, also goes through `tat-adr`.

## 3. Apply

- Branch `chore/deps-<group>` (or the session's branch). Change only versions plus the code the release notes require.
- Respect `compileSdk`/`targetSdk` 37 and `minSdk` 26; raising `targetSdk` or `minSdk` is a separate decision for the owner (Play has deadlines for targetSdk; check them).
- Commit `chore(deps): bump <group> to <versions>`, attribution lines, push.

## 4. Verify

- CI must be green (Android unit tests, lint, release build; database tests). The cloud cannot build Android: read CI, or build on the owner's PC (`tat-tests`).
- Lint warnings that are new because of the update: fix or explain.
- R8: a library update can need new keep rules; the release build in CI catches missing classes at build time, but reflection crashes only show at runtime → add the touched flows to the phone test (`tat-phone-test-plan`), always including sign-in (email and Google), a sale, a payment and the receipt share.
- Note APK size before and after (`tat-perf-audit`, section Size) when a big library changed.

## 5. Finish

- PR body: the table from step 1 for this group, links to release notes, what to test on the phone. Merging needs the owner's OK.
- Update versions mentioned in `.claude/docs/architecture.md` (technology table) and the README badges via `tat-docs-sync`, plus a `history.md` line.
