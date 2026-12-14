# Design system

Read this when a task touches colours, typography, components, dialogs or accessibility. Brand sources (SVGs, font licences) are in `design/`.

## Brand colours

| Role | Colour |
|---|---|
| Main | violet `#6A3CF5` |
| Accent | orange `#FF7A2F` |
| Ink and dark buttons | deep navy `#15112B` |
| Background | neutral light-grey canvas (`#F5F5F5`, no lilac tint) with white cards |

The app is always light, regardless of the phone's dark mode.

**Launcher icon** (`app/src/main/res`, adaptive): the TAT symbol (light violet `#8B6BFF` and orange, no wordmark) on deep navy `#15112B`, at 42% scale so it sits well inside the safe zone; a one-colour copy for Android 13+ themed icons. The Play Store icon is a separate image uploaded in the Play Console.

## Sizes (compact scale, 2026-12)

The owner found the app too big next to apps like PicPay, so the tokens follow a compact scale. Keep new screens on it instead of adding inline sizes:

- Text: screen title 21sp, page title 15sp, section title 14sp, hero amount 26sp, body 14sp, captions 12sp; `headlineSmall` (KPI values) 18sp, `titleLarge` 16sp.
- Corners (smaller since 2026-12-11, the owner asked for every corner in the app to follow them): cards and tiles 12dp, hero card 16dp, buttons and fields 10dp (buttons are no longer pills), small controls inside a card (filter pills, date chip, hero action) 8dp (`ControlShape`), chips 6dp, dialogs, sheets and bottom bars 16dp. Only progress bars, status pills and the navigation bar stay fully round. Use the shapes in `ui/design/Shapes.kt`, not a new `RoundedCornerShape`.
- Buttons are 48dp tall (the touch minimum); icon buttons (`IconActionButton`: bell, settings, back) draw a 40dp white rounded square with a hairline border inside a 48dp touch area; avatars 36dp; `IconBadge` 48dp.
- Hero card padding 16dp; screen header padding 8–14dp; the floating navigation bar is a 60dp navy pill with icons only (no labels on screen, TalkBack reads each name) and a violet + in the middle that opens Nova venda.

## Tokens only

Use `AppTheme.colors.*` and `AppTheme.type.*` (defined in `ui/theme/Theme.kt`). Never write `Color(0x…)` or `Color.White` in a screen. Notable tokens:

- `inverseCard` (violet), `onInverseCard`, `onInverseMuted`, `onInverseTrack`
- `darkCard` (navy `#15112B`, the same as the launcher icon background) and `onDarkCardMuted` (soft lavender for labels and captions on it)
- `danger*`, `success*`, `warning*`, `info*`
- `muted`, `faint`, `track`

Inline `fontSize` or `copy(...)` on text styles in screens is technical debt to remove (quality review item 7). Tokens added on 2026-12-04 for it: `message` (error or notice under a field), `periodTitle` (the month in Relatórios, rank numbers), `legend` and `legendAmount` (chart legends and bar labels), `amountStrong` (an amount that leads a row). Relatórios, A receber, Ajustes and the form errors use them; other screens still have inline styles.

## Components (`ui/design/`)

