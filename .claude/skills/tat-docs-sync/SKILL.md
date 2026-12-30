---
name: tat-docs-sync
description: Bring TAT's docs in line after a rule, decision, screen, migration, command or status changes on purpose - the right topic file in .claude/docs, the folder CLAUDE.md files, the index, release notes, README and SETUP. Use whenever a change alters a documented fact, after a decision from the owner, or when asked to update the docs.
---

# TAT docs sync

Docs are retrieved by topic: `CLAUDE.md` holds the rules and an index, each fact lives in exactly one file under `.claude/docs/`. Keep it that way.

## 1. Find what changed

- From a branch: `git diff --stat origin/master...HEAD` and the commit messages.
- From a decision in chat: the owner's own words and the date (convert "hoje" to the absolute date).
- Separate intentional changes (a new rule, a decision) from bugs. A bug fix that restores the documented rule needs no doc change; an intentional change does.

## 2. Map each change to its home

| Changed fact | File |
|---|---|
| Screen, button, user text, flow | `.claude/docs/product.md` |
| Installment, payment, edit/cancel/delete, balance rule; who decided and when | `.claude/docs/business-rules.md` (and the rule table at its top) |
| Package, class, data flow, auth, conventions | `.claude/docs/architecture.md`, and `android/CLAUDE.md` if it is a rule for every Kotlin change |
| Token, component, dialog pattern, a11y rule | `.claude/docs/design-system.md` |
| Migration, function, RLS, auth setting, OAuth client, which migrations the owner ran | `.claude/docs/database.md`, and `supabase/CLAUDE.md` if it is a rule for every SQL change |
| Test kind, count, what was verified on a phone | `.claude/docs/testing.md` |
| Build, signing, CI/CD, version, store upload | `.claude/docs/build-and-release.md` |
| Something planned, done, or waiting on the owner | `.claude/docs/roadmap.md` (also tick the launch checklist artifact if an item changed) |
| Why a choice of technology, architecture or rule enforcement was made, or that choice changing | `docs/adr/` (follow `tat-adr`) |
| A change the seller will notice, on a `release/v*` branch | a line in that version's `docs/releases/<versionName>.md` ("What's new", English, public) |
| A rule for every task, a fixed identifier, a command, a new topic file or skill | `CLAUDE.md` (index, rules, commands) |
| Public facing features, stack, setup | `README.md`, `docs/SETUP.md` |

## 3. Write

- English, plain sentences, present tense for how things are. Absolute dates. No passwords or keys, ever (public repo); public fingerprints and file paths are fine.
- Replace the old statement; do not leave both. Remove a "pending" once it is done.
- Do not copy a fact into a second file: link to its home instead.
- Keep `CLAUDE.md` short (under about 6 KB). Update its "Last updated" line and the version when they change.
- If project memory holds a now-outdated fact (for example which migrations ran), update it too.

## 4. Check

- Every relative link resolves:
  ```bash
  python3 - <<'PY'
  import re, os, glob
  files = ['CLAUDE.md', 'android/CLAUDE.md', 'supabase/CLAUDE.md'] + glob.glob('.claude/docs/*.md') + glob.glob('.claude/skills/*/SKILL.md') + glob.glob('docs/adr/*.md')
  for f in files:
      for m in re.findall(r'\]\(([^)#h][^)]*)\)', open(f).read()):
          p = os.path.normpath(os.path.join(os.path.dirname(f), m))
          if not os.path.exists(p): print('BROKEN', f, m)
  PY
  ```
- Names in the docs exist in the code (`rg -n "<ClassOrFunction>" android supabase`).
- Commit as `docs: …` in the same PR as the change when possible.
- There is no per-PR changelog (`.claude/docs/history.md` was removed on 2026-12-15, owner's decision; do not recreate it). What changed is in the PR, `git log` and the version's release notes; why is in the PR body or an ADR.
