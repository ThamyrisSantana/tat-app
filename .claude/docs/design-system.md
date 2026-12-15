# Design system

Read this when a task touches colours, typography, components, dialogs or accessibility. Brand sources (SVGs, font licences) are in `design/`.

## Brand colours

| Role | Colour |
|---|---|
| Main | violet `#6A3CF5` |
| Accent | orange `#FF7A2F` |
| Ink and dark buttons | deep navy `#15112B` |
| Background | lilac-grey canvas with white cards |

The app is always light, regardless of the phone's dark mode.

**Launcher icon** (`app/src/main/res`, adaptive): the TAT symbol (light violet `#8B6BFF` and orange, no wordmark) on deep navy `#15112B`, at 42% scale so it sits well inside the safe zone; a one-colour copy for Android 13+ themed icons. The Play Store icon is a separate image uploaded in the Play Console.

## Tokens only

Use `AppTheme.colors.*` and `AppTheme.type.*` (defined in `ui/theme/Theme.kt`). Never write `Color(0x…)` or `Color.White` in a screen. Notable tokens:

- `inverseCard` (violet), `onInverseCard`, `onInverseMuted`, `onInverseTrack`
- `darkCard` (navy `#15112B`, the same as the launcher icon background) and `onDarkCardMuted` (soft lavender for labels and captions on it)
- `danger*`, `success*`, `warning*`, `info*`
- `muted`, `faint`, `track`

Inline `fontSize` or `copy(...)` on text styles in screens is technical debt to remove (quality review item 7). Tokens added on 2026-12-04 for it: `message` (error or notice under a field), `periodTitle` (the month in Relatórios, rank numbers), `legend` and `legendAmount` (chart legends and bar labels), `amountStrong` (an amount that leads a row). Relatórios, A receber, Ajustes and the form errors use them; other screens still have inline styles.

## Components (`ui/design/`)

