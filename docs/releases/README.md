# Release notes

One file per version, named after its `versionName` (`0.9.0.md`), in **English** (owner's rule, 2026-12-08; the app's own texts stay pt-BR, so screen labels are quoted as they appear, with a short English gloss when needed). The first line is the release title (`# TAT 0.9.0`); the rest is the text of the GitHub release.

After a merge to `master` that changes `versionName` in `android/app/build.gradle.kts` or a file here, the **GitHub release** workflow (`.github/workflows/github-release.yml`) gives each version without a tag the tag `v<version>`, on the commit that set that `versionName`, and a release with this text. CI fails a branch whose `versionName` has no file here, so the release PR always carries its notes.

Public text: never the owner's name, never a key, password or account detail. Contact: tat.app.contact@gmail.com. The only file attached is `TAT-demo.apk` on the latest release: the app in demo mode (sample data, no login, debug key), added by the workflow. No store APK or `.aab` is attached.
