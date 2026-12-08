# 0017. "Atualização disponível" through Google Play In-App Updates

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

The owner asked for a notice inside TAT when a newer version exists, that either sends the seller to the Play Store or downloads the update without leaving the app. Sellers often keep an old version for weeks, and a fix (or a version that needs a new database function) only helps once it is installed. TAT is distributed through Google Play (closed test now, production later); the owner's own test APK is installed by hand.

## Options

1. **Play In-App Updates, flexible flow** (`com.google.android.play:app-update`): the app asks Play whether a newer version exists; Play shows its own confirmation, downloads in the background while the seller keeps working, and the app offers "Reiniciar" to install. Good: no server, no version list to keep, Play checks the signature, the download is the same one the store does. Bad: a new Google library, and it only works for installs that came from Play (not the test APK, debug builds or the emulator).
2. **Our own version check + link to the store**: keep the latest versionCode in Supabase and open the store page when it is higher. Good: no new library. Bad: one more thing to update at every release, and the seller still leaves the app to update.
3. **Download the APK inside the app**: fetch an APK from GitHub Releases and ask Android to install it. Bad: needs `REQUEST_INSTALL_PACKAGES`, which Play restricts for apps like TAT, and would ship APKs outside the store's review and signing.
4. **Immediate in-app update** (same library, full-screen, blocks the app until it updates). Bad: stops a seller in the middle of a sale for every release; worth keeping only for a future "this version no longer works" case.

## Decision

Option 1, chosen by the owner on 2026-12-08: `app-update` 2.1.0, flexible flow, in the module `:core:updates`.

## Consequences

- Each time TAT comes to the front, `AppUpdateViewModel.check()` asks Play. A violet line at the top of the main screens shows "Tem uma versão nova do TAT." with **Agora não** and **Atualizar**; while downloading, "Baixando a versão nova… 42%"; when done, "A versão nova está pronta." with **Reiniciar**. "Agora não" (or declining Play's screen) hides the offer until TAT is opened again; a download already started is always shown.
- When Play has nothing to say (not installed from Play, no Play services, offline) the line stays hidden, so demo builds, the test APK and the UI tests on the emulator never show it. It can only be tested on a phone that installed TAT from a Play track, with a higher versionCode published on that track (Play Console's internal app sharing also works).
- What the line shows is a pure function, `updateState` (`core/updates/.../UpdateState.kt`), unit tested in `UpdateStateTest`.
- The library brings its own R8 rules; no manifest permission is added.
- If a release ever must be forced (for example an incompatible database change), add an immediate flow behind Play's update priority instead of a new mechanism.