- `HeroCard`: the card that leads a screen (label, big amount, caption, optional action pill and content). `style = HeroStyle.VIOLET` (default) is violet with the white arcs faint in the corner (A receber); `HeroStyle.NAVY` is the "Resumo do dia" look: navy, with the TAT arcs in violet and orange, large and translucent, cut by the top-right corner (`BrandColorWatermark`, drawable `tat_symbol_arcs`). NAVY is used by "Vendidos no mês" / "Vendidos no ano" on Relatórios. `HeroStyle.NAVY_CIRCLES` (Início's "Total a receber") is the same navy with a translucent orange circle and a large violet one cut by the right edge; `HeroStat` is its small translucent tile (coloured dot and label, amount, caption), three side by side in a row of `IntrinsicSize.Min`. Content inside a hero card uses the `onInverse*` colours, which read on both.
- Pill buttons: `PrimaryButton` (violet; `dark` = navy; `danger` = red) and `SecondaryButton` (white).
- **Button loading and done states** (`PrimaryButton(loading, doneText, celebrate)`, after a reference video the owner sent on 2026-12-14): while `loading` the label fades out and the button narrows, centred and without moving anything around it, to a short pill with three hopping dots (`LoadingDots`), taps ignored and TalkBack reading "Aguarde"; it keeps its colour, only a button that cannot be used turns grey. `doneText` widens it again with a check and that text; `celebrate` adds a burst of confetti out of the button with a haptic buzz (`ButtonStates.kt`). The screen holds the done state for `BUTTON_DONE_HOLD_MILLIS` (1.2 s) before moving on. Every save or send button uses `loading` instead of swapping its text for "Salvando…"; confetti only where it celebrates something: **Registrar pagamento** ("Pagamento registrado", then the sheet closes and, if the payment paid a purchase off, the paid-off celebration) and **Salvar venda** for a new sale ("Venda salva"; editing a sale just closes). `ConfirmDialog`'s button and `SheetActions(busy)` use `loading` while busy.
- `ScreenHeader(count = …)`: a short number in a grey pill beside a top-level title (Clientes). `StatusPill(dot = true)` (and `AmountWithPill(dot = true)`) puts a small dot of the chip's colour before the text, for the "Em dia" / "R$ X atrasado" chips of the Clientes list. `OverdueStrip(customerCount, total, onClick)`: the light red strip over the Clientes list (clock in a white circle, "N clientes com atraso", "R$ X vencidos", arrow), the whole strip a button.
- `Panel` cards, `ListRow` (optional `tag` on a line of its own under the row, lined up with the title), `StatusPill` (optional icon; amber with `PersonRemoved` is `RemovedCustomerTag` in `core/ui`, the one mark for a removed customer who still owes), `NoteBox` (optional bold `title`), `PillTabs` and `SegmentedChoice` (accessible as Tab and RadioButton), `HeaderAddButton` for the add action of Clientes and Catálogo, passed in `ScreenHeader`'s actions (deep navy `navBar` colour, `HeaderButtonShape` pill, 40dp tall with a 48dp touch area, short label on screen and the full one as its content description; Início has the + in the navigation bar instead).
- Navigation bar (`NavBar` in `AppChrome.kt`): a floating 60dp navy pill with icons only (no labels on screen, TalkBack reads each name) and a violet + in the middle that opens Nova venda. The owner kept this from 0.13.2 and asked to undo the rest of that version's look (2026-12-14).
- **Every modal is a panel from the bottom** (`AppSheet(title, onDismiss, dismissible, leading, footer) { … }` in `Sheets.kt`), after the owner's reference of 2026-12-14; never a centred dialog or Material `AlertDialog`. White, 28dp top corners, the drag handle, the bold title (22sp Sora) with the X in a grey 14dp rounded square on the right, the content, then `SheetActions`: the way out outlined on the left ("Cancelar", "Voltar") and the action twice as wide on the right, deep navy like the navigation bar (`danger` red), both with 14dp corners (`SheetButtonShape`); from 130% text they stack, the action on top. It opens fully, scrolls when taller than the screen and stays above the keyboard. `dismissible = false` while saving hides the X and ignores swipe, back and taps outside. Used by the catalog item form, Trocar/Criar senha, the customer and product pickers of Nova venda, "Qual compra cobrar?", the calendar and every confirmation. The payment sheet (`PaymentSheet`) keeps its own layout: `SheetTitle` with the customer's `Avatar` and the round X, the list scrolls and the date, note and navy button stay fixed at the bottom.
- Fields in sheets and forms use `FormField(label, value, …, prefix, hint, error, labelNote, minLines, leading)`: the label above the field (with a grey `labelNote` after it, "(opcional)"), a grey prefix inside ("R$"), a grey hint under it, `minLines` above 1 for a multi-line field, and `leading` for a box left of the field (the "+55" of Novo/Editar cliente). TalkBack and the UI tests find the field by its label.
- Switches use `switchColors()`: navy when on. The catalog item's "Disponível para venda" is a light grey row that toggles as a whole; "Não dá para apagar" sits in a dashed box.
- **Confirmations** ("are you sure?") use `ConfirmDialog`: an `AppSheet` with the icon in a tinted circle beside the title, the text, and `SheetActions`. Used for: removing a payment, cancelling or deleting a sale, discarding a sale being typed, removing a customer, deleting the account, unsent records. With `messageBesideIcon` (the owner's "Descartar esta venda?" design, 2026-12-15) the text sits under the title, both beside a 48dp icon, there is no X (back, swiping down and tapping outside still close it), an optional `summary` goes below (`ConfirmSummary`: initials, a bold line, a grey line and the amount in a grey strip) and the two buttons share the width (`SheetActions(evenSplit)`); only the Nova venda discard uses it, with who buys, how many items, how they pay and the total.
- Any save button shows its loading state (`loading = …`, or `busy` on `SheetActions`) and a disabled state.
- Dates: `DateChip` + the calendar panel (`ui/common/DateField`), after the owner's design of 2026-12-15 (no Material `DatePicker`): an `AppSheet` titled with the chip's name ("Data da venda", "1º vencimento", "Data do pagamento") with the chosen date under it (`subtitle`, "Terça, 15 de dezembro de 2026", `formatWithWeekday`) and the X in a grey **circle** (`roundClose`); "Hoje" / "Ontem" shortcuts (`PillTabs`); `MonthCalendar` (design system) on a grey 24dp card: the month between round white arrows, grey weekday initials starting on the language's first day, the chosen day in a violet circle, today circled in violet, swipe sideways to turn the month, tap the month name for a year grid (1900 to 2100, as Material's picker had); then Cancelar and the navy "Usar hoje, 15/12" / "Usar ontem, 14/12" / "Usar 10/12", both pills (`SheetActions(pill = true)`). The date only changes on that button.
- `IconBadge(icon, tone)`: an icon in a tinted circle. Used by `ConfirmDialog`, the "could not load" screen (`ErrorBox`: badge, title, message, Tentar de novo; the title and icon follow the `ErrorKind`: "Sem internet" with `WifiOff`, "Isso não está mais aqui" without a retry button, or "Não deu para carregar"), empty states (`EmptyBox(message, icon = …)`) and the empty month in Relatórios.
- `RefreshFailedBar`: a warning-coloured bar over data that could not be updated ("Não deu para atualizar", the reason); the whole bar is the Tentar de novo button. Drawn by `LoadStateContent`.
- `ErrorText(message)`: the only way to show a failed action's message (message style, `dangerText`, read by TalkBack as it appears). Rules for all these states: [ADR 0015](../../docs/adr/0015-screen-states.md).
- `MenuRow`: a settings row (icon in an `IconTile`, label, optional line under it, optional arrow; `Tone.DANGER` red, `Tone.NEUTRAL` grey). `IconTile(icon, tone)` is that icon in a 36dp grey rounded square (`ChipShape`); `MenuRowTextStart` lines up text under a row with its label.
- `GroupTitle(text)`: the grey upper-case label (a heading for TalkBack) over a group of cards or fields, in Nova venda ("ITENS") and Ajustes ("SEU NEGÓCIO", "LEMBRETES", "CONTA", "SOBRE").
- `Toast(message, onClose)`: the message at the top of the screen ("Venda de R$ 60,00 registrada.", "Pagamento de R$ 50,00 registrado."), drawn by `VendasApp`'s `SnackbarHost` (aligned to the top, under the status banners) through `Toast(data)`. Navy bar at 90% opacity (`TOAST_ALPHA`) with white text and an X ("Fechar", 48dp touch area) that puts it away at once; no action button. 24dp corners (`ToastShape`), almost a pill on one line, and a soft shadow. At the top since 2026-12-14: at the bottom it covered the buttons' loading state and the payment confetti. `TOAST_TAG` lets UI tests find its X. Not Material's `Snackbar`, whose dismiss icon and label are not the app's.
- `SearchField`: the pill search box with an X to clear (Clientes, Produtos); `filled = true` makes it light grey with no border for use inside a sheet (the Nova venda pickers), and `shape` changes the corners (the item picker uses `FieldShape`); matching through `matchesSearch` (`ui/common/TextSearch.kt`, ignores case and accents).
- **Nova venda form parts** (after the owner's design of 2026-12-15): grey upper-case group labels over each block (`GroupTitle`, see above: "ITENS", "PAGAMENTO", "COMO FICA"); `Stepper(background = colors.card)` and `DateChip(background = colors.card)` with a `fieldBorder` outline for white controls on a white card; `DateChip(text = …)` shows "Hoje, 09/12" while TalkBack still reads the full date; the save button is navy (`PrimaryButton(dark = true)`) on a flat white bottom bar.

## Component catalog and screenshots ([ADR 0023](../../docs/adr/0023-component-catalog.md))

Every component has a `@Preview` in `core/designsystem/src/main/java/br/vendas/app/ui/design/catalog/`, one file per category (`CatalogGroup`: Fundamentos, Botões, Cartões, Listas e avisos, Escolhas e campos, Gráficos, Diálogos, Estrutura da tela). Each category has its states side by side (enabled, disabled, busy, each `Tone`, `HeroStyle`, `TileStyle`) and a second preview at 200% text (`LARGE_FONT`). Previews draw through `Specimen(fontScale)` (the TAT theme on the canvas) and are public, because Showkase calls them from the catalog app. Sheets are previewed without their window (`SheetCard`, `ConfirmDialogCard`), since a bottom sheet needs one.

The same previews feed three places, as Storybook stories do:

- **Android Studio**'s preview pane (open any file in `catalog/`).
- **The catalog app** (`android/catalog`, Showkase 1.0.5): a separate debug-only app, `app.tat.catalog`, that lists the previews by group with search, and shows each one also with large text, right to left and display scaling. CI builds it on every run (the `catalog` artifact is the APK); on the PC, `./gradlew.bat :catalog:installDebug` with the phone on USB.
- **Screenshot tests** (Roborazzi 1.81.0 on Robolectric 4.18.1, Android 16, Pixel 5 size): one test per preview, generated from the previews by Roborazzi's Gradle plugin, no emulator. CI's "Screenshots" job keeps master's images as the reference and lists the components a pull request changed (see [testing.md](testing.md)).

A new component gets a preview in its category file, with each state it has, in the same PR. The app is always light, so there are no dark-mode previews; Showkase's own dark-mode view of a component is not how the app looks.

## Accessibility

- Every clickable has a `role`; selections use `selectable`.
- Touch targets at least 48dp.
- Text contrast meets WCAG AA.
- Headings use `semantics { heading() }`.
- Icon buttons have `contentDescription`.
- Tappable list rows (`ListRow`) are at least 48dp tall; round icon buttons and the − / + stepper buttons are 48dp.
- The stepper's buttons are named for TalkBack ("Mais parcelas", "Aumentar quantidade"), not read as "plus".
- `BarChart` with `onBarClick` is one touch target (the tap opens the bar under the finger) with one TalkBack custom action per bar ("Abrir janeiro"), because twelve bars are narrower than 48dp each.
- `faint` (3.4:1 on white) is only for disabled content and decorative icons, never for text.
- Checked by machine: every UI test calls `enableAccessibilityChecks()` (`androidx.compose.ui:ui-test-junit4-accessibility`, Google's Accessibility Test Framework), so a missing label, a small touch target or low contrast on any screen a test touches fails CI.
- Not yet tested with TalkBack or large fonts (200%) on a phone.