- `HeroCard`: the card that leads a screen (label, big amount, caption, optional action pill and content). `style = HeroStyle.VIOLET` (default) is violet with the white arcs faint in the corner (A receber); `HeroStyle.NAVY` is the "Resumo do dia" look: navy, with the TAT arcs in violet and orange, large and translucent, cut by the top-right corner (`BrandColorWatermark`, drawable `tat_symbol_arcs`). NAVY is used by "Total a receber" on Início and on A receber, and by "Vendidos no mês" / "Vendidos no ano" on Relatórios. On Início it also shows the bar split into Em atraso / Em 7 dias / Depois with the amount under each. Content inside a hero card uses the `onInverse*` colours, which read on both.
- Pill buttons: `PrimaryButton` (violet; `dark` = navy; `danger` = red) and `SecondaryButton` (white), both with 10dp corners despite the name.
- **Button loading and done states** (`PrimaryButton(loading, doneText, celebrate)`, after a reference video the owner sent on 2026-12-14): while `loading` the label fades out and the button narrows, centred and without moving anything around it, to a short pill with three hopping dots (`LoadingDots`), taps ignored and TalkBack reading "Aguarde"; it keeps its colour, only a button that cannot be used turns grey. `doneText` widens it again with a check and that text; `celebrate` adds a burst of confetti out of the button with a haptic buzz (`ButtonStates.kt`). The screen holds the done state for `BUTTON_DONE_HOLD_MILLIS` (1.2 s) before moving on. Every save or send button uses `loading` instead of swapping its text for "Salvando…"; confetti only where it celebrates something: **Registrar pagamento** ("Pagamento registrado", then the sheet closes and, if the payment paid a purchase off, the paid-off celebration) and **Salvar venda** for a new sale ("Venda salva"; editing a sale just closes). `ConfirmDialog`'s button uses `loading` while busy, and `DialogConfirmButton(busy)` shows the dots too.
- `Panel` cards, `ListRow`, `StatusPill`, `PillTabs` and `SegmentedChoice` (accessible as Tab and RadioButton), `AddButton` for the FAB (Clientes and Catálogo; Início has the + in the navigation bar instead) (a plain FAB with an icon and text row, because Material's extended FAB left the label out of the accessibility tree).
- **Confirmations** ("are you sure?") use `ConfirmDialog`: icon in a tinted circle, centred title and text, full-width pill buttons with the action on top. Never Material `AlertDialog` for them. Used for: removing a payment, cancelling or deleting a sale, discarding a sale being typed, removing a customer, deleting the account.
- **Form and picker dialogs** use `DialogTitle(text, onClose)` (X at the top right), `DialogConfirmButton` (violet; `busy` shows a spinner; `danger` makes it red) and `DialogDismissButton` (grey).
- Any save button shows its loading state (`loading = …`) and a disabled state.
- Dates: `DateChip` + compact `CalendarDialog` (`ui/common/DateField`).
- `IconBadge(icon, tone)`: an icon in a tinted circle. Used by `ConfirmDialog`, the "could not load" screen (`ErrorBox`: badge, title, message, Tentar de novo; the title and icon follow the `ErrorKind`: "Sem internet" with `WifiOff`, "Isso não está mais aqui" without a retry button, or "Não deu para carregar"), empty states (`EmptyBox(message, icon = …)`) and the empty month in Relatórios.
- `RefreshFailedBar`: a warning-coloured bar over data that could not be updated ("Não deu para atualizar", the reason); the whole bar is the Tentar de novo button. Drawn by `LoadStateContent`.
- `ErrorText(message)`: the only way to show a failed action's message (message style, `dangerText`, read by TalkBack as it appears). Rules for all these states: [ADR 0015](../../docs/adr/0015-screen-states.md).
- `PickerSheet(title, onDismiss, dismissible, footer) { … }`: a bottom sheet that opens fully, with a bold title and the X in a grey rounded square, and buttons on the right (or across, when they take a weight: Cancelar + navy Salvar); used by the customer and item pickers in Nova venda and by Novo item / Editar item in Catálogo. `dismissible = false` while saving.
- `MenuRow`: a settings row (icon in an `IconTile`, label, optional line under it, optional arrow; `Tone.DANGER` red, `Tone.NEUTRAL` grey).
- `FormField(label, …, optionalNote, prefix, hint, error, minLines)`: a text field with its label above it in dark text ("Nome", "Preço" with the "R$" prefix, "WhatsApp do negócio (opcional)"), a grey hint or a red error under it, multi-line for notes; the look of every form since the owner's 2026-12-11 design (customer form, pickers, Editar item, Registrar pagamento, Ajustes, first access, login). Fields that need another Material field (the login's `TextFieldState` fields, the big amount in Registrar pagamento) use `FieldLabel` above and `Modifier.labelledField(label)` on the field. The label is part of the field's node (text and description), so TalkBack and UI tests find the field by it, as with Material's floating label; no form uses floating labels any more.
- `GroupLabel`: the small grey capitals over a group of cards ("ITENS", "PAGAMENTO", "SEU NEGÓCIO"); a heading for TalkBack.
- `IconTile`: an icon in a 36dp grey rounded square, at the start of `MenuRow` and of the reminder row in Ajustes.
- `switchColors()`: every `Switch` is navy when on and grey when off.
- `Stepper` and `DateChip` are white with a hairline border and dark symbols ("Hoje, 09/12" with `sayToday`). Form saves in sheets and Ajustes, and "Salvar venda", are navy (`PrimaryButton(dark = true)`), as in the owner's design.
- `SearchField`: the search box (10dp corners) with an X to clear (Clientes, Produtos); matching through `matchesSearch` (`ui/common/TextSearch.kt`, ignores case and accents).

## Component catalog and screenshots ([ADR 0023](../../docs/adr/0023-component-catalog.md))

Every component has a `@Preview` in `core/designsystem/src/main/java/br/vendas/app/ui/design/catalog/`, one file per category (`CatalogGroup`: Fundamentos, Botões, Cartões, Listas e avisos, Escolhas e campos, Gráficos, Diálogos, Estrutura da tela). Each category has its states side by side (enabled, disabled, busy, each `Tone`, `HeroStyle`, `TileStyle`) and a second preview at 200% text (`LARGE_FONT`). Previews draw through `Specimen(fontScale)` (the TAT theme on the canvas) and are public, because Showkase calls them from the catalog app. Dialogs are previewed without their window (`ConfirmDialogCard`). `PickerSheet` has no preview (a bottom sheet needs a window).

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
- Tappable list rows (`ListRow`) are at least 48dp tall; icon buttons (40dp rounded square) and the − / + stepper buttons have 48dp touch areas.
- The stepper's buttons are named for TalkBack ("Mais parcelas", "Aumentar quantidade"), not read as "plus".
- `BarChart` with `onBarClick` is one touch target (the tap opens the bar under the finger) with one TalkBack custom action per bar ("Abrir janeiro"), because twelve bars are narrower than 48dp each.
- `faint` (3.4:1 on white) is only for disabled content and decorative icons, never for text.
- Checked by machine: every UI test calls `enableAccessibilityChecks()` (`androidx.compose.ui:ui-test-junit4-accessibility`, Google's Accessibility Test Framework), so a missing label, a small touch target or low contrast on any screen a test touches fails CI. Since PR #80 they go through `enableTatAccessibilityChecks()` (`app/src/androidTest/.../AccessibilityChecks.kt`), which ignores only one false alarm: touch-target results for nodes inside a scrolling list. Compose reports only the part of a node that nothing covers, so a row under the floating navigation bar or snackbar is measured by its uncovered slice; list rows are 48dp by component (`ListRow`), so keep them that way.
- Not yet tested with TalkBack or large fonts (200%) on a phone.
