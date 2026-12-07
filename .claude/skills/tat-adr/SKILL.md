---
name: tat-adr
description: Keep TAT's architecture decision records (docs/adr) in line with the project - add a record for a new decision, supersede one that changed, or add a dated update to one whose consequences moved. Use whenever a change or a decision from the owner touches a business rule, a technology or library choice, the architecture, data flow, sync, security or privacy, and when reviewing a PR that does.
---

# TAT decision records

`docs/adr/` explains why TAT is built the way it is. The owner's rule (2026-12-07): **whenever an important decision about the business rules, the technology or the architecture changes, the ADRs change in the same PR.** Talk to the owner in Portuguese (pt-BR); records are in English.

## 1. Does this change need a record?

Read `docs/adr/README.md` (the list) and the records near the change. Then:

| The change… | Do |
|---|---|
| Makes a new choice that is hard to undo or that a reviewer would ask "why?" about: a new library or service in place of another, a new layer or module, a new sync or offline mechanism, a new security or privacy boundary, a new kind of money rule | **New record** |
| Reverses or replaces what an accepted record decided (for example writes now work offline, against 0005) | **New record that supersedes the old one** |
| Keeps the decision but changes a consequence the record states (a "still to do" is done, a file moved, a limit changed) | **Dated update** in the old record |
| Only follows a decision already recorded (a new screen, a bug fix, a version bump inside the same library, a refactor that keeps the design) | Nothing here; normal docs (`tat-docs-sync`) |

A business rule change (installments, payments, edit, cancel, delete) is documented in `.claude/docs/business-rules.md`; it needs a record only when it changes *how* rules are enforced (where they live, how they are tested), or when the owner asks for one.

When in doubt, prefer a dated update over a new record, and ask the owner only if the change goes against an accepted record without her having decided it.

## 2. Write

**New record**
1. Copy `docs/adr/template.md` to `docs/adr/NNNN-short-title.md`, numbering after the highest record.
2. Fill in Context, Options (at least two real ones, each with what is good and bad), Decision and Consequences. Name the files that carry the decision, and the tests that keep it true. Use the date of the decision (the owner's message or the PR), absolute.
3. Status `Accepted` once the owner agreed or the PR merges; `Proposed` while the PR is open and the decision is hers to make.
4. Add the row to the table in `docs/adr/README.md`.

**Superseding**
1. Write the new record as above; in its Context say what changed since the old one.
2. In the old record change only the status line to `Superseded by [NNNN](NNNN-file.md) on YYYY-MM-DD`. Leave its text as it was: it is the history of why the old choice made sense.
3. Update both rows in `docs/adr/README.md`.

**Dated update**
Add at the end of the old record, never rewriting earlier text:

```markdown
## Updates

- YYYY-MM-DD (PR #N): what changed and why, in one or two sentences.
```

## 3. Keep the rest in line

- The current fact still lives in its topic file under `.claude/docs/` (`tat-docs-sync`); the record keeps the reasons and links to it, without copying details that will drift.
- Add the record to the `history.md` line of the PR.
- If the record changes a rule every task must follow, update `CLAUDE.md` too.

## 4. Check

- Links resolve (the check in `tat-docs-sync`, with `glob.glob('docs/adr/*.md')` added).
- Every record in the folder has a row in the README table, and the statuses match:
  ```bash
  for f in docs/adr/[0-9]*.md; do grep -q "$(basename "$f")" docs/adr/README.md || echo "missing row: $f"; done
  ```
- Names in the record exist in the code (`rg -n "<ClassOrFunction>" android supabase`).
- Commit as `docs(adr): …`, in the same PR as the change.
