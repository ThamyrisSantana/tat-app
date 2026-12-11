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
- Corners: cards and tiles 16dp, hero card 20dp, fields 12dp, chips 8dp; buttons stay pills.
- Buttons are 48dp tall (the touch minimum); round icon buttons draw a 40dp circle inside a 48dp touch area; avatars 36dp; `IconBadge` 48dp.
- Hero card padding 16dp; screen header padding 8–14dp; the floating navigation bar is 60dp tall.

## Tokens only

Use `AppTheme.colors.*` and `AppTheme.type.*` (defined in `ui/theme/Theme.kt`). Never write `Color(0x…)` or `Color.White` in a screen. Notable tokens:

- `inverseCard` (violet), `onInverseCard`, `onInverseMuted`, `onInverseTrack`
- `darkCard` (navy `#15112B`, the same as the launcher icon background) and `onDarkCardMuted` (soft lavender for labels and captions on it)
- `danger*`, `success*`, `warning*`, `info*`
- `muted`, `faint`, `track`

Inline `fontSize` or `copy(...)` on text styles in screens is technical debt to remove (quality review item 7). Tokens added on 2026-12-04 for it: `message` (error or notice under a field), `periodTitle` (the month in Relatórios, rank numbers), `legend` and `legendAmount` (chart legends and bar labels), `amountStrong` (an amount that leads a row). Relatórios, A receber, Ajustes and the form errors use them; other screens still have inline styles.

## Components (`ui/design/`)

- `HeroCard`: the card that leads a screen (label, big amount, caption, optional action pill and content). `style = HeroStyle.VIOLET` (default) is violet with the white arcs faint in the corner (A receber); `HeroStyle.NAVY` is the "Resumo do dia" look: navy, with the TAT arcs in violet and orange, large and translucent, cut by the top-right corner (`BrandColorWatermark`, drawable `tat_symbol_arcs`). NAVY is used by "Total a receber" on Início and "Vendidos no mês" / "Vendidos no ano" on Relatórios. Content inside a hero card uses the `onInverse*` colours, which read on both.
- Pill buttons: `PrimaryButton` (violet; `dark` = navy; `danger` = red) and `SecondaryButton` (white).
- `Panel` cards, `ListRow`, `StatusPill`, `PillTabs` and `SegmentedChoice` (accessible as Tab and RadioButton), `AddButton` for the FAB (a plain FAB with an icon and text row, because Material's extended FAB left the label out of the accessibility tree).
- **Confirmations** ("are you sure?") use `ConfirmDialog`: icon in a tinted circle, centred title and text, full-width pill buttons with the action on top. Never Material `AlertDialog` for them. Used for: removing a payment, cancelling or deleting a sale, discarding a sale being typed, removing a customer, deleting the account.
- **Form and picker dialogs** use `DialogTitle(text, onClose)` (X at the top right), `DialogConfirmButton` (violet; `busy` shows a spinner; `danger` makes it red) and `DialogDismissButton` (grey).
- Any save button shows loading and disabled states.
- Dates: `DateChip` + compact `CalendarDialog` (`ui/common/DateField`).
- `IconBadge(icon, tone)`: an icon in a tinted circle. Used by `ConfirmDialog`, the "could not load" screen (`ErrorBox`: badge, title, message, Tentar de novo; the title and icon follow the `ErrorKind`: "Sem internet" with `WifiOff`, "Isso não está mais aqui" without a retry button, or "Não deu para carregar"), empty states (`EmptyBox(message, icon = …)`) and the empty month in Relatórios.
- `RefreshFailedBar`: a warning-coloured bar over data that could not be updated ("Não deu para atualizar", the reason); the whole bar is the Tentar de novo button. Drawn by `LoadStateContent`.
- `ErrorText(message)`: the only way to show a failed action's message (message style, `dangerText`, read by TalkBack as it appears). Rules for all these states: [ADR 0015](../../docs/adr/0015-screen-states.md).
- `PickerSheet(title, onDismiss, footer) { … }`: a bottom sheet that opens fully, with the X title and buttons on the right; used by the customer and product pickers in Nova venda.
- `MenuRow`: a settings row (icon, label, optional line under it, optional arrow; `Tone.DANGER` red, `Tone.NEUTRAL` grey).
- `SearchField`: the pill search box with an X to clear (Clientes, Produtos); matching through `matchesSearch` (`ui/common/TextSearch.kt`, ignores case and accents).

## Accessibility

- Every clickable has a `role`; selections use `selectable`.
- Touch targets at least 48dp.
- Text contrast meets WCAG AA.
- Headings use `semantics { heading() }`.
- Icon buttons have `contentDescription`.
- Tappable list rows (`ListRow`) are at least 48dp tall; round icon buttons (40dp circle) and the − / + stepper buttons have 48dp touch areas.
- The stepper's buttons are named for TalkBack ("Mais parcelas", "Aumentar quantidade"), not read as "plus".
- `BarChart` with `onBarClick` is one touch target (the tap opens the bar under the finger) with one TalkBack custom action per bar ("Abrir janeiro"), because twelve bars are narrower than 48dp each.
- `faint` (3.4:1 on white) is only for disabled content and decorative icons, never for text.
- Checked by machine: every UI test calls `enableAccessibilityChecks()` (`androidx.compose.ui:ui-test-junit4-accessibility`, Google's Accessibility Test Framework), so a missing label, a small touch target or low contrast on any screen a test touches fails CI. Since PR #80 they go through `enableTatAccessibilityChecks()` (`app/src/androidTest/.../AccessibilityChecks.kt`), which ignores only one false alarm: touch-target results for nodes inside a scrolling list. Compose reports only the part of a node that nothing covers, so a row under the floating navigation bar or snackbar is measured by its uncovered slice; list rows are 48dp by component (`ListRow`), so keep them that way.
- Not yet tested with TalkBack or large fonts (200%) on a phone.
