---
name: tat-a11y-audit
description: Sweep TAT's Compose screens for accessibility problems (roles, content descriptions, touch targets, headings, contrast, font scaling, TalkBack order) and fix or list them. Use when asked for an accessibility review, before a release, or after adding a screen.
---

# TAT accessibility sweep

Read `.claude/docs/design-system.md` first. The target is WCAG 2.2 AA on Android with TalkBack and large fonts. Report to the owner in pt-BR.

## 1. Scope

The screens and components: `android/feature/*/src/main/java`, `android/core/designsystem` and `android/core/ui` (and `android/app/src/main/java/br/vendas/app/ui/` for the bar and banners), or only the files changed on the branch (`git diff --name-only origin/master...HEAD -- '*.kt'`) when the ask is about one change.

## 2. Automatic checks (grep, then read each hit)

| Problem | Search | Fix |
|---|---|---|
| Clickable without a role | `rg -n "\.clickable\(|combinedClickable\(" ui` and check each call passes `role =` | `Modifier.clickable(role = Role.Button, …)`; a pure dismiss overlay may use `clearAndSetSemantics` instead |
| Selection without `selectable` | radio-like rows using `clickable` | `Modifier.selectable(selected, role = Role.RadioButton)` inside `selectableGroup()` |
| Icon without description | `rg -n "Icon\(" ui` with `contentDescription = null` on a tappable icon | `stringResource(R.string.…)` in both strings files; decorative icons stay `null` |
| Small touch target | `size(` below 48.dp on a clickable, `IconButton` replaced by a plain `Icon` | `Modifier.minimumInteractiveComponentSize()` or 48.dp |
| Missing heading | section titles in `Text` without `semantics { heading() }` | add it |
| Hard-coded colour | `rg -n "Color\(0x|Color\.(White|Black)" ui` outside `theme/` | `AppTheme.colors.*` token (the receipt bitmap is an allowed exception) |
| Fixed text size | `rg -n "fontSize|\.copy\(fontSize" ui` outside `theme/` | `AppTheme.type.*`; never `sp` values that ignore font scale; avoid fixed `height` on text containers |
| Text that is only colour | status shown only by red/green | add a word or icon (`StatusPill` already does) |
| Merged semantics | list rows read as many fragments | `Modifier.semantics(mergeDescendants = true)` on the row |
| Live updates | snackbar, errors, loading | errors announced via `liveRegion = LiveRegionMode.Polite` where they appear inline |

## 3. Contrast

For any new token pair, compute the contrast ratio (text at least 4.5:1, large text and icons at least 3:1):

```python
def lum(hex_):
    c = [int(hex_[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]

def ratio(a, b):
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)

print(ratio("6A3CF5", "FFFFFF"))  # violet button text
```

## 4. Needs a phone (list for the owner, never an emulator)

TalkBack reading order and labels on each main screen, font size at 200% (nothing cut or overlapping), display size large, dark-mode phone (the app must stay light), the payment sheet and dialogs with TalkBack (focus enters and leaves correctly). Put these in the `tat-phone-test-plan` checklist.

## 5. Output

A table per screen: problem, file:line, severity (blocks a user / hard to use / polish), fix. Fix the clear ones on a branch (small commits `fix(a11y): …`, texts in both strings files), leave judgement calls as a list. Update the accessibility section of `.claude/docs/design-system.md` if a rule changed.
