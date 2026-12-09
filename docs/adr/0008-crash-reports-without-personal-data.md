# 0008. Crash reports with Sentry, personal data removed on the phone

- **Status:** Accepted
- **Date:** 2026-12-07 (PR #26)

## Context

Without crash reports, a crash on a seller's phone is invisible unless she complains. But the app holds customers' names, phone numbers and debts, and crash tools collect a lot by default (user, IP, device name, screenshots, typed text, request data). Under the LGPD, sending that to a third party needs a reason and a mention in the privacy policy.

## Options

1. **No crash reports**. Bad: problems are found late, by the sellers.
2. **Firebase Crashlytics**. Good: free, common on Android. Bad: ties the app to a Firebase project for one feature; less control over what each report holds before it is sent.
3. **Sentry**, started by hand with every automatic collection of personal data off, and a scrubber that cleans each event and breadcrumb before it leaves the phone.

## Decision

Option 3. `crash/CrashReporting` starts Sentry only when the build has a DSN; `crash/CrashScrubber` removes user, install id, IP and request data, and replaces e-mails, phone numbers, long digit runs, quoted values, keys and query strings in messages.

## Consequences

- Demo builds, CI and UI tests send nothing (no DSN).
- `CrashScrubberTest` fixes what a report may hold; a new exception that puts personal data in its message needs a new pattern and test.
- The privacy policy must name Sentry as a processor of these reports.
- Release stack traces stay obfuscated until the R8 mapping file is uploaded to Sentry (needs a token; still to do).

## Updates

- 2026-12-08: `release.yml` now uploads each build's R8 mapping to Sentry under a UUID built into the app (`SENTRY_AUTH_TOKEN` secret, `SENTRY_ORG` and `SENTRY_PROJECT` variables), so stack traces are readable. Builds made elsewhere stay obfuscated.
