# Build, signing, CI and release

Read this when a task builds the app, signs it, delivers an APK or `.aab`, or touches CI/CD. For a store upload, use the `tat-store-release` skill (owner's account skill): it has the full step list.

## Where builds can run

- **Not in the cloud container**: dl.google.com is blocked, so the Android SDK and AGP cannot download. Gradle builds, unit tests and lint fail there. Database tests (`npm test`) work.
- **On the owner's PC**, through Remote Control, in the folder `C:\Users\thamy\projetos\vendas-app`. Build in a separate `git worktree` (for example `..\vendas-app-release`) so her working copy is untouched, and copy `android\local.properties` into it. Check properties only as True/False (`Select-String -Quiet '^release.storeFile='`), never print them.
- **In CI** (GitHub Actions), in demo mode and debug-signed.
- **Never run the Android emulator on the owner's PC** (about 6 GB of RAM; it freezes). The UI tests run on an emulator in CI instead (job "UI tests (emulator)", GitHub's runner has 16 GB).

## Gradle on the PC

- `./gradlew.bat --stop` before a build; one build at a time; long builds in the background (a full check takes about 15 minutes).
- "Failed to store cache entry" → add `--no-build-cache`.
- Usual check: `./gradlew.bat testDebugUnitTest :core:domain:test lintRelease assembleRelease --no-build-cache`. Add `bundleRelease` for the store.

## Signing

