# TAT: working context for Claude Code

TAT is an Android "crediário digital": a self-employed person who sells products or services records their customers, what each one bought on credit, the installments still owed and the payments received, and sends reminders and receipts over WhatsApp. Their customers never use the app. It is **sale on credit, not a loan**.

This file is short on purpose. It holds the rules that apply to every task and an index of topic files. **Before starting a task, open the topic files its row in the index names, and only those.** `README.md` is the public overview and `docs/SETUP.md` has the setup steps (Supabase, Google sign-in, release key); neither is repeated here.

Last updated: 2026-12-15. App version 0.13.4 (versionCode 37), in preparation on `release/v0.13.4`. Every change goes to `master` through a pull request.

---

## Index: what to read for each kind of task

| If the task touches… | Read |
|---|---|
| A screen, a user-facing text, what a feature does | [`.claude/docs/product.md`](.claude/docs/product.md) |
| Installments, payments, editing, cancelling or deleting a sale, balances | [`.claude/docs/business-rules.md`](.claude/docs/business-rules.md) |
| Kotlin code: modules, packages, ViewModels, repositories, data flow, offline, auth | [`.claude/docs/architecture.md`](.claude/docs/architecture.md) |
| Colours, components, dialogs, accessibility | [`.claude/docs/design-system.md`](.claude/docs/design-system.md) |
| Supabase, SQL, migrations, RLS, auth settings, Google OAuth clients | [`.claude/docs/database.md`](.claude/docs/database.md) |
| Unit, UI or database tests; what has been verified | [`.claude/docs/testing.md`](.claude/docs/testing.md) |
| Building, signing, the APK or `.aab`, CI, CD, Play Store upload | [`.claude/docs/build-and-release.md`](.claude/docs/build-and-release.md) |
| Threat model, rate limits, backups and restore drills, account deletion (LGPD) | [`docs/security.md`](docs/security.md) |
| What is planned, pending or waiting on the owner | [`.claude/docs/roadmap.md`](.claude/docs/roadmap.md) |
| What changed in which version or PR, and why | [`docs/releases/`](docs/releases/README.md) per version, the PRs and `git log`; [`docs/adr/`](docs/adr/README.md) for the reasons. [`.claude/docs/history.md`](.claude/docs/history.md) is frozen (up to 0.13.4) |
| Why a big design decision was made, or a new one of that size | [`docs/adr/`](docs/adr/README.md) (one record per decision; add a new one instead of rewriting) |

Nested `CLAUDE.md` files load by themselves when you work in that folder: [`android/CLAUDE.md`](android/CLAUDE.md) (code conventions) and [`supabase/CLAUDE.md`](supabase/CLAUDE.md) (migration rules).

Skills for repeated procedures (`.claude/skills/` in this repo, except the last):

