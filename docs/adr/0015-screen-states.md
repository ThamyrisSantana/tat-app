# 0015. One way to show loading, errors and empty screens

- **Status:** Accepted
- **Date:** 2026-12-08

## Context

Every screen that reads data goes through `AutoLoader` and `LoadState` (`Loading`, `Failed(message)`, `Ready(data)`), drawn by `LoadStateContent`, and every error message comes from `friendlyError`. A sweep of all screens in December 2026 found that the pieces were shared but the behaviour had gaps:

- **Data thrown away.** When a reload failed after the data was on screen (a server hiccup right after a payment, for example), the whole screen became "Não deu para carregar", although the copy on the phone was still good. "Tentar de novo" also blanked a screen that had data and showed a spinner.
- **A spinner that flashes.** Reads come from the copy in memory and usually end in a few milliseconds, so the spinner appeared for one frame on almost every screen change.
- **One message for every failure.** No internet, a sale deleted on another phone and a server error all showed the same title and a "Tentar de novo" button, even when trying again could not help.
- **Two forms with their own loading.** Nova venda kept its own error text; editing a customer whose load failed showed an empty form that could be saved.
- **Action errors drawn five different ways** (with and without the message style, Material's red instead of the app's, inside and outside a padding), and TalkBack did not read them when they appeared.

## Options

1. **Leave it to each screen.** Good: no shared change. Bad: the gaps above stay, and each new screen picks its own way.
2. **One `UiState` per screen** (a sealed class per ViewModel with every field). Good: very explicit. Bad: rewrites every ViewModel and its tests, and repeats the same loading code nine times.
3. **Grow the shared pieces that already exist.** `LoadState.Failed` carries an `ErrorKind`, `Ready` can carry the last `refreshError`, `AutoLoader` keeps data, `LoadingBox` waits before the spinner, and one `ErrorText` component draws action errors. Good: every screen gets the fix through the code it already calls; small diff; tested once. Bad: the rules live in shared code that a new screen must use (the conventions say so).

## Decision

Option 3. The rules every screen follows:

| Situation | What the seller sees |
|---|---|
| Loading | Nothing for 300 ms (`SPINNER_DELAY_MS`), then a spinner named "Carregando" for TalkBack |
| First load failed, no internet (`ErrorKind.OFFLINE`) | "Sem internet", the reason and "Tentar de novo" |
| The record no longer exists (`ErrorKind.GONE`, from `NotFoundException`) | "Isso não está mais aqui" and the reason, no retry button (the back arrow is the way out) |
| Any other failure (`ErrorKind.PROBLEM`) | "Não deu para carregar", the reason and "Tentar de novo" |
| A reload failed while data was on screen | The data stays, with a bar on top: "Não deu para atualizar", the reason, and the whole bar is "Tentar de novo" |
| Retry while data is on screen | The data stays (no spinner) while it loads again |
| Nothing to list | `EmptyBox` with an icon and a sentence |
| A save, delete or other action failed | `ErrorText` under the form or list, read aloud by TalkBack (polite live region) |
| No connection while using the app | The red offline banner (unchanged); sales and payments go to the queue ([ADR 0009](0009-offline-writes.md)) |

`errorKind(e)` decides the kind (network errors, also wrapped ones, are `OFFLINE`; `NotFoundException` is `GONE`; everything else `PROBLEM`), and `failureOf(e)` builds the `LoadState.Failed` with the message from `friendlyError`.

## Consequences

- Code: `ui/common/LoadState.kt` (`LoadState`, `AutoLoader`, `failureOf`), `ui/common/Errors.kt` (`ErrorKind`, `errorKind`, `friendlyError`), `ui/common/LoadStates.kt` (`LoadingBox`, `ErrorBox`, `RefreshFailedBar`, `EmptyBox`, `LoadStateContent`), `ui/design/Rows.kt` (`ErrorText`), `AppIcons.WifiOff`.
- A screen that loads data uses `AutoLoader` + `LoadStateContent`. A form that loads by hand (Nova venda, editing a customer) keeps a `LoadState.Failed?` and shows `ErrorBox` with a way to load again, never an empty form. Action errors use `ErrorText`, never a plain red `Text`.
- Tests: `AutoLoaderTest` and `ErrorKindTest` in `:core:ui` hold the rules; the ViewModel tests compare `LoadState.Failed(message, kind)`.
- Still open: the data layer throws a server error (not a network one) even when a saved copy exists, so a first load can still fail while a copy is on the phone; pull to refresh ignores its errors and relies on the offline banner.
