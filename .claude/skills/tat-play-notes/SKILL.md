---
name: tat-play-notes
description: Write the Play Console "What's new in this version" text (pt-BR and en-US, at most 500 characters each) for a TAT version, from what really changed since the previous version. Use when the owner asks for the Play text, the release notes for the store, or is about to roll out a version in the Play Console.
---

# TAT Play Store notes

The owner calls this when she is about to publish a version in the Play Console ("texto da Play da 0.11.0"). The text is written at that moment, from what actually went into the version, and is not stored anywhere: it goes straight into the Play Console's "Novidades desta versão" field. Talk to the owner in pt-BR.

## 1. Find what changed

- The version: the one she names, or `scripts/release-version.sh` on `origin/master`. The previous one: the tag before it (`git tag --sort=-v:refname | head`).
- What went in: `git log --first-parent v<previous>..v<version> --oneline` (merged PRs) and `git log --no-merges v<previous>..v<version> --format=%s` (commits). If the tag does not exist yet, use `origin/master` as the end.
- Read `docs/releases/<version>.md` ("What's new", in English) and the PR titles; open a PR or commit only when a line is unclear.

## 2. Keep only what the seller notices

- In: `feat` and user-visible `fix` (screens, texts, receipts, reminders, e-mails she receives, speed she can feel).
- Out: `build`, `ci`, `docs`, `test`, `refactor`, `style`, `chore`, the website, server setup, anything only developers see. Never mention modules, libraries, ADRs, PR numbers or migrations.
- Most important first: new things she can do, then things that work better.

## 3. Write

- pt-BR first, in the app's voice: short sentences, "você", the words on the screen in quotes ("Apagar produto"). No exclamation marks, no emoji, no "bug".
- en-US with the same content, not a word-for-word translation.
- **At most 500 characters each** (Play's limit). Count them; aim for 250 to 450.
- Sale on credit, never a loan: no "empréstimo", "crédito" or "juros".
- Public text: never the owner's name.

## 4. Hand it over

Reply with one block she pastes as is (the Play Console splits the languages by the tags), and the character count of each:

```
<pt-BR>
...
</pt-BR>
<en-US>
...
</en-US>
```

Do not commit it. If she wants changes, rewrite and count again.
