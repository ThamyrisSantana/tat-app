---
name: tat-perf-audit
description: Performance sweep of TAT - APK/AAB size, startup time, Compose recomposition and main-thread work, and how much data each refresh downloads from Supabase - as a report with impact and fixes, applying the safe ones. Use when asked about speed, size or battery, before a store release, or when a screen feels slow.
---

# TAT performance audit

Read `.claude/docs/architecture.md` first. Report to the owner in pt-BR. Users are sellers on cheap Android phones (minSdk 26) with weak mobile data, so size, startup and data use matter more than peak speed.

## What runs where

| Check | Cloud | Owner's PC (Remote Control) | Owner's phone |
|---|---|---|---|
| Code reading (recomposition, threads, queries) | yes | | |
| APK/AAB size breakdown | | `assembleRelease` / `bundleRelease` | |
| Startup time, jank | | build only | measure on the phone; **never an emulator** |

## 1. Size

- Build on the PC (`tat-tests` / `build-and-release.md` for the commands), then `& "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\apkanalyzer.bat" apk summary app-release.apk` and `apkanalyzer files list` sorted by size; or unzip and list (`Expand-Archive`, then sizes per folder).
- Usual suspects: `res/font/inter.ttf` (about 860 KB; subsetting to Latin needs the owner's OK to download `subset-font`), unused `material-icons-extended`, duplicate Ktor engines, non-pt/en resources (`localeFilters` already keeps pt + en), PNGs that could be vectors or WebP.
- Compare with `master`: CI's `scripts/apk-size.mjs` already does it on every PR (the `size` artifact, and `apk-size.json` on the `badges` branch). Put the before/after in the PR body.

## 2. Startup

- Code: `Application.onCreate`, Hilt singletons created eagerly, Room opened on the main thread, Supabase client work before the first frame, fonts loaded synchronously.
- Measure on her phone (PC with USB, only with her OK): `adb shell am start -W -n app.tat/br.vendas.app.MainActivity` three times after `adb shell am force-stop app.tat`; report `TotalTime`. Without a cable, ask her to time cold start to Início by eye; it is still useful.
- Possible fix with clear payoff: a Baseline Profile (`androidx.profileinstaller` plus a generated profile). It needs a device to generate, so propose it, do not add it blind.

## 3. Compose and threads

- Heavy work (sorting, grouping by month, balances) inside composables instead of `AutoLoader` on `Dispatchers.Default` or `SalesSnapshot` caches.
- `LazyColumn` items without `key =` and `contentType`; unstable parameters (plain `List`, lambdas recreated each frame) on large lists; `remember` missing around formatters (`NumberFormat`, `DateTimeFormatter`).
- State read too high (whole screen recomposes on each keystroke in Nova venda).
- Charts drawing with allocations in `Canvas` on every frame.
- Room or network calls on `Dispatchers.Main`.
- Cite file:line for each finding; when unsure, propose a Compose compiler report (`-P plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=…`) on the PC rather than guess.

## 4. Data

- `OfflineFirstRepository` refreshes everything when the copy is older than `STALE_AFTER_MS` (15 s), after each write and on pull to refresh. Estimate the payload for a seller with 200 customers and 2 000 installments (row count × average JSON row size) and say when it becomes a problem on mobile data.
- The planned fix is incremental sync (`updated_at` + "since" queries, deletions via a tombstone or a function). It is a roadmap item: propose it with a plan, do not start it without the owner's OK.
- Check Supabase queries select only the columns used, and that indexes exist for `owner_id` and the foreign keys used in filters (`supabase/migrations`).

## 5. Output

A table: finding, where (file:line or measurement), impact (high / medium / low, with the number when measured), fix, effort. Apply only safe, local fixes (keys in lazy lists, `remember`, moving work off the main thread) on a branch with `perf: …` commits; CI must stay green. Put the rest in `.claude/docs/roadmap.md` via `tat-docs-sync`.