| Skill | When |
|---|---|
| `tat-new-feature` | Adding a screen or any user-facing feature, end to end |
| `tat-db-change` | Any change to a database function, table or RLS rule: migration, app mirror, tests, docs, the owner's SQL Editor step |
| `tat-tests` | Choosing, writing and running tests (cloud, CI or the owner's PC) |
| `tat-code-review` | Reviewing a branch or PR for bugs and for breaking any rule in these docs |
| `tat-a11y-audit` | Accessibility sweep of the Compose screens |
| `tat-security-audit` | Security sweep: secrets, RLS and grants, manifest, logs, CI, LGPD |
| `tat-docs-sync` | Any intentional change to a documented rule, decision, status or command |
| `tat-adr` | A change to a business rule, technology or architecture decision: new, superseding or updated record in `docs/adr/` |
| `tat-bug-triage` | Someone reports something wrong in the app: understand, find the cause, reproduce in a test, fix, re-test plan |
| `tat-perf-audit` | Size, startup, slow screens, data use |
| `tat-deps-update` | Updating libraries, toolchain or GitHub Actions, one group per PR |
| `tat-db-backup` | Database backups, restore drills, recovering lost data |
| `tat-phone-test-plan` | The owner's checklist (pt-BR) for testing a build on her phone |
| `tat-release-pr` | Preparing a new version: bump, release notes, docs, release PR |
| `tat-play-notes` | The Play Console "What's new" text (pt-BR and en-US) for a version, written when the owner publishes |
| `tat-store-release` (owner's account skill) | Building the signed `.aab` and test APK for a Play Store upload, after the release PR merges |

Keep this layout when you change docs: a fact lives in exactly one topic file, this file only points to it. When a task changes a fact on purpose, update its topic file in the same PR (`tat-docs-sync`). Do not add lines to `history.md`: it is frozen since 2026-12-15, and what changed lives in the PRs, `git log` and the version's notes in `docs/releases/`. When it changes an important decision about business rules, technology or architecture, update the decision records in the same PR (`tat-adr`). Before calling a change ready, run `tat-code-review` on it.

---

## Fixed identifiers (never change)

| What | Value |
|---|---|
| App name everywhere | `TAT` |
| applicationId | `app.tat` (the Play Store identity; changing it makes a different app) |
| Kotlin package | `br.vendas.app` (internal, users never see it) |
| Repository | `github.com/ThamyrisSantana/tat-app` (**public**) |
| Default branch | `master` (the old `feature/payments-reports-redesign` is fully merged) |
| Owner's local folder | `C:\Users\thamy\projetos\vendas-app` |

## Rules from the owner (apply to every task)

Some are also enforced by machines, so a slip fails fast: `.claude/settings.json` blocks secret files, the emulator and edits to old migrations, and formats or checks each edited file (hooks in `.claude/hooks/`); CI checks texts in both languages, append-only migrations, Kotlin style and detekt findings (`scripts/`).

- **Language**: code, comments, commits, branches, PRs and repo docs in English. Chat with the owner in **Portuguese (pt-BR)**. User-facing texts in pt-BR (`android/core/ui/src/main/res/values/strings.xml`) with English in `values-en/strings.xml`; every new text goes into both, and counts use `<plurals>`.
- **Commits**: small and atomic, Conventional Commits (`feat(ui): …`, `fix(auth): …`, `chore: bump version to x.y.z`), ending with the Co-Authored-By line. Push after committing. A version bump is its own commit.
- **Never run the Android emulator on the owner's PC.** It has about 6 GB of RAM and freezes. She tests the APK on her phone; the UI tests run on an emulator in CI.
- **The cloud container cannot build Android** (dl.google.com is blocked). Android builds, unit tests and lint run on the owner's PC through Remote Control, or in CI. Database tests (`supabase/tests`, `npm test`) do run in the cloud. Details in `build-and-release.md`.
- **CI must be green** before a change counts as ready (`.github/workflows/ci.yml`).
- **Security** (the repo is public):
  - Never ask for, read, print or handle the Supabase service_role key, the DB password, the Google client secret, keystore passwords or `android/local.properties`. The owner types those herself.
  - Never commit `local.properties`, keys, `.jks` files or DB backups.
  - Never send the owner's personal data to external services.
  - Ask before downloading packages or files.
- **Money changes in the database go through SQL functions**, and every rule mirrored in the app (`domain/`) has the same test cases on both sides.
- **A new migration must be run by the owner in the Supabase SQL Editor** before she installs the build that needs it. Say so in the PR and in `roadmap.md`.

## Commands

| What | Where | Command |
|---|---|---|
| Unit tests, lint, release APK | owner's PC (PowerShell, in `android/`) | `./gradlew.bat --stop` then `./gradlew.bat testDebugUnitTest :core:domain:test lintRelease assembleRelease --no-build-cache` |
| Store bundle | owner's PC | add `bundleRelease` (see the `tat-store-release` skill) |
| Database tests | cloud or PC, in `supabase/tests` | `npm install` (once) then `npm test` |
| Texts, migrations, Kotlin style and static analysis | cloud or PC (bash), repo root | `node scripts/check-strings.mjs`, `scripts/check-migrations.sh`, `scripts/ktlint.sh` (`--format` fixes), `scripts/detekt.sh` |
| Why a CI run failed | cloud | annotations of its check runs, one `file:line` per problem (command in `build-and-release.md`) |
| CI status of `master` | cloud | `gh api "repos/ThamyrisSantana/tat-app/actions/runs?branch=master&per_page=1"` |