- **Upload key** (created by the owner on 2026-12-03): `C:\chaves\tat-upload.jks`, alias `tat-upload`, SHA-1 `B1:F4:79:AF:F7:FF:E1:AF:D1:9F:C9:62:3C:00:31:5D:0D:09:C0:A7`. Its passwords exist only in her `android/local.properties` (`release.storeFile`, `release.storePassword`, `release.keyAlias`, `release.keyPassword`). Claude never sees them.
- Release builds set `ndk { debugSymbolLevel = "SYMBOL_TABLE" }`, so the `.aab` carries the symbol tables of the libraries' native `.so` files and Play shows readable native crashes (it warned about missing symbols on versionCode 29). Needs the NDK, which AGP downloads by itself when missing.
- `android/app/build.gradle.kts` signs release builds with it when `release.storeFile` is set; otherwise it falls back to the debug key and prints "Release build is signed with the DEBUG key". A store build with that warning is a failed build.
- Without `supabase.*` in `local.properties` the build is demo mode and must not go to the store.
- Verify the `.aab`: `keytool -printcert -jarfile app-release.aab "-J-Duser.language=en"` (from Android Studio's `jbr\bin`). keytool in pt-BR crashes on certificate output; the quoted `-J-Duser.language=en` avoids it.
- Verify the APK: `apksigner verify --print-certs` from `%LOCALAPPDATA%\Android\Sdk\build-tools\37.0.0`.
- Play App Signing: Google keeps the app signing key; the upload key only proves uploads. A lost upload key can be reset through Play Console support.

## Delivering a test build

Copy the APK to `dist\vendas-<version>.apk` (git-ignored) and send it to the owner, who installs it on her phone. Play Protect may need "Mais detalhes → Instalar mesmo assim". A build signed with the upload key cannot update a debug-signed install: uninstall first. Copies also go to the project files (`apk/`).

## Versions

- `versionCode`/`versionName` in `android/app/build.gradle.kts`, bumped in their own commit (`chore: bump version to x.y.z`).
- Every store upload needs a new, higher `versionCode`; never reuse one already uploaded.
- A version is prepared on a branch named `release/v<versionName>` (Git Flow style, e.g. `release/v0.11.0`), whose PR to `master` bumps the version and adds its notes (`tat-release-pr`). Its description always follows the release PR structure in that skill (summary, new, fixes, technical changes, included PRs, migrations, phone test, release checklist). The Play Console "What's new" text is written at publish time with the `tat-play-notes` skill, from what went into the version, and is not stored in the repo. Nothing depends on the name: CI runs on the PR.
- Current: 0.13.4 (versionCode 37), in preparation on `release/v0.13.4` (branched from `master` after 0.13.3 merged; brings migration 16, already on the server, with TAT Pro switched off). 0.13.3 (36) merged to `master` on 2026-12-14 (PR #93, tag `v0.13.3`) and `release.yml` uploaded it as a draft on internal testing the same day. 0.13.2 (35) merged to `master` on 2026-12-14 (PR #81, tag `v0.13.2`, needs migration 15, already on the server) and `release.yml` uploaded it as a draft on internal testing the same day, before #90 undid most of its look. 0.13.1 (34) merged to `master` on 2026-12-09 (PR #71, tag `v0.13.1`) and `release.yml` uploaded it as a draft on internal testing the same day. 0.13.0 (33) merged to `master` on 2026-12-09, tag `v0.13.0`. 0.12.0 (32) is on `release/v0.12.0`, PR #63. 0.11.1 (31) was uploaded by `release.yml` on 2026-12-08 from `master` with PRs #56 to #59; its tag `v0.11.1` sits on the bump commit (PR #60 merged before those PRs), so the tag lacks them although the Play build has them. 0.11.0 (30) was uploaded on 2026-12-08. 0.10.0 (29) was uploaded by `release.yml` on 2026-12-07. 0.9.0 (versionCode 28) was the first release sent by `release.yml`; running the Release workflow again without a bump fails at the upload step with "Version code N has already been used" (the build itself is fine).
- Uploaded to Play: versionCode 27 on 2026-12-07, by hand to internal testing (built by `release.yml` from `master` with the upload switched off; labelled 0.8.3 but with every change of [0.9.0](../../docs/releases/0.9.0.md)). That upload turned on Play App Signing.

## CI

`.github/workflows/ci.yml`, on every push to `master`, `feature/**` or `claude/**` and every PR to `master`, no secrets:

- Android job: `testDebugUnitTest :core:domain:test --continue` (every module's unit tests; `--continue` reports all failing modules in one run), Kover coverage (merged from every module by `:app` see [testing.md](testing.md)), `lintRelease` (from `:app` with `checkDependencies`, so it covers every module), `assembleRelease` (demo mode, debug-signed). On failure, `scripts/ci-report.mjs` lists compile errors, failed tests and lint errors as `file:line` lines at the end of the log, as annotations and in the job summary; the full reports are uploaded as the `android-reports` artifact.
- The Android job also writes the Compose compiler reports on every compile (`ORG_GRADLE_PROJECT_composeReports`; the `tat.android.compose` convention plugin writes them per module to `android/build/compose-reports/<module>/`) and sums them up in the job summary (`scripts/compose-report.mjs`: skippable composables, unstable classes a screen may receive), and measures the release APK (`scripts/apk-size.mjs`: size by part, compared with master; warns past +2%, fails past +10% unless the total is within `ACCEPTED_BYTES`, a size the owner approved). Both are in the `size` artifact.
- The Android job also builds the component catalog (`:catalog:assembleDebug`, Showkase; the APK is the `catalog` artifact), so a preview that breaks it fails CI.
- Screenshots job: Roborazzi screenshot tests of every design system preview, recorded on `master` and compared on other runs (details in [testing.md](testing.md)). Needs `actions: read` to download master's reference images.
- Coverage badge job: on `master` pushes only, commits `coverage.json` and `apk-size.json` (Shields endpoint files) to the `badges` branch, which holds nothing else; the README badges read them from raw.githubusercontent.com, and pull requests compare their APK size with that `apk-size.json`. With the Performance and Demo media workflows, the only jobs with `contents: write`.
- Database job: `npm install` and `npm test` in `supabase/tests` (Node 22).
- Checks job: `node scripts/check-strings.mjs` (every text in pt-BR and English), `scripts/check-migrations.sh` (migrations already in `master` are never changed; new ones are named and ordered right), `scripts/ktlint.sh` (Kotlin style from `android/.editorconfig`; fix with `scripts/ktlint.sh --format`), `scripts/detekt.sh` (static analysis, see below). detekt findings become annotations and the HTML report is the `detekt-report` artifact.
- Concurrency: a new push to a PR or branch cancels its older run still in progress; every commit on `master` gets its own run and is never cancelled.

**Performance workflow** (`.github/workflows/performance.yml`, every Monday at 02:17 Brasília on `master`, by hand from Actions → Performance, and on PRs that change `android/baselineprofile/` or the workflow): on an API 34 emulator it runs `:app:generateReleaseBaselineProfile` (the `BaselineProfileGenerator` journey: open the app, go to Clientes, scroll) and then `:baselineprofile:connectedBenchmarkReleaseAndroidTest` (`StartupBenchmark`: cold start and scrolling, 10 runs each, without and with the profile). `scripts/benchmark-report.mjs` writes the table to the job summary, and the new profile plus `benchmark-results.md` are pushed to the `perf-results` branch in a folder named after the measured branch; copy the profile into `android/app/src/release/generated/baselineProfiles/` in a PR. The weekly run keeps the `master` folder current, as the baseline to compare a branch with. GitHub turns scheduled workflows off after 60 days without activity in a public repository; Actions → Performance → Enable workflow turns it back on. Gradle gets 4 GB there (the repo keeps 1.5 GB for the owner's PC). Never run these on the owner's PC: they need an emulator. ([ADR 0012](../../docs/adr/0012-measured-performance.md))

**Demo media workflow** (`.github/workflows/demo-media.yml`, by hand from Actions → Demo media, and on PRs that change `DemoTourTest` or the workflow): on an API 34 emulator it runs only `DemoTourTest` (skipped everywhere else: it needs the instrumentation argument `demoTour=true`), which records the screen with `screenrecord` while it makes a sale, takes a payment, opens the receipt and the reports on the demo data, and saves a PNG of each main screen. The video and the PNGs are pushed to the `demo-media` branch in a folder named after the filmed branch. The README's GIF is made from the video in the cloud container with `scripts/make-demo-gif.sh` (ffmpeg, which the runners lack) and committed to `docs/assets/` in a PR, with the PNGs in `docs/screenshots/`.

**Build time workflow** (`.github/workflows/build-time.yml`, on PRs that change the Gradle setup, or by hand from Actions → Build time): checks out master and the branch side by side on one runner and runs `scripts/build-time.sh` on each: a clean `assembleDebug`, then the median of 3 rebuilds after each of four edits (inside a screen, a screen's public functions, inside a business rule, a new public function in a design component), each edit new so nothing comes from a cache. `scripts/build-time-report.mjs` writes the before/after table to the job summary. Never on the owner's PC (it builds about 30 times). ([ADR 0014](../../docs/adr/0014-modules.md))

First measure, PR #43 (2026-12-07, GitHub's 4-core runner, `assembleDebug`, median of 3):

| After this edit | Before (1 module) | After (16 modules) | Change |
|---|---|---|---|
| Clean build of the whole app | 44.7 s | 54.2 s | +21% |
| Edit inside a screen (private change) | 5.1 s | 5.5 s | +8% |
| Edit a screen's public functions | 4.3 s | 6.3 s | +47% |
| Edit inside a business rule (domain) | 5.2 s | 4.6 s | −12% |
| New public function in a design component | 4.1 s | 9.3 s | +128% |

At about 17 500 lines the single module already rebuilt in about 5 s, so the split adds per-module overhead (more tasks, Hilt's KSP run in each module, `ksp.incremental=false`) and only an edit inside a business rule got faster. A change to a shared component's public API now rebuilds every feature. Run the workflow again after large changes to the code or the Gradle setup.

Reading a failure from the cloud: `gh api "repos/ThamyrisSantana/tat-app/commits/<sha>/check-runs" --jq '.check_runs[] | "\(.id) \(.name) \(.conclusion)"'`, then `gh api "repos/ThamyrisSantana/tat-app/check-runs/<id>/annotations" --jq '.[] | "\(.path):\(.start_line) \(.title): \(.message)"'`.

`scripts/ktlint.sh` downloads the pinned ktlint 1.8.0 jar from Maven Central once (the owner approved it on 2026-12-04), checks its SHA-256 and keeps it in `~/.cache/tat`.

**detekt** (2.0.0-alpha.7, the release made for Kotlin 2.4.21 / AGP 9.5.3; approved by the owner on 2026-12-06): `scripts/detekt.sh` downloads the pinned CLI the same way and runs it without the Android build (light analysis), so it works in the cloud container too. Default rules plus `android/config/detekt/detekt.yml` (line length is ktlint's; composables may be long, named like classes and hold design numbers; tests and demo data may hold numbers). The 66 findings that existed on 2026-12-07 are in `detekt-baseline.xml`; only new ones fail. Fix a baselined finding when touching that code, then run `scripts/detekt.sh --baseline` to drop it. Move to the stable 2.0.0 when it is out (`tat-deps-update`).

**Dependabot** (`.github/dependabot.yml`): weekly Gradle PRs on Monday 08:00 São Paulo, in the same groups as the `tat-deps-update` skill (toolchain, Compose/AndroidX, Hilt/Room, Supabase/Ktor, sign-in, test tools); GitHub Actions and the database test packages monthly. Majors of supabase-kt and Room are ignored (they need the owner's OK). Each Dependabot PR is handled like a manual update: CI green, release notes read, phone check before a store build. Dependabot security alerts are a repository setting the owner turns on (Settings → Code security).

Latest run on `master`: `gh api "repos/ThamyrisSantana/tat-app/actions/runs?branch=master&per_page=1"`.

## CD

**Pages workflow** (`.github/workflows/pages.yml`, on `master` pushes that change `site/`): publishes `site/` (privacy policy, terms of use and account-deletion page) to GitHub Pages; fails while `__CONTATO__` is still in a page. Needs Settings > Pages > Source = GitHub Actions.

`.github/workflows/release.yml`, run by hand from `master` (Actions → Release → Run workflow), builds the signed `.aab` from repository secrets and sends it to Google Play (`internal` track, `draft` status by default). It refuses to run when a secret is missing and uploads R8's `mapping.txt`. Secrets the owner adds: `UPLOAD_KEYSTORE_BASE64`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_PASSWORD`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `GOOGLE_WEB_CLIENT_ID`, `PLAY_SERVICE_ACCOUNT_JSON`, and optionally `SENTRY_DSN` (without it the build has no crash reports and the run shows a warning) and `SENTRY_AUTH_TOKEN` with the repository variables `SENTRY_ORG` and `SENTRY_PROJECT` (then the run also uploads R8's mapping to Sentry under a UUID built into the app, with `@sentry/cli` 3.8.4 through `npx`; without them it warns and skips, and a failed upload never stops the release). The first upload to Play must still be manual. Setup steps (first manual upload, service account, secrets): `docs/SETUP.md`, "Publishing from GitHub". Working since 2026-12-07: every secret is set, the service account `github-release` (Google Cloud project "TAT App") can release to testing tracks, and 0.9.0 (versionCode 28) was its first upload, as a draft on internal testing.

**GitHub release workflow** (`.github/workflows/github-release.yml`, on `master` pushes that change `android/app/build.gradle.kts` or `docs/releases/`, and by hand): `scripts/github-releases.sh` gives every `docs/releases/<version>.md` without a tag the tag `v<version>`, on the commit that first set that `versionName` (the bump commit), and a GitHub release whose text is the file without its title line; the current version is marked latest. Already tagged versions keep their tag, and their release text is updated when the notes file changed (`--dry-run` lists what it would do). Then, if the release of the current `versionName` has no `TAT-demo.apk`, the job builds `:app:assembleRelease -Ptat.demo=true` and attaches it (the owner said yes on 2026-12-08): `tat.demo` forces demo mode (Supabase, Google client and Sentry settings blank whatever `local.properties` says), app id `app.tat.demo` with version suffix `-demo`, signed with the runner's throwaway debug key, never the upload key (so a newer demo may need the old one uninstalled first). The README's download link points to `releases/latest/download/TAT-demo.apk`. Nothing else is attached (no store APK, `.aab` or key). `scripts/release-version.sh` reads the version and fails when the notes file is missing; the CI checks job runs it too, so a bump without notes is red before merge. Notes are in English (owner's rule, 2026-12-08; 0.7.4 to 0.11.0 translated then, and the workflow updated their releases), public: never the owner's name; contact tat.app.contact@gmail.com. Notes for 0.7.4 to 0.9.0 were written on 2026-12-07; the first run after that merge creates their releases.

## Play Console upload (owner does it)

Play Console → TAT → Testar e lançar → Testes → (Teste interno / Teste fechado / Produção) → Criar nova versão → enviar o `.aab` → colar as notas → Salvar → Revisar versão → Iniciar lançamento. Release notes "Novidades desta versão": pt-BR and en-US, at most 500 characters, user-facing changes only, written at that moment with the `tat-play-notes` skill.
