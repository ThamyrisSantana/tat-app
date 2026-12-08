---
name: tat-release-pr
description: Open the release PR for a new TAT version - pick the version, check migrations and CI, bump versionCode/versionName in its own commit, write pt-BR and en-US release notes, update history and docs, and hand off to tat-store-release for the signed build. Use when the owner asks to prepare, cut or open a release.
---

# TAT release PR

This skill prepares the version on GitHub. Building and signing the `.aab` is the `tat-store-release` skill (owner's account skill), which runs after this PR merges. Talk to the owner in pt-BR.

## 1. Pre-checks (cloud)

- `git fetch origin master`. Latest CI on `master` is green: `gh api "repos/ThamyrisSantana/tat-app/actions/runs?branch=master&per_page=1" --jq '.workflow_runs[0] | "\(.conclusion) \(.head_sha)"'`. Red → stop and report.
- No open PR that the owner expects in this release is left out: `gh api "repos/ThamyrisSantana/tat-app/pulls?state=open"`. Ask once if unsure.
- Migrations: compare `supabase/migrations/` with the "Run on server" column of `.claude/docs/database.md` and project memory. Every migration the release needs must be confirmed by the owner as run. If not, the PR body starts with that ask.
- Last released version: `.claude/docs/history.md` and `build-and-release.md`. Never reuse a `versionCode` already uploaded to Play.

## 2. Choose the version

- `versionCode` = last uploaded + 1 (or current + 1 if nothing was uploaded since).
- `versionName` by semver from the commits since the last bump (`git log <last-bump-commit>..origin/master --oneline`): any `feat` → minor (0.8.3 → 0.9.0); only `fix`/`perf`/`chore` → patch. 1.0.0 only when the owner says so.

## 3. Branch and commits

- Branch `release/v<versionName>` from `origin/master` (Git Flow style, e.g. `release/v0.11.0`), even in a cloud session whose harness names another branch: the owner asked for this name. Open the PR as a draft when the owner says more fixes will join the version.
- Commit 1, alone: only `versionCode` and `versionName` in `android/app/build.gradle.kts` → `chore: bump version to <versionName>`.
- Commit 2: `docs: describe <versionName>`:
  - `.claude/docs/history.md`: move the "unreleased" PR rows into a new release row.
  - `CLAUDE.md`: version line and "Last updated".
  - `.claude/docs/build-and-release.md`: current version.
  - `README.md`: the version badge.
  - `.claude/docs/testing.md`: what this version still needs checked on a phone.
- Attribution lines on every commit. Push.

## 4. Release notes

From the user-facing commits only (`feat`, user-visible `fix`), in plain words for a seller, at most 500 characters each:

- `pt-BR` ("Novidades desta versão"), e.g. "Agora dá para editar e apagar uma venda, e o comprovante vai direto para o WhatsApp da cliente."
- `en-US`, same content.

Put both in the PR body and in `dist/release-notes-<versionName>.md` if building on the PC.

Also write `docs/releases/<versionName>.md` (in commit 2): first line `# TAT <versionName>`, then the version and code, "## Novidades" with the pt-BR changes (may be longer than the store's 500 characters), migrations the server needs, and the contact line, like the files already there. Public text: never the owner's name. CI fails without it, and after the merge the GitHub release workflow turns it into the tag `v<versionName>` and the release on GitHub.

## 5. Open the PR

Title `chore: release <versionName>`, from `release/v<versionName>`. **Every release PR body uses this structure** (the owner's rule, 2026-12-08), in English, after the project's two attribution lines:

```markdown
# Release <versionName> (versionCode <code>)

## Summary
Two or three sentences: what this version brings and why it is being cut now.

## What's new
User-facing features, one line each, with the PR number.

## Fixes
User-facing fixes, one line each, with the PR number.

## Technical changes
Build, CI, docs, refactors, server-side setup: anything the seller does not see.

## Included pull requests
| PR | Title |
|---|---|

## Database migrations
"None" or each migration with "confirmed run on the server" / "**the owner must run it in the SQL Editor before installing**".

## Test on the phone
Short checklist (from `tat-phone-test-plan`).

## Release checklist
- [ ] CI green on this PR
- [ ] Migrations run on the server (or none)
- [ ] Merge to `master` (the GitHub release workflow tags `v<versionName>` from `docs/releases/<versionName>.md`)
- [ ] Actions → Release → Run workflow on `master` (uploads versionCode <code> as a draft on internal testing)
- [ ] Play Console: check the draft, paste the notes below, roll out

## Play Store notes (each at most 500 characters)
**pt-BR**
...
**en-US**
...
```

Open it as a draft when the owner says more fixes will join; keep every section current as commits land. Assign the owner. Watch CI and fix anything red. **Merging needs the owner's OK.**

## 6. After merge

Hand off to `tat-store-release` (or the CD workflow once `release.yml` is on `master`). Once the owner confirms the upload, save the uploaded `versionCode` to project memory and tick the launch checklist artifact if an item changed.
