# Setup guide

How to connect TAT to Supabase, turn on Google sign-in, build the app and sign release builds. Back to the [README](../README.md).

- [Connecting to Supabase](#connecting-to-supabase)
- [Sign in with Google (optional)](#sign-in-with-google-optional)
- [Building](#building)
- [Release key](#release-key)
- [Publishing from GitHub](#publishing-from-github)

Without any of this the app runs in **demo mode**: sample customers and purchases kept in memory, no login, and a banner at the top. That is enough to try the app and to run the UI tests.

## Connecting to Supabase

1. Create a project at [supabase.com](https://supabase.com) (region South America, São Paulo).
2. Open **SQL Editor** and run each file in `supabase/migrations/` in name order, one at a time: `20261125000000_initial_schema.sql`, `20261126000000_flexible_payments.sql`, `20261127000000_per_seller_data.sql`, `20261129000000_drop_single_column_foreign_keys.sql`, `20261130000000_shops_and_account_deletion.sql`, `20261201000000_spread_extra_payment.sql`, then `20261203000000_edit_purchase.sql`.
3. In **Authentication → Sign In / Providers**, turn on **Allow new users to sign up**, and under **Email** keep **Confirm email** on and **Email OTP Length** at 6. Each seller sees only her own customers, products, sales and payments.
4. In **Authentication → Emails → Templates**, make the e-mails carry the code (`{{ .Token }}`) instead of a link. The app asks for that code. Paste each file into the template's **Source** tab:

   - **Confirm signup**, subject `Seu código do TAT`: [`supabase/email-templates/confirm-signup.html`](../supabase/email-templates/confirm-signup.html)
   - **Reset Password**, subject `Código para criar uma senha nova`: [`supabase/email-templates/reset-password.html`](../supabase/email-templates/reset-password.html)

   The logo they show is `site/email/tat-logo.png`, served by GitHub Pages (it has to be a PNG at a public address, because Gmail shows no SVG).

   Supabase's built-in e-mail sender only delivers to the project's team members and a few messages per hour. That is enough to test with your own address; before other sellers sign up, set up custom SMTP (**Authentication → Emails → SMTP Settings**). TAT sends through the Gmail account tat.app.contact (host `smtp.gmail.com`, port 465, an app password the owner typed herself) with **Authentication → Rate Limits** at 50 e-mails an hour; move to Resend or Brevo once TAT has its own domain.
5. In **Project Settings → API Keys**, copy the project URL and the `anon` public key (tab **Legacy API keys**) into `android/local.properties`:

   ```properties
   supabase.url=https://<project>.supabase.co
   supabase.anonKey=<anon public key>
   ```

6. Build again. The app now asks for the e-mail and password.

**Projects created before 2026-11-27** ran only the first two migrations: run `20261127000000_per_seller_data.sql` once in the SQL Editor. The data that already exists goes to the oldest account in **Authentication → Users**.

### Sign in with Google (optional)

The login and sign-up screens show **Continuar com Google** when the build has a Google client ID. The phone's own account picker opens (Android Credential Manager, no browser) and the Google ID token is exchanged for a Supabase session. A Google account with the same e-mail as an existing account signs in to that same account.

1. In [Google Cloud Console](https://console.cloud.google.com), create a project. Under **Google Auth Platform → Branding**, fill in the app name (TAT) and support e-mail; under **Audience**, choose **External** and publish the app (only the basic e-mail and profile scopes are used, so Google does not need to review it).
2. Under **Clients**, create a **Web application** client. Its client ID and secret go to Supabase; the client ID also goes to the app.
3. Under **Clients**, create one **Android** client per certificate that signs the app, all with package name `app.tat`: the debug key (SHA-1 `22:4D:8C:10:AF:55:2B:F4:C9:2E:FE:A7:41:46:72:AE:4E:25:14:7B` on the development machine), the upload key, and later the Play App Signing key (Play Console → **App integrity**). The upload key's SHA-1 (keytool asks for its password):

   ```powershell
   & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore C:\chaves\tat-upload.jks -alias tat-upload
   ```

4. In Supabase, **Authentication → Sign In / Providers → Google**: turn it on, paste the Web client ID in **Client IDs** and the Web client secret in **Client Secret**. Leave the nonce check on.
5. Add the Web client ID to `android/local.properties` and build again:

   ```properties
   google.webClientId=<Web client ID>.apps.googleusercontent.com
   ```

The client ID is public; the client secret only ever goes into the Supabase dashboard.

**Projects created before 2026-11-30** run `20261130000000_shops_and_account_deletion.sql` once and follow steps 3 and 4 above. Until then the app still works, but the shop name stays only on the phone. On the first sign-in after the update, a shop name saved on the phone is sent to the server.

**Projects created before 2026-12-01** run `20261201000000_spread_extra_payment.sql` once. Until then, money paid beyond the current installment goes to the next one instead of being split over all future installments (the app's preview already shows the new split).

**Projects created before 2026-12-03** run `20261203000000_edit_purchase.sql` once. Until then, saving an edited purchase fails with an unexpected error.

**Projects that ran `20261127000000_per_seller_data.sql`** must also run `20261129000000_drop_single_column_foreign_keys.sql`: without it Supabase refuses to download sales and payments (error PGRST201) and the app shows no customers.

`local.properties` is not committed. The public key is safe in the app because every table is protected by row level security:

- Every row has an `owner_id`. A signed-in seller reads and writes only rows whose `owner_id` is her own account; without signing in nothing can be read.
- Items, installments, payments and allocations carry the owner of their purchase or customer, and composite foreign keys keep them equal, so a sale can never point to another seller's customer or product.
- The database functions take the owner from the customer, so the future WhatsApp bot (service role) records each sale for the right seller.
- `delete_my_account()` runs with the function owner's rights (sellers cannot touch `auth.users`), but only ever on `auth.uid()`; anonymous users cannot call it.
- The bot tables (`authorized_senders`, `whatsapp_messages`, `bot_conversations`) have RLS on and no policies, so only the service role used by the webhook can reach them.

`supabase/tests/` runs the migrations on [PGlite](https://pglite.dev) (Postgres in WebAssembly, no server needed) with a stand-in for Supabase's auth schema and checks these rules for two sellers, anonymous users and the service role:

```powershell
cd supabase\tests
npm install
npm test
```

## Building

Requirements: JDK 17+ (Android Studio's bundled JBR works) and the Android SDK with platform 37.2.

```powershell
cd android
.\gradlew.bat testDebugUnitTest            # business-rule tests
.\gradlew.bat assembleDebug                # app/build/outputs/apk/debug/app-debug.apk
.\gradlew.bat :app:connectedDebugAndroidTest    # UI tests, with a phone or emulator connected
.\gradlew.bat assembleRelease              # shrunk with R8: app/build/outputs/apk/release/app-release.apk
```

Install on a phone with USB debugging on:

```powershell
adb install -r android\app\build\outputs\apk\debug\app-debug.apk
```

## Release key

Until a release key is configured, the release build is signed with the debug key (the build prints a warning). That is fine for your own phone, but create a release key before sharing the app, and keep it and its passwords safe: updates must be signed with the same key. With Play App Signing this key is the **upload key**; Google keeps the app signing key, and a lost upload key can be reset through Play Console support.

1. Create the key outside the repository (you choose and type the password):

   ```powershell
   New-Item -ItemType Directory -Force C:\chaves
   & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore C:\chaves\tat-upload.jks -alias tat-upload -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Back it up: the password in a password manager, the `.jks` file in private cloud storage and on a USB drive. Never commit it.

3. Add it to `android/local.properties`:

   ```properties
   release.storeFile=C:/chaves/tat-upload.jks
   release.storePassword=<password>
   release.keyAlias=tat-upload
   release.keyPassword=<password>
   ```


## Publishing from GitHub

`.github/workflows/release.yml` builds the signed `.aab` and sends it to Google Play. It runs only by hand, from `master`: **Actions → Release → Run workflow**, then pick the track (`internal` for the internal test, `alpha` for the closed test) and the status (`draft` leaves the release for you to roll out in Play Console; `completed` sends it out right away). Bump `versionCode` before each run: Play refuses a version code it has already seen.

### One-time setup

1. **First upload by hand.** Google Play only accepts uploads through the API after the app has a first release. Build the bundle on your computer (`.\gradlew.bat bundleRelease`, with the release key in `local.properties`) and upload `android\app\build\outputs\bundle\release\app-release.aab` in Play Console → **Testing → Internal testing → Create new release**. This also turns on Play App Signing.
2. **Service account.** In Google Cloud (the same project as the OAuth clients), **IAM & Admin → Service accounts → Create service account** (no roles needed), then **Keys → Add key → JSON**. In Play Console → **Users and permissions → Invite new user**, invite the service account's email with the app's **Release** permissions. Keep the JSON file private and delete it after step 3.
3. **Repository secrets.** In GitHub → **Settings → Secrets and variables → Actions → New repository secret**, add:

   | Secret | Value |
   |---|---|
   | `UPLOAD_KEYSTORE_BASE64` | The upload key in base64 (command below) |
   | `UPLOAD_KEYSTORE_PASSWORD` | The keystore password |
   | `UPLOAD_KEY_PASSWORD` | The key password (the same one, unless you chose another) |
   | `SUPABASE_URL` | Same as `supabase.url` in `local.properties` |
   | `SUPABASE_ANON_KEY` | Same as `supabase.anonKey` |
   | `GOOGLE_WEB_CLIENT_ID` | Same as `google.webClientId` |
   | `PLAY_SERVICE_ACCOUNT_JSON` | The whole content of the service account's JSON file |
   | `REVENUECAT_API_KEY` | Optional: the public key from "Selling TAT Pro" below |
   | `SENTRY_DSN` | Optional: the DSN from "Crash reports" below |
   | `SENTRY_AUTH_TOKEN` | Optional: the Sentry organization token from "Crash reports" below (step 6), with the `SENTRY_ORG` and `SENTRY_PROJECT` variables |

   The base64 of the key, copied to the clipboard:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\chaves\tat-upload.jks")) | Set-Clipboard
   ```

Secrets are never shown in the logs and are not available to pull requests from forks. The workflow refuses to run when one is missing, so it never publishes a demo-mode or debug-signed build. It also uploads R8's `mapping.txt`, so crash reports in Play Console show readable stack traces.

## Selling TAT Pro (optional)

Not needed to run TAT: until all of this is done and `pro_enabled` is switched on, the app shows nothing about plans. How it works: [ADR 0025](adr/0025-free-and-pro-plans.md).

1. In Play Console, create the subscription with two base plans, monthly and yearly, both renewing by themselves. Do not add a free trial or a discount offer: TAT's trial comes from the server and the app always sells the base plan.
2. In RevenueCat, create a project with a **Google Play** app for the package `app.tat` and connect Play with a service account (RevenueCat's guide shows how). Import the two products, and put them in the **current offering** as the **Monthly** and **Annual** packages.
3. Copy the app's **public** key (starts with `goog_`) to `android/local.properties` as `revenuecat.apiKey=goog_...`, and to the `REVENUECAT_API_KEY` repository secret for `release.yml`. A key that starts with `sk_` is secret and must never go into the app: the build refuses it.
4. In Supabase, **Edge Functions → Secrets**, add `REVENUECAT_WEBHOOK_SECRET` with a long random text you make up. It is a password: never put it in the repository or in a chat.
5. **Edge Functions → Deploy a new function → Via editor**, named exactly `revenuecat-webhook`: paste `supabase/functions/revenuecat-webhook/index.ts`, deploy, and turn **Verify JWT** off in the function's settings (RevenueCat has no Supabase session; the function checks the secret). With the Supabase CLI, `supabase functions deploy revenuecat-webhook` does the same.
6. In RevenueCat, set the transfer behaviour to **Keep with original App User ID**, then **Integrations → Webhooks**: the URL is `https://<project>.supabase.co/functions/v1/revenuecat-webhook` and the Authorization header is the text from step 4. Send a test event: it must answer 200.
7. Before switching Pro on, buy, cancel and restore with a Play **license tester** account. The app shows the TAT Pro screen only while `pro_enabled` is on.

## Crash reports (Sentry, optional)

Release builds can send crash reports to [Sentry](https://sentry.io) without personal data (what is sent: `.claude/docs/architecture.md`, "Crash reports"). Without a DSN the app sends nothing.

1. Create a free Sentry account (Developer plan) and choose the data region (EU or US); the region cannot be changed later.
2. Create a project for the **Android** platform (any name works; TAT's is `android`, in the `number-seven-applications` organization).
3. In the project's **Settings → Security & Privacy**, turn on **Data Scrubber**, **Use Default Scrubbers** and **Prevent Storing of IP Addresses**.
4. Copy the DSN from **Settings → Client Keys (DSN)**. It looks like `https://<key>@<org>.ingest.<region>.sentry.io/<project>`.
5. Add it to `android/local.properties` as `sentry.dsn=<DSN>` for builds made on your computer, and as the `SENTRY_DSN` repository secret for `release.yml`. Keep it out of the repository: it is not a password, but anyone who has it can send fake reports.
6. Readable stack traces (optional, recommended): in Sentry, **Settings → Developer Settings → Organization Tokens → Create New Token** (it only uploads files: it cannot read reports). Add it as the repository secret `SENTRY_AUTH_TOKEN`, and add two repository **variables** (Settings → Secrets and variables → Actions → Variables): `SENTRY_ORG` with the organization slug and `SENTRY_PROJECT` with the project slug (both are in the project's URL in Sentry). `release.yml` then uploads each build's R8 mapping to Sentry. The token is a password: type it only into GitHub, never into a chat or a file.
