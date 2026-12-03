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

## Tokens only

Use `AppTheme.colors.*` and `AppTheme.type.*` (defined in `ui/theme/Theme.kt`). Never write `Color(0x…)` or `Color.White` in a screen. Notable tokens:

- `inverseCard` (violet), `onInverseCard`, `onInverseMuted`, `onInverseTrack`
- `danger*`, `success*`, `warning*`, `info*`
- `muted`, `faint`, `track`

Inline `fontSize` or `copy(...)` on text styles in screens is technical debt to remove (quality review item 7).

## Components (`ui/design/`)

- Pill buttons: `PrimaryButton` (violet; `dark` = navy; `danger` = red) and `SecondaryButton` (white).
- `Panel` cards, `ListRow`, `StatusPill`, `PillTabs` and `SegmentedChoice` (accessible as Tab and RadioButton), `AddButton` for the FAB.
- **Confirmations** ("are you sure?") use `ConfirmDialog`: icon in a tinted circle, centred title and text, full-width pill buttons with the action on top. Never Material `AlertDialog` for them. Used for: removing a payment, cancelling or deleting a sale, discarding a sale being typed, removing a customer, deleting the account.
- **Form and picker dialogs** use `DialogTitle(text, onClose)` (X at the top right), `DialogConfirmButton` (violet; `busy` shows a spinner; `danger` makes it red) and `DialogDismissButton` (grey).
- Any save button shows loading and disabled states.
- Dates: `DateChip` + compact `CalendarDialog` (`ui/common/DateField`).

## Accessibility

- Every clickable has a `role`; selections use `selectable`.
- Touch targets at least 48dp.
- Text contrast meets WCAG AA.
- Headings use `semantics { heading() }`.
- Icon buttons have `contentDescription`.
- Not yet tested with TalkBack or large fonts on a phone.
