# Product and screens

Read this when a task touches a screen, a user-facing text, or what a feature does. Rules behind the numbers are in [business-rules.md](business-rules.md); colours and components in [design-system.md](design-system.md).

## Who it is for

- The person using the app is the **seller**, mostly women selling to friends and neighbours on credit. Her **customers** never use the app.
- Brand line on the login screen: "Você cuida das clientes. O TAT cuida do negócio."
- First users: a small group of sellers known to the owner, through a Play Store closed test.
- It is **sale on credit, not a loan**: no interest, no money lent. Store texts and Play Console answers must make that clear, because Google is strict with lending apps.
- Business model (planned, phase 3): monthly subscription through Google Play Billing, with a free tier (for example, up to 10 customers). Price and limits are not decided yet.
- Phase 2 (discussed, not approved): a WhatsApp bot that registers a sale from a message. The database already has its tables ([database.md](database.md)).

## Language and money

UI in pt-BR by default, plus English (follows the phone's language). Money is always BRL (`R$ 1.234,56`) through `Money.format()`.

## Screens

| Screen | What it does |
|---|---|
| **Entrar / Criar conta** (`ui/login`) | Email and password, or **Continuar com Google** (Credential Manager, no browser). Google is at the top, above the "ou entre com e-mail" divider. A Google sign-in error shows in a red box right under the Google button; other errors stay under the form. Sign-up confirms the email with a **6-digit code**; password reset also uses a code. Codes, not links. |
| **Primeiro acesso** (`ui/settings/ShopSetupScreen`) | A new account names its shop (WhatsApp optional) before anything else. Focusing the WhatsApp field scrolls Começar above the keyboard, and the keyboard's OK submits. |
| **Início / Dashboard** (`ui/dashboard`) | Violet hero card with the total to receive, a bar split into overdue, next 7 days and later, and overdue and upcoming installments. Opens "A receber". |
| **Clientes** (`ui/customers/CustomerListScreen`) | List with the amount owed (overdue in red). Search by name or number, sort by name or amount, pull to refresh, "overdue only" filter. |
| **Cliente** (`CustomerDetailScreen`) | Total owed, with "Já pagou X de Y em compras" under it (everything she paid, cash sales and partial payments included, over everything she bought; canceled sales left out; hidden when she bought nothing), status (up to date or late), next due date. Buttons: Registrar pagamento, Cobrar (WhatsApp reminder, disabled when she owes nothing), Nova compra. Tabs: Parcelas, Compras, Pagos. |
| **Novo/Editar cliente** (`CustomerFormScreen`) | Name and WhatsApp are required; the number must be unique. Removing a customer hides her and keeps her history. |
| **Nova venda** (`ui/purchases/NewPurchaseScreen`) | Customer picker and product picker (panels that slide up from the bottom, `PickerSheet`, with an X at the top right; search ignores case and accents; customer and product can be created inline), quantities, date, cash or 2 to 24 installments, first due date, installment preview. Save stays disabled with a hint until nothing is missing. Leaving with anything typed asks "Descartar esta venda?" (Descartar / Continuar editando). |
| **Compra** (`PurchaseDetailScreen`) | Violet card with one bar per installment, items, installments (a partly paid one shows what is left plus "Pago X de Y"), Comprovante, Outro valor, the payments for this purchase, Editar compra, Cancelar compra and Apagar venda. |
| **Editar compra** (`NewPurchaseScreen` with `NewPurchaseRoute(purchaseId = …)`) | The new-sale screen filled with the purchase. Without payments everything can change; with payments only the date and the note. |
| **Pagamento** (`ui/payments/PaymentSheet`) | Bottom sheet: amount (suggested or other), date, note, and an explainer of the split rule (`pay_explainer`). Snackbar "Pagamento registrado · Desfazer". When a payment pays a purchase off, a celebration plays (below). |
| **Comprovante** (`ui/receipt`) | Receipt image. "Enviar para <nome>" opens the customer's own chat with the image attached (WhatsApp Business first, then WhatsApp; without either, the share sheet). "Outro app" shares with any app and "Salvar imagem" saves to the gallery. |
| **A receber** (`ui/receivables`) | What is owed per month, overdue items, and the next ones. From the dashboard and from Relatórios. |
| **Relatórios** (`ui/reports`) | A **Mês / Ano** switch at the top (`SegmentedChoice`), then the month or year with arrows (never past the current one). **Mês**: amount sold, a 6-month chart, received, average ticket, payment split, top products and customers, and an "A receber" row. **Ano**: the same figures for the whole year, a 12-bar chart (one letter per month, TalkBack reads the full name, best month in gold), the change against the year before ("23% a mais que no mesmo período de 2025": a year still running is compared up to the same date), and tiles for the best month and the average per month (from the first month with a sale up to the current month). Tapping a bar or the best-month tile opens that month. Rules: `Reports.yearReport` and `Reports.yearSummary`. |
| **Produtos** (`ui/products`) | Name and price. "Apagar produto" (red, in the edit dialog, asks first) deletes a product no sale has. For a product in any sale (cancelled ones and sales still waiting to be sent too) the button is off and grey, with "Não dá para apagar: este produto já aparece em vendas. Desligue "Ativo"…" under it; it can only be turned off ([ADR 0016](../../docs/adr/0016-delete-unsold-products.md)). A new price does not change past sales. Dialog state lives in the ViewModel. Above 8 products a search box appears (ignores case and accents). The dialog has the X at the top right and the whole "Produto ativo" row toggles. |
| **Ajustes** (`ui/settings`) | Four cards: **Sua loja** (shop name and WhatsApp, on the server), **Lembretes** (daily charge reminder on/off and its hour, 9 h by default: one notification a day with how many customers are due today and how many are late and the amounts, no names; only when there is someone to charge; asks for the notification permission on Android 13+), **Conta** (Trocar senha / Criar senha, Google-only accounts can create one; sign out; delete account) and **Sobre** (logo, brand line, version). |
| **Produtos** (`ui/products`) | Name and price. "Apagar produto" (red, in the edit dialog, asks first) deletes a product no sale has; a product in any sale is only turned off ("Ativo"), and the message says so ([ADR 0016](../../docs/adr/0016-delete-unsold-products.md)). A new price does not change past sales. Dialog state lives in the ViewModel. Above 8 products a search box appears (ignores case and accents). The dialog has the X at the top right and the whole "Produto ativo" row toggles. |
| **Avisos** (`ui/notices`) | Opened from the bell next to Ajustes on Início (an orange dot while a reminder is unread) or by tapping the reminder notification. Lists the daily reminders this phone received, newest first: "Hoje", "Ontem" or the date, and what it said (counts and amounts, no names); the unread ones have a "Novo" tag. Opening it marks them all read, which also clears the notification and the dot on the app icon. A tap on a row opens A receber. Kept on the phone only, the last 30; empty, it points to the reminder in Ajustes. |
| **Ajustes** (`ui/settings`) | Four cards: **Sua loja** (shop name and WhatsApp, on the server), **Lembretes** (daily charge reminder on/off and its hour, 9 h by default: one notification a day with how many customers are due today and how many are late and the amounts, no names; only when there is someone to charge; asks for the notification permission on Android 13+; a "Notificações do TAT no celular" link opens the phone's notification settings for TAT, the way back after a refusal and where she can turn them off), **Conta** (Trocar senha / Criar senha, Google-only accounts can create one; sign out; delete account) and **Sobre** (logo, brand line, version). |
| **Sem internet** (`AppChrome.kt`, `PendingWriteDialogState.kt`) | The saved copy stays on screen with a red banner. New sales and payments are saved on the phone and show at once; a yellow line counts them ("2 registros aguardando internet para serem enviados.") until they are sent, by themselves, when the connection returns, even with the app closed. If the server refuses one (for example a payment already recorded on another phone), a red line "Um registro não foi aceito. Toque para ver." opens a dialog with what it was, why, and Descartar. A sale still waiting can be deleted but not edited or canceled. Sair asks first when anything is waiting, since signing out erases it. |
| **Atualização disponível** (`core/updates`, [ADR 0017](../../docs/adr/0017-in-app-updates.md)) | When Google Play has a newer TAT, a violet line at the top of the main screens says "Tem uma versão nova do TAT." with **Agora não** and **Atualizar**. Atualizar opens Play's confirmation, then the download runs while she keeps working ("Baixando a versão nova… 42%"); when it ends, "A versão nova está pronta." with **Reiniciar** installs it and opens TAT again. Agora não hides it until TAT is opened again. Only for installs from Play: the test APK and demo builds never show it. |
| **Demo mode** | Without Supabase settings the app runs on in-memory sample data, with no login and a banner. UI tests and CI builds use it. |

The add button sits in the same place on every main screen (bottom right, a pill-shaped FAB with a plus icon and its label): Dashboard "Nova venda", Clientes "Novo cliente", Produtos "Novo produto".

Form fields clear their error ("Número inválido" and so on) as soon as the value becomes valid, without another tap on Save.

## Paid-off celebration

When a payment pays a purchase off: the check pops in, confetti falls, the phone gives a haptic confirmation, and the card reads "Compra quitada! Ana terminou de pagar R$ 82,50." It closes after about 3 seconds or on a tap. Code: `ui/payments/PaidOffCelebration.kt`, `SalesSnapshot.purchasesSettledBy()`.

## Payment row texts

A payment row says what the payment paid: "Pagou parcela 2 e R$ 7,50 da parcela 3", "parcelas 1 e 2" for several whole ones, and "Pagou parcela 2 e R$ 15,00 dividido entre as parcelas 3 a 5" for a split. Code: `Payment.coverage()` in `domain/Models.kt`, `ui/payments/PaymentCoverageText.kt` (`joinNumbers`).
