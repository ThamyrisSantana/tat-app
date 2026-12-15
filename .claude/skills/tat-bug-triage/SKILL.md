---
name: tat-bug-triage
description: Turn a TAT problem report (the owner's or a tester's message, screenshot or screen recording) into a fix - understand it, find the cause in the code, reproduce it in a test or demo mode, fix it, and send back what to re-test on the phone. Use when someone says something is wrong, broken, slow, missing or strange in the app.
---

# TAT bug triage

Talk to the owner in pt-BR, plainly; she is not a developer. Testers' data is personal: never copy a customer's name, number or amounts from a screenshot into a commit, test, issue or doc. Use made-up data.

## 1. Understand the report

Collect, asking only for what is missing and in one message:

- What she did, step by step, and on which screen (the app's own button names).
- What happened and what she expected.
- Screenshot or recording; phone model and Android version; app version (Ajustes, or the APK name).
- Online or offline; email or Google account; demo or real data.
- Does it happen again if she repeats it?

Read the screenshot carefully: text on screen, numbers, which banner shows (offline, demo).

## 2. Classify

| Kind | Example | Next |
|---|---|---|
| Wrong money | a payment split differently than `business-rules.md` says | highest priority; check whether the server has the migration (`database.md`) before blaming the app |
| Crash or data loss | app closes, a sale disappears | high |
| Blocks a task | a button does nothing, can't sign in | high |
| Looks wrong | text cut, colour off, wrong language | normal |
| Not a bug | the rule works as decided | explain the rule kindly; if she wants it changed, it is a decision → `tat-docs-sync` after she decides |

Known causes to rule out first: migration not run on the server (6 and 8 pending at last check), app sent to background and the process killed (the cart is lost), a build signed with a different key installed over another, Google sign-in on a build whose SHA-1 is not registered, an old APK.

## 3. Find the cause

- Map the screen to its package (`ui/<area>/`) with `.claude/docs/product.md`, then follow the ViewModel → repository → SQL function.
- Check recent changes in that area: `git log --oneline -15 -- <paths>` and open PRs.
- State the cause as one sentence with file:line before writing a fix. If you can't find it, say what you checked and ask for the one detail that would decide it.

## 4. Reproduce, then fix

- Write a failing test first: JUnit for `domain/`, `SalesSnapshot` or a ViewModel helper; `Demo*Test` for a repository flow; `supabase/tests` for a SQL rule (runs in the cloud). Show it failing, then passing.
- Fix on a branch with `fix(<area>): …` commits; keep the fix minimal. A fix that changes a rule needs the owner's decision first.
- Run `tat-code-review` on the diff; CI must be green.

## 5. Close the loop

- Reply in pt-BR: what was wrong in one or two sentences without jargon, what changed, and a 2 to 5 step re-test (`tat-phone-test-plan`), including the original steps.
- If she needs a new APK, follow `build-and-release.md` (build on her PC; never an emulator).
- Add a known gap in `roadmap.md` if the root cause is not fully fixed. A fix the seller will notice gets a line in the version's `docs/releases/<versionName>.md`.
