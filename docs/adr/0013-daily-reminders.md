# 0013. Daily charge reminder from the phone's copy, with WorkManager

- **Status:** Accepted
- **Date:** 2026-12-07

## Context

The seller's day starts with "who do I charge today?". The app answers on Início, but only when she opens it; a forgotten installment turns into a late one. She asked for a reminder that comes by itself: once a day, at an hour she picks, saying how many customers are due today and how many are late.

The forces: it must work with no connection (many sellers are on prepaid data), cost nothing on the server, survive the phone restarting, never show customer names where someone else can read them (the phone sits on a shop counter), and Android 13+ needs the user's permission before any notification.

## Options

1. **Push from the server** (a scheduled database job and Firebase Cloud Messaging). Good: one place decides, works for many phones. Bad: a new service and key, server cost, needs the internet at that hour, and the server would send personal data to Google's push service.
2. **Exact alarm** (`AlarmManager.setExactAndAllowWhileIdle`). Good: on the minute. Bad: Android 12+ restricts exact alarms (special permission that Play reviews), and it has to be re-armed after every reboot by hand.
3. **WorkManager periodic job on the phone**, reading the local copy. Good: already in the app (ADR 0009), survives reboots, runs offline, no server change. Bad: Android may run it some minutes late (Doze), and a 24-hour period can drift a little after a late run.

## Decision

Option 3. `ReminderWorker` runs once a day as unique periodic work (`daily-charge-reminder`), first at the next chosen hour (`delayUntilNextReminder`). It reads `openInstallmentsDueUntil(today)` from the repository (the saved copy, offline), builds `DailyReminder` (customers due today and late, with what they still owe) and shows one notification only when there is something to charge. The reminder is off by default; she turns it on and picks the hour (6 to 21 h, 9 by default) in Ajustes, which asks for the notification permission on Android 13+.

## Consequences

- No server, no migration, no new library. Works in demo mode too.
- The notification shows counts and amounts only, never names, and is `VISIBILITY_PRIVATE` (hidden on the lock screen).
- A minute-exact reminder is not promised: it comes at the hour or a little after. Changing the hour re-enqueues the job (`CANCEL_AND_REENQUEUE`), which also realigns any drift. Brazil has no daylight saving time, so the hour does not jump twice a year.
- At most one reminder per day (`lastShownOn`), even if she changes the hour after one was shown.
- Signing out cancels the job and the notification; signing in again puts it back if it was on (`ReminderSettingsRepository.ensureScheduled`). The choice is a phone setting, not the shop's.
- Rules are unit tested (`DailyReminderTest`, `ReminderSettingsRepositoryTest`); the Ajustes switch is covered by `AppFlowTest.dailyReminderTurnsOnAndChangesItsHour`. Whether the notification really arrives at the hour is checked on the phone.
- Files: `domain/DailyReminder.kt`, `reminders/` (settings, worker, notification), `di/ReminderModule.kt`, `ui/settings/ReminderPanel.kt`.

## Updates

- 2026-12-07: the reminder code moved to its own module, `android/core/reminders` (package `reminders/`, `di/ReminderModule.kt`, the notification icon and texts), and `DailyReminder` to `android/core/domain`; the Settings panel stays in `feature/settings` ([ADR 0014](0014-modules.md)).
- 2026-12-08: the reminder and the dot on the app icon used to stay until she tapped the notification, with no place in the app to mark them read. Now each reminder shown is also kept on the phone (`ReminderInbox`, the last 30, cleared on sign-out) and listed in a new **Avisos** screen (`feature/notices`), opened from a bell with an unread dot on Início or by tapping the notification; opening it marks them read and clears the notification and the icon dot. Still nothing on the server and no names. Ajustes always shows a link to the phone's notification settings for TAT, since Android stops showing the permission prompt after two refusals.
- 2026-12-08: the notification's status bar icon is the TAT symbol in one colour (it was a generic bell), with the brand violet as the notification's accent (`setColor`).
