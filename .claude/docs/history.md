# History (frozen)

> **No longer updated since 2026-12-15** (owner's decision): a line per PR repeated `git log` and the PRs, and made every PR into a release branch conflict here. It stays as the record up to 0.13.4 (PR #110). For later changes look at:
>
> - **What changed in a version**: its release notes in [`docs/releases/`](../../docs/releases/README.md) (and the GitHub release made from them).
> - **What changed in a PR**: the pull request itself and `git log`.
> - **Why a big choice was made**: the decision records in [`docs/adr/`](../../docs/adr/README.md).
> - **How things are now**: the topic files in this folder.

Newest first.

## Pull requests in 0.13.4

In preparation as 0.13.4 (versionCode 37) on `release/v0.13.4`, branched from `master` after 0.13.3 merged and was uploaded: the header add buttons on Clientes and Catálogo (#94) and every modal as a bottom sheet (#95); no migration. The free and Pro plans (#79, migration 16) still wait for the day Pro is turned on; 0.14.0 stays reserved for the Room/Flow sync. The receipt's save button is shortened to "Salvar" (#99).

| PR | Change | Details in |
|---|---|---|
| #110 | The owner sent a design for the date panel ("Data da venda" in Nova venda): the chosen date under the title, the X in a grey circle, "Hoje" and "Ontem" shortcuts, the month on a grey card with round arrows and the chosen day in a violet circle, and pill buttons Cancelar and "Usar hoje, 15/12". Same panel for 1º vencimento and Data do pagamento. Material's `DatePicker` is gone; swiping months, today's outline and the year list are kept (`MonthCalendar`, `AppSheet(subtitle, roundClose)`, `SheetActions(pill)`); "Data da compra" is now "Data da venda" | [design-system.md](design-system.md) |
| #109 | The owner sent a design for Início: the TAT logo alone on the left of the header (the date and greeting are gone) with the bell and Ajustes on the right; the navy "Total a receber" card gets an orange and a violet circle and, under its bar, three small translucent tiles Em atraso / Em 7 dias / Depois with amount and caption ("3 parcelas", "a vencer"), replacing the bar legend and the two tiles below the card; late rows show the amount above Cobrar and "3/4 · venceu 05/11"; upcoming rows show "Parcela 2/2" with the amount and a "Vence hoje" (orange) or weekday-and-date pill. Same data as before (`HeroStyle.NAVY_CIRCLES`, `HeroStat`, `DashboardData.laterTotal`) | [product.md](product.md), [design-system.md](design-system.md) |
| #106 | The owner sent a design for Clientes: the count in a grey pill beside the title, a light red "N clientes com atraso · R$ X vencidos" strip that opens Clientes com atraso, "Maior valor / Nome A–Z" as a segmented control (the "Ordenar:" label is gone), "Próxima: dd/mm" or a red "Venceu dd/mm" under each name and dotted "Em dia" / "R$ X atrasado" chips. Same data as before; the "Cadastro removido" tag stays (`OverdueStrip`, `ScreenHeader(count)`, `StatusPill(dot)`) | [product.md](product.md), [design-system.md](design-system.md) |
| #100 | The text sent with the Comprovante after Cobrar is now only the greeting ("Oi, <nome>! Tudo bem? Segue o comprovante da sua compra de <data>."); the list of open installments and the open total were removed at the owner's request, since the receipt image already shows them | [product.md](product.md) |
| #107 | The owner sent a design for Catálogo and Novo item: the rows lose the arrow (name left, price right), and the new item panel gets the placeholders "Ex.: Camiseta estampada" and "0,00", the grey hint "Preencha o nome e o preço para salvar." while the button is off, and "Salvar item". The X stays in the grey square of every other panel and the buttons keep their 14dp corners | [product.md](product.md) |
| #108 | The owner sent a design for Editar cliente: a white card with the initials, the name and "Assim aparece na sua lista"; labels above the fields (`FormField` gained `labelNote`, `minLines` and `leading`), a grey "+55" box beside the WhatsApp field (visual only, the phone check is unchanged), Observações (opcional) with an example; Remover cliente and Apagar dados pessoais as red rows in an "OUTRAS AÇÕES" card, each with a line telling them apart; "Salvar alterações" in navy on a fixed bottom bar. Same screen for Cadastrar cliente; no texts with gender | [product.md](product.md), [design-system.md](design-system.md) |
| #98 | The owner asked for the top of the customer screen as in her design: the phone alone under the name, and a white "Total devido" card with an "Em dia" or "Em atraso" chip, a green bar of what was paid of everything bought ("Pagou X de Y em compras", paid amount in bold), a red row with how long and how much is late when it is, a grey "Próximo vencimento" row with a calendar icon, and the notes last. Same data as before | [product.md](product.md) |
| #97 | The owner found the bottom message covered the buttons' loading state and the payment confetti: the message (toast) now shows at the top of the app, rounder (24dp), with only the X. Desfazer is gone from it: a sale is cancelled from its screen and a payment removed from its row, as before; `UserMessage` lost `undo`/`undoneText` and `RootViewModel.undo` | [design-system.md](design-system.md), [business-rules.md](business-rules.md) |
| #99 | Comprovante: the "Salvar imagem" button wrapped to two lines; it now reads "Salvar", with "Salvar imagem do comprovante" as its TalkBack description | [product.md](product.md) |
| #95 | Every modal is now a panel from the bottom, after the owner's reference for Editar item: drag handle, bold title with an X in a grey square, labels above the fields, Cancelar outlined and the action in navy. Covers the catalog item form ("Disponível para venda" row, dashed "Não dá para apagar" box), Trocar/Criar senha, the calendar, the pickers and every confirmation (`AppSheet`, `SheetActions`, `FormField`; `DialogParts` removed) | [design-system.md](design-system.md), [product.md](product.md) |
| #94 | The add buttons leave the bottom right corner: Clientes and Catálogo show a compact deep navy "+ Cliente" / "+ Item" button in the header, right of the title, as in the owner's design (`HeaderAddButton` replaces the `AddButton` FAB) | [product.md](product.md), [design-system.md](design-system.md) |
| #102 | The owner sent a design for Nova venda: customer card with avatar and a white "Hoje, 09/12" date chip (Trocar kept beside the name), grey "ITENS" and "PAGAMENTO" labels, white steppers, À vista / A prazo on the canvas, one installments card (Parcelas, 1º vencimento, a compact juros box with "Opcional", "Como fica" listing each installment), "+ Adicionar observação" and a flat bottom bar with a navy "Salvar venda". The dashed "Adicionar item" is unchanged. `Stepper` takes a `background`, `DateChip` a `text` | [product.md](product.md), [design-system.md](design-system.md) |
| #101 | Nova venda: the item rows (name, price, stepper) line up with the Pagamento card; `CartRow` is a plain row without `ListRow` padding and `CartPanel` uses the same 14dp insets as `PaymentPanel` | [design-system.md](design-system.md) |
| #105 | The owner sent designs for the two pickers of Nova venda: "Adicionar item" (grey "Buscar no catálogo" box, name · semibold price · round grey +, navy "+ Criar item" at the bottom) and "Quem está comprando?" (grey pill "Buscar por nome ou número", 44dp avatar, name, phone, chevron, navy "+ Cadastrar cliente" at the bottom). Inline creation and `Cadastrar "Nome"` kept. `SearchField` takes `filled` and `shape` | [product.md](product.md), [design-system.md](design-system.md) |
| #104 | The owner sent a design for the "Descartar esta venda?" panel of Nova venda: the message under the title beside the trash icon, no X, a grey summary of what would be lost (customer initials, "Lita · 1 item", "A prazo em 7x" or "À vista", the total) and "Continuar editando" and red "Descartar" side by side at the same width, with the app's button corners. Editing a sale shows the same panel with its own title. `ConfirmDialog(messageBesideIcon, summary)`, `ConfirmSummary`, `SheetActions(evenSplit)`, `AppSheet(header)` | [design-system.md](design-system.md) |
| #103 | The owner sent a design for Ajustes: grey upper-case group titles (SEU NEGÓCIO, LEMBRETES, CONTA, SOBRE) over white cards, labels above the business name and WhatsApp fields, a grey "No comprovante aparece: …" band, a navy Salvar (the pill shape kept, as she asked), and rows with the icon in a grey rounded square and an arrow. Every function stays: hour stepper, permission notices, Sair, Excluir conta, Sobre, Termos and Privacidade. `GroupTitle` moved to the design system; new `IconTile` and `AppIcons.Phone` | [product.md](product.md), [design-system.md](design-system.md) |
| #96 | Release 0.13.4 (versionCode 37) | [build-and-release.md](build-and-release.md) |

## Pull requests in 0.13.3

Released as 0.13.3 (versionCode 36), merged to `master` on 2026-12-14 (tag `v0.13.3`) and uploaded by `release.yml` as a draft on internal testing the same day; no migration.

| PR | Change | Details in |
|---|---|---|
| #93 | Release 0.13.3 (versionCode 36) | [build-and-release.md](build-and-release.md) |
| #92 | The owner found the "Cadastro removido" mark too easy to miss. A removed customer who still owes now carries an amber "Cadastro removido" tag with an icon under the name in Clientes, Clientes com atraso, Início and A receber, and their screen opens with an amber "Cadastro removido" box that says why Nova compra is off. `StatusPill` takes an optional icon, `ListRow` a `tag` line, `NoteBox` a `title`; `OpenInstallment.customerRemoved` | [product.md](product.md), [design-system.md](design-system.md) |
| #91 | Cobrar now sends the sale's Comprovante image straight to the customer's WhatsApp chat with a text of what is still open (on Cliente and Início); the text-only WhatsApp charge message is gone. A customer with several open sales picks one first | [product.md](product.md) |
| #89 | Loading state on the action buttons: the label fades, the button narrows to three hopping dots, then a check with "Pagamento registrado" / "Venda salva" and confetti for a new payment or a new sale (the paid-off celebration follows when the sheet closes); "Salvando…" / "Entrando…" texts removed | [design-system.md](design-system.md), [product.md](product.md) |
| #88 | The bottom message (toast) gets an X to close it and rounder 14dp corners, as in the owner's reference, and a slightly see-through navy (90%); new `Toast` component in the design system and the catalog | [design-system.md](design-system.md) |
| #90 | The owner kept only the new navigation bar from 0.13.2 (icons only, violet + for Nova venda in the middle) and asked to undo the rest of its look: reverts #78 (gray background), #80 (compact sizes), #82 (smaller corners and design marks, except the navigation bar), #83 and #84 (form designs and labels above fields) and #85 (Início list links, compact login). #76 (catalog) and #77 (removed customers who owe) stay | [design-system.md](design-system.md), [product.md](product.md) |

## Pull requests in 0.13.2

In preparation as 0.13.2 (versionCode 35) on `release/v0.13.2`, branched from `master` after 0.13.1 merged (and was uploaded): the compact sizes and the neutral gray background, removed customers who still owe kept in the overdue list (migration 15, already on the server), and the design-system component catalog. The free and Pro plans (#79, migration 16) wait for the day Pro is turned on; 0.14.0 stays reserved for the Room/Flow sync. Feature PRs #76, #77, #78 and #80 target `release/v0.13.2`; their rows are moved here from the unreleased table as they merge.

| PR | Change | Details in |
|---|---|---|
| #81 | Release 0.13.2 (versionCode 35) | [build-and-release.md](build-and-release.md) |
| #77 | Fix: "Clientes com atraso" showed nobody while Início showed a late installment, because the customer had been removed. A removed customer who still owes now stays in Clientes and Clientes com atraso ("Cadastro removido") until paid off, without new sales; migration 15 keeps the `customer_balances` view in line ([ADR 0024](../../docs/adr/0024-removed-customers-who-owe.md)) | [business-rules.md](business-rules.md) |
| #78 | Neutral light-gray background (`#F5F5F5`) instead of the lilac gray; borders, dividers, tracks and recessed boxes also neutral; cards stay white | [design-system.md](design-system.md) |
| #76 | Component catalog: a `@Preview` of every design system component by category (with 200% text), the `:catalog` app (Showkase, debug only) and Roborazzi screenshot tests compared with master in CI; `ConfirmDialog`'s card split out as `ConfirmDialogCard`. No change for the seller | [design-system.md](design-system.md), [ADR 0023](../../docs/adr/0023-component-catalog.md) |

## Pull requests in 0.13.1

In preparation as 0.13.1 (versionCode 34) on `release/v0.13.1`, branched from `master` after 0.13.0 merged: the new icon and totals cards, the terms of use and privacy links, more ViewModel tests, gender-neutral texts and services in the catalog; no migration (0.14.0 is kept for the Room/Flow sync). Feature PRs target `release/v0.13.1`.

| PR | Change | Details in |
|---|---|---|
| #70 | Launcher icon: the TAT symbol in light violet and orange on deep navy (`#15112B`), symbol at 42% inside the safe zone; themed icon resized to match | [design-system.md](design-system.md) |
| #72 | The "Total a receber" card on Início and "Vendidos no mês" / "Vendidos no ano" on Relatórios use the dark "Resumo do dia" style: `HeroStyle.NAVY`, tokens `darkCard` and `onDarkCardMuted`, coloured TAT arcs in the corner | [design-system.md](design-system.md) |
| #74 | Unit tests for the last five ViewModels (Login, Settings, ShopSetup, Root, AppUpdate) and `SettingsRepository`; the shop's phone copy moves behind `ShopSettingsStore` and Google Play behind `UpdateSource` so they run on the JVM. No change for the seller | [testing.md](testing.md) |
| #73 | Terms of use rewritten (`site/termos/`: LGPD controller/operator roles, banned uses, future paid plan, not a lender); privacy policy updated for service providers, interest, anonymising and export; the public pages link to each other; links to both pages under the login forms and in Ajustes | [product.md](product.md) |
| #75 | Gender-neutral texts everywhere ("você", "seu negócio", "quem compra", "clientela"; no "Obrigada", "a cliente", "sua loja") and services in the catalog: "Produtos" becomes "Catálogo", texts say "item" or "produto ou serviço", reports show "Mais vendidos"; demo data gets two services. No migration ([ADR 0022](../../docs/adr/0022-services-in-the-catalog.md)) | [product.md](product.md) |

## Pull requests in 0.13.0

In preparation as 0.13.0 (versionCode 33) on `release/v0.13.0`, branched from `release/v0.12.0`: security, tests, LGPD and architecture follow-ups from the 2026-12-08 review. Feature PRs target `release/v0.13.0`.

| PR | Change | Details in |
|---|---|---|
| #65 | `release.yml` uploads each build's R8 mapping to Sentry (readable stack traces; `SENTRY_AUTH_TOKEN` secret, `SENTRY_ORG`/`SENTRY_PROJECT` variables); Performance runs weekly on `master`; the private backup repository opens an issue when a night fails; test counts and an ADR link fixed | [build-and-release.md](build-and-release.md), [ADR 0008](../../docs/adr/0008-crash-reports-without-personal-data.md), [ADR 0011](../../docs/adr/0011-nightly-backups.md) |
| #67 | Money tables written only by the database functions: sellers read purchases, items, installments, payments and allocations but cannot insert, update or delete them; the seven money functions are `security definer` and check the seller themselves (migration 13, `money-writes.test.mjs`); ADR 0019 | [database.md](database.md), [ADR 0019](../../docs/adr/0019-money-writes-only-through-functions.md) |
| #68 | "Today" (`Clock`) and translated texts (`AppText`) are injected through Hilt instead of globals; composables use `LocalClock` and `rememberAppText()`; tests use `fixedClock()` and `TestTexts`; ADR 0020 | [architecture.md](architecture.md), [ADR 0020](../../docs/adr/0020-injected-clock-and-texts.md) |
| #66 | Unit tests for 8 more ViewModels (Dashboard, PurchaseDetail, CustomerDetail, CustomerList, CustomerForm, Receivables, Receipt, Reports); `FakeSalesRepository` spreads payments over installments; core coverage minimum 71 → 80 | [testing.md](testing.md) |
| #64 | Release 0.13.0 (versionCode 33); the Baseline Profile journey finds the customer list again when its node goes stale | [build-and-release.md](build-and-release.md) |
| #69 | LGPD: "Apagar dados pessoais" anonymises a customer for good (migration 14, `anonymize_customer`) and "Exportar meus dados" shares six CSV spreadsheets in a .zip; ADR 0021 | [ADR 0021](../../docs/adr/0021-forget-a-customer-and-export.md), [security.md](../../docs/security.md) |

## Pull requests in 0.12.0

Merged after 0.11.1 was uploaded. Prepared as 0.12.0 (versionCode 32) on `release/v0.12.0`.

| PR | Change | Details in |
|---|---|---|
| #61 | New Demo media workflow films the app on the emulator (`DemoTourTest`) for the README's GIF and real screenshots. The latest GitHub release gets `TAT-demo.apk` (`-Ptat.demo=true`: demo mode, `app.tat.demo`, debug key), linked at the top of the README | [build-and-release.md](build-and-release.md) |
| #62 | Interest on a sale in installments: optional percent of the total in Nova venda, recorded on the sale (migration 12), shown on the sale, receipt and reports; ADR 0018 | [business-rules.md](business-rules.md), [ADR 0018](../../docs/adr/0018-interest-on-installments.md) |
| #63 | Release 0.12.0 (versionCode 32); the 0.11.1 notes now list what its Play build carried | [build-and-release.md](build-and-release.md) |

## Pull requests in 0.11.1

Released as 0.11.1 (versionCode 31), uploaded on 2026-12-08 from `master` after #56 to #59. PR #60 (the bump and its notes) merged before them, so the `v0.11.1` tag sits on the bump commit and lacks them; the Play build has them.

| PR | Change | Details in |
|---|---|---|
| #60 | Version 0.11.1; the missing-notes CI error now says the notes are in English | [build-and-release.md](build-and-release.md) |
| #57 | Products: "Apagar produto" is off, with the reason under it, for a product already in a sale, instead of failing after the tap (ADR 0016 update) | [product.md](product.md), [ADR 0016](../../docs/adr/0016-delete-unsold-products.md) |
| #58 | Avisos screen (`feature/notices`): the daily reminders received on the phone, opened from a bell with an unread dot on Início or by tapping the notification; opening it marks them read and clears the notification and the icon dot. Ajustes has a "Notificações do TAT no celular" link to the phone's notification settings, and the reminder panel re-reads them on return. The notification icon is the TAT symbol. UI tests save screenshots (CI artifact `ui-screenshots`) | [product.md](product.md), [architecture.md](architecture.md), [ADR 0013](../../docs/adr/0013-daily-reminders.md) |
| #59 | "Atualização disponível": a violet line on the main screens when Google Play has a newer TAT, with Atualizar (downloads inside the app) and Reiniciar; new module `:core:updates`, library `com.google.android.play:app-update` 2.1.0; ADR 0017 | [product.md](product.md), [ADR 0017](../../docs/adr/0017-in-app-updates.md) |
| #56 | GitHub release notes (`docs/releases/`) are in English, 0.7.4 to 0.11.0 translated. New `tat-play-notes` skill writes the Play Console "What's new" text at publish time from what went into the version (not stored in the repo or the release PR); the GitHub release workflow now updates an existing release's text when its notes file changes | [build-and-release.md](build-and-release.md) |

## Pull requests in 0.11.0

Merged after 0.10.0 was uploaded. Released as 0.11.0 (versionCode 30).

| PR | Change | Details in |
|---|---|---|
| #48 | Release `.aab` carries native debug symbols (`debugSymbolLevel = "SYMBOL_TABLE"`), after Play warned about versionCode 29 | [build-and-release.md](build-and-release.md) |
| #55 | Fixes from the owner's phone test of 0.10.0: "Apagar produto" for products no sale has (ADR 0016); the Google sign-in error in a red box under the Google button; the "Próxima parcela" and "Tudo em aberto" cards in Registrar pagamento fit their text | [product.md](product.md), [ADR 0016](../../docs/adr/0016-delete-unsold-products.md) |
| #50 | Loading, errors and empty screens follow one rule set: a failed reload keeps the data with a "Não deu para atualizar" bar, retry keeps data on screen, the spinner waits 300 ms, "Sem internet" and "Isso não está mais aqui" titles (no retry for a deleted record), editing a customer whose load failed shows the error instead of an empty form, one `ErrorText` (read by TalkBack) for every action error; ADR 0015 | [architecture.md](architecture.md), [ADR 0015](../../docs/adr/0015-screen-states.md) |
| #51, #52 | Sign-up and password e-mails: branded templates with the code in `supabase/email-templates/`, the logo PNG in `site/email/` for GitHub Pages, Supabase now sends through the Gmail account | [database.md](database.md) |

## Pull requests in 0.10.0

Merged after 0.9.0 was uploaded. Released as 0.10.0 (versionCode 29).

| PR | Change | Details in |
|---|---|---|
| #47 | Release 0.10.0 (versionCode 29). Release run #5 had failed because Play refuses a versionCode already used (28, uploaded as 0.9.0); the workflow itself worked | [build-and-release.md](build-and-release.md) |
| #46 | Versions are published under the repository's Releases: tags `v0.7.4` to `v0.9.0` with pt-BR notes from `docs/releases/`; the new GitHub release workflow tags and releases each new `versionName` merged to `master`, and CI fails a bump without its notes file. README rewritten for the "TAT: Gestão do seu negócio" positioning (sellers and service providers), with highlights, the store screenshots, a release badge, a contact section and no personal name | [build-and-release.md](build-and-release.md) |
| #43 | The app is split into Gradle modules: `:core:domain` (pure Kotlin), `:core:data`, `:core:crash`, `:core:reminders`, `:core:designsystem`, `:core:ui`, `:core:testing` and one `:feature:*` per screen area, with convention plugins in `build-logic`; texts move to `core/ui` (component texts to `core/designsystem`); Kover merged from every module; Build time workflow compares master and the branch; ADR 0014 | [architecture.md](architecture.md), [ADR 0014](../../docs/adr/0014-modules.md) |
| #44, #45 | Privacy policy and account-deletion page (pt-BR) in `site/`, published to GitHub Pages by the new `pages.yml` workflow (https://thamyrissantana.github.io/tat-app/privacidade/ and /excluir-conta/); the workflow refuses to publish while the contact email placeholder is unfilled | [docs/security.md](../../docs/security.md#account-deletion-lgpd-and-google-play) |
| #42 | Daily charge reminder: a switch and hour in Ajustes (off by default, 9 h); once a day WorkManager reads the copy on the phone, offline, and notifies how many customers are due today and late with the amounts, no names; `POST_NOTIFICATIONS` asked when turned on; ADR 0013 | [architecture.md](architecture.md#daily-charge-reminder), [ADR 0013](../../docs/adr/0013-daily-reminders.md) |
| #40 | First restore drill passed on 2026-12-07 (all row counts matched); migration 11 confirmed on the server | [docs/security.md](../../docs/security.md#restore-drill-log) |
| #39 | Security: `docs/security.md` (threat model, rate limits, backups, account deletion flow) and `SECURITY.md`; migration 11 limits writes per seller (120 a minute, 2000 a day, HTTP 429); nightly encrypted backup with a restore drill in the private `tat-backups` repo; ADRs 0010 and 0011 | [docs/security.md](../../docs/security.md) |
| #37 | New sales and payments work offline: a queue in its own Room database (`outbox.db`), shown at once over the saved copy, sent oldest first by WorkManager with an id made on the phone; migration 10 (`p_id` on `create_purchase` and `register_payment`) makes a retry record nothing twice; banner for unsent and refused records, sign-out warning; WorkManager 2.12.0; ADR 0009 | [architecture.md](architecture.md), [ADR 0009](../../docs/adr/0009-offline-writes.md) |
| #38 | Performance measured: Baseline Profile (`android/baselineprofile`, Macrobenchmark 1.5.0, `profileinstaller` 1.4.1) generated and measured in the new Performance workflow (cold start 1682 → 1270 ms, −24%, on the CI emulator); CI reports the release APK size against master (3.96 MB, fails past +10%) and the Compose stability report; `compose-stability.conf` marks `java.time`, read-only collections, `SalesSnapshot` and `TopLevel` stable; ADR 0012 | [build-and-release.md](build-and-release.md), [ADR 0012](../../docs/adr/0012-measured-performance.md) |
| #41 | Accessibility checked by machine: every UI test runs the Accessibility Test Framework (`ui-test-junit4-accessibility`), plus a test over each main screen; fixes it and a code sweep found: 48dp round buttons, steppers and list rows, stepper names for TalkBack, the bar chart as one touch target with an "Abrir <mês>" action per bar, rank number contrast | [design-system.md](design-system.md) |

2026-12-07: the owner ran migrations 6, 8 and 10 on the server, in that order.

2026-12-07: CD set up end to end. versionCode 27 went to internal testing by hand (Play App Signing on), then 0.9.0 (28) was the first upload by `release.yml`.

## Pull requests in 0.9.0

All merged on 2026-12-03 unless noted. Released as 0.9.0 (versionCode 28). Pull requests merged after it go in a new section above this one.

| PR | Change | Details in |
|---|---|---|
| #33 | Architecture decision records in `docs/adr/`: eight records (Supabase, money in cents, money rules in SQL, RLS per seller, offline reads, incremental sync, demo mode, crash reports) and a template; the `tat-adr` skill keeps them current (owner's rule: a changed business rule, technology or architecture decision updates the records in the same PR), wired into docs sync, code review, DB changes and dependency updates; Dependabot skips Kotlin 2.5 until Hilt reads its metadata | [docs/adr](../../docs/adr/README.md) |
| #26 | Crash reports with Sentry (`sentry-android-core` 8.67), on only when the build has a DSN, with personal data removed before sending (`crash/CrashScrubber.kt`); `release.yml` takes an optional `SENTRY_DSN` secret | [architecture.md](architecture.md#crash-reports) |
| #25 | detekt static analysis in CI (new findings fail, 66 existing ones in a baseline) and Dependabot grouped update PRs | [build-and-release.md](build-and-release.md) |
| #24 | A sale being typed survives Android killing the app in the background: kept in `SavedStateHandle` as JSON (`SavedSale.kt`), with process-death tests | [architecture.md](architecture.md) |
| #23 | Customer detail, receipt and the app frame split into parts with `@Preview`s; `CustomerDetailViewModel` in its own file. No screen file is over 300 lines (no behaviour change) | [architecture.md](architecture.md) |
| #22 | Unit test coverage with Kover in CI: summary per area, README badge, a minimum for `domain/` and `data/` that fails the PR | [testing.md](testing.md) |
| #19 | ViewModel unit tests: `FakeSalesRepository`, `MainDispatcherRule`, `TestTexts`, kotlinx-coroutines-test 1.11.0 and Turbine 1.2.1; first 10 tests for Produtos and Nova venda (loading, error, save, undo). `AutoLoader.workDispatcher` and `AppText.useForTests` added for tests | [testing.md](testing.md) |
| #20 | Login, new sale, sale detail and Relatórios screens split into parts files with `@Preview`s on demo data; `ReportsViewModel` in its own file (no behaviour change) | [architecture.md](architecture.md) |
| #21 | CI: a new push cancels the older run of the same PR or branch; `master` runs are never cancelled | [build-and-release.md](build-and-release.md) |
| #17 | ViewModels moved out of the screen files into their own `<Name>ViewModel.kt` (no behaviour change), first step of the "pleno" quality plan | [architecture.md](architecture.md) |
| #16 | Relatórios shows the year too: Mês / Ano switch, 12-month chart, change on the year before, best month and average per month | [product.md](product.md) |
| #18 | UI tests cover the remaining main flows (20 tests): undoing a payment, editing and deleting a sale without payments (`AppFlowTest`), and the offline banner with the saved data still on screen (`OfflineFlowTest`, which runs the app as if connected to Supabase so the demo banner does not hide the offline one) | [testing.md](testing.md) |
| #15 | Customer screen shows what she paid in total: "Já pagou X de Y em compras" under Total devido (`totalPaid`, `totalBought` in `domain/Models.kt`) | [product.md](product.md) |
| #14 | UI tests (`AppFlowTest`) run in CI on an emulator, all 13 passing; the emulator stays forbidden on the owner's PC only. First run found: `AppText` not set up under `HiltTestApplication` (runner fixed), the add button's label missing for TalkBack (`AddButton` rebuilt), and three flows out of date with the new sale screen | [testing.md](testing.md) |
| #13 | Design round 3, part 1: notice screens with an icon (`IconBadge`, `ErrorBox`, `EmptyBox`), product search and the app's product dialog, customer and product pickers as bottom sheets (`PickerSheet`), Ajustes split into Sua loja / Conta / Sobre (`MenuRow`), shared `SearchField`, typography tokens for Relatórios and A receber | [design-system.md](design-system.md) |
| #12 | Incremental sync: a refresh downloads only what changed (migration 9, `deleted_rows`, `SyncChanges.kt`) | [architecture.md](architecture.md) |
| #9 | CD: manual `release.yml` that publishes the signed `.aab` to Google Play | [build-and-release.md](build-and-release.md) |
| #8 | Delete a sale for good (`delete_purchase`, migration 8, "Apagar venda") | [business-rules.md](business-rules.md) |
| #7 | Receipt: "Enviar para <nome>", with "Outro app" and "Salvar imagem" as labelled buttons | [product.md](product.md) |
| #6 | Receipt goes straight to the customer's WhatsApp chat (Business first) | [product.md](product.md) |
| #5 | Edit a sale (`update_purchase`, `update_purchase_details`, migration 7) | [business-rules.md](business-rules.md) |
| #4 | Field errors clear when the value is fixed; shop setup keeps Começar above the keyboard | [product.md](product.md) |
| #3 | Ask before discarding a sale being typed; Cobrar disabled when nothing is owed | [product.md](product.md) |
| #2 | CI on GitHub Actions (unit tests, lint, release build, database tests) | [build-and-release.md](build-and-release.md) |
| #1 (2026-12-01) | README rewritten, setup moved to `docs/SETUP.md`, proprietary licence | |

Same day: the owner created the upload key (see [build-and-release.md](build-and-release.md)) and saved the `tat-store-release` skill to her account. The Claude docs were split into `.claude/docs/` with an index in `CLAUDE.md`, and project skills were added in `.claude/skills/` (new feature, DB change, tests, code review, accessibility, security, performance, docs sync, bug triage, dependency updates, DB backup, phone test plan, release PR) (PR #10).

2026-12-04: the code and docs were reorganised so Claude reads and changes the project more reliably (owner's request after a review of how the AI reads the repo). Rules that were only text are now checked by machines: Claude hooks in `.claude/settings.json` (secret files, emulator, old migrations, ktlint on each edit, texts in both languages) and a CI checks job (`scripts/check-strings.mjs`, `scripts/check-migrations.sh`, `scripts/ktlint.sh`, ktlint 1.8.0 approved by the owner). Mirrored money rules share their cases in `shared/rule-cases/` (run by both `SharedRuleCasesTest` and `shared-cases.test.mjs`); the database tests load every migration by themselves; `NewPurchaseScreen.kt` and `design/Components.kt` were split; `ui/common/Components.kt` became `LoadStates.kt`; failed Android CI runs list their errors as `file:line` annotations (`scripts/ci-report.mjs`).

## Releases

| Version | What changed |
|---|---|
| 0.9.0 (current, versionCode 28) | Every pull request in the section above: edit and delete a sale (migrations 7 and 8), receipt straight to the customer's WhatsApp, incremental sync (migration 9), design round 3 with bottom-sheet pickers, year view in Relatórios, total paid on the customer screen, the sale being typed survives Android closing the app, crash reports with Sentry without personal data. First release sent to Google Play by `release.yml`. versionCode 27 was uploaded by hand on 2026-12-07 with the same changes under the 0.8.3 name, to turn on Play App Signing. |
| 0.8.3 (versionCode 27) | Extra payment split equally over future installments (migration 6 + `PaymentAllocator` mirror, owner's decision of 2026-12-01); grouped payment descriptions ("dividido entre as parcelas 3 a 5"); updated payment explainer. 51 unit tests then. |
| 0.8.2 | Screens kept when the app returns from the background (`SessionStatus.Initializing` ignored after the first answer); `ConfirmDialog`; payment rows say what was paid; paid-off celebration. |
| 0.8.1 | Picker X button, compact calendar, partial installments show what is left, accessibility roles, contrast, colour tokens, SalesSnapshot tests (37 unit tests). |
| 0.8.0 | Performance (in-memory cache, off-main-thread loading, smaller APK) and i18n (pt-BR + en). |
| 0.7.4 | Consistent add buttons, dialog buttons and save states; "A receber" in Relatórios. |
| 0.7.3 | Change or create the password in Ajustes. |
| 0.7.1 – 0.7.2 | Google sign-in, Google first on the login screen, clear setup errors. |
| 0.7.0 | Self-service sign-up, password reset by code, shop setup, account deletion, applicationId `app.tat`. |
| 0.2.x – 0.6.x | Core app, TAT brand, "TAT 2.0" redesign, offline copy, receipts, reports, receivables. |
