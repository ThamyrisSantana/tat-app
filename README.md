# TAT

Android app for self-employed sellers to track customers, their purchases and the installments they still owe, and to collect payments over WhatsApp. A WhatsApp bot that registers purchases from a message is planned as phase 2.

The interface is in Portuguese (pt-BR).

## Name

The app is called **TAT** everywhere: under the launcher icon, in app info and as the Play Store title. The brand line, shown on the login screen, is "Você cuida das clientes. O TAT cuida do negócio."

The application ID (the app's identity on the phone and on Google Play) is `app.tat`. It must never change once the app is on the Play Store: a different ID is a different app. The Kotlin code keeps its `br.vendas.app` package, which users never see.

## What the app does

| Screen | What it does |
|---|---|
| Entrar / Criar conta | Sign in with e-mail and password, or with Google. New sellers create their own account and confirm the e-mail with a 6-digit code; a forgotten password is reset with a code too. Codes instead of links, so nothing depends on a website or on opening the e-mail on the same phone. |
| Primeiro acesso | A new account names its shop (and optionally its WhatsApp number) before anything else. |
| Clientes (customers) | List with what each customer owes; overdue amounts in red. Search by name or number, sort by name or amount owed, pull down to refresh. |
| Cliente (customer page) | WhatsApp number, total owed, overdue amount, next due date and purchase history. "Cobrar no WhatsApp" opens WhatsApp with a reminder of the open installments, ready for you to review and send. |
| Novo / Editar cliente | Name and WhatsApp number are required; the number must be unique. Removing a customer hides them but keeps their purchases. |
| Nova compra (new purchase) | Products and quantities, purchase date, cash or installments (2 to 24), first due date and a preview of the installments. |
| Compra (purchase) | Items, total and installments. Mark an installment as paid, undo a payment, cancel the purchase. |
| Pagamento (payment) | Any amount up to what is open. It pays the current installment and any overdue ones in full; money beyond that is split equally over the future installments, so all of them get smaller. A preview shows how the amount will be applied before confirming. |
| Produtos (products) | Name and price. Changing a price does not change past purchases. Products are deactivated, never deleted. |
| Resumo (summary) | Total to receive, total overdue, overdue installments and those due in the next 7 days. |
| Ajustes (settings) | Shop name and WhatsApp (saved on the server, so they follow the account to a new phone), sign out, and delete the account with all of its data. |

Business rules (installment rounding, due dates, balances) are described in [the specification](https://claude.ai/artifact/EjMCuTX9UYZSmvSHbUgr2b).

## Technology

| Part | Choice |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Navigation | Navigation Compose with type-safe (`@Serializable`) routes |
| Dependency injection | Hilt |
| Offline copy | Room |
| Backend | Supabase (PostgreSQL, Auth, row level security) via supabase-kt |
| Tests | JUnit for business rules, Compose UI tests with Hilt for end-to-end flows |

## Project layout

```
android/                      Android app
  app/src/main/java/br/vendas/app/
    domain/                   Money, phone numbers, installment plan, models
    data/                     SalesRepository, SalesSnapshot (shared rules), OfflineFirstRepository
      local/                  Room database (offline copy)
      supabase/               Supabase remote data source and auth
      demo/                   In-memory sample data (demo mode)
    di/                       Hilt module: demo or Supabase
    ui/                       Screens, one package per area; navigation/ holds the routes
  app/src/test/               Unit tests for the business rules
  app/src/androidTest/        UI tests (always run on sample data)
  app/schemas/                Room schema history
supabase/migrations/          Database schema, balance view, RLS and functions
supabase/tests/               Database tests (access rules, payment split): the migrations on an in-process Postgres
```

## How data flows

- **Reads** come from the copy saved on the phone (Room), kept in memory after the first load. It is refreshed from Supabase when older than 15 seconds, after every change, and on pull to refresh. Screens build their lists off the main thread.
- **Without internet** the saved copy is shown and a red banner says when it was last updated. Changes need internet and fail with a clear message.
- **Writes** go to Supabase first; the local copy is then refreshed. Purchases are created by the `public.create_purchase` database function, which saves the purchase, its items and its installments in one transaction and is the source of truth for installment amounts and due dates (`InstallmentPlan.kt` mirrors it for the on-screen preview and demo mode).
- **The shop** (name and WhatsApp) lives in `public.shops`, one row per account, with a copy on the phone so receipts work offline. An account without a shop is asked for one right after signing in.
- **Deleting the account** (Ajustes) calls `public.delete_my_account()`, which deletes the seller's rows in every table and her login.
- **Signing out** deletes the local copy. The copy also records which account it belongs to, so if a different account signs in on the same phone (after a session expired, say) the old copy is wiped before anything is shown.

## Languages

The app is in Brazilian Portuguese (`res/values/strings.xml`, the default) and English (`res/values-en/strings.xml`). It follows the phone's language; on Android 13+ each person can also pick it in **Settings → Apps → TAT → Language**. Money always shows as Brazilian reais (R$ 1.234,56); dates follow the language.

- Screens read texts with `stringResource` / `pluralStringResource`; code outside screens (ViewModels, error messages) uses `AppText`.
- New text goes into both files with the same name. Counts use `<plurals>`.
- The demo mode's sample data stays in Portuguese.

## Demo mode

Without Supabase settings the app runs in **demo mode**: sample customers and purchases kept in memory, no login, everything lost when the app closes. A banner at the top says so.

## Connecting to Supabase

1. Create a project at [supabase.com](https://supabase.com) (region South America, São Paulo).
2. Open **SQL Editor** and run each file in `supabase/migrations/` in name order, one at a time: `20261125000000_initial_schema.sql`, `20261126000000_flexible_payments.sql`, `20261127000000_per_seller_data.sql`, `20261129000000_drop_single_column_foreign_keys.sql`, `20261130000000_shops_and_account_deletion.sql`, then `20261201000000_spread_extra_payment.sql`.
3. In **Authentication → Sign In / Providers**, turn on **Allow new users to sign up**, and under **Email** keep **Confirm email** on and **Email OTP Length** at 6. Each seller sees only her own customers, products, sales and payments.
4. In **Authentication → Emails → Templates**, make the e-mails carry the code (`{{ .Token }}`) instead of a link. The app asks for that code.

   **Confirm signup**, subject `Seu código do TAT`:

   ```html
   <h2>Bem-vinda ao TAT</h2>
   <p>Seu código de confirmação é:</p>
   <p style="font-size:28px;font-weight:bold;letter-spacing:6px">{{ .Token }}</p>
   <p>Digite esse código no app. Se não foi você, ignore este e-mail.</p>
   ```

   **Reset Password**, subject `Código para criar uma senha nova`:

   ```html
   <h2>Senha nova no TAT</h2>
   <p>Seu código é:</p>
   <p style="font-size:28px;font-weight:bold;letter-spacing:6px">{{ .Token }}</p>
   <p>Digite esse código no app para criar uma senha nova. Se não foi você, ignore este e-mail: sua senha continua a mesma.</p>
   ```

   Supabase's built-in e-mail sender only delivers to the project's team members and a few messages per hour. That is enough to test with your own address; before other sellers sign up, set up custom SMTP (**Authentication → Emails → SMTP Settings**, with Resend or Brevo, for example).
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
.\gradlew.bat connectedDebugAndroidTest    # UI tests, with a phone or emulator connected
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

## Design

The look follows the TAT identity: violet (#6A3CF5) as the main color, orange (#FF7A2F) as the accent, deep navy (#15112B) for text and dark buttons, on a soft lilac-gray canvas with white cards. Titles and amounts use Sora; text uses Inter. Colors, fonts and text styles live in `ui/theme/Theme.kt`; shared pieces (cards, buttons, chips, hero card, icons, navigation bar) in `ui/design/`.

`design/` holds the brand sources: the symbol and logotype SVGs (`design/brand/`, turned into Android vectors by `design/svg2vd.mjs` or by hand), and the fonts' licenses (`design/fonts/`, SIL Open Font License 1.1). The launcher icon is a vector (the symbol on violet, plus a one-color version for themed icons). The app is always light, whatever the phone's dark mode.
