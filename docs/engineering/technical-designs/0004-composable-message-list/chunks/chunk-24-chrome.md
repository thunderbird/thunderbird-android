# chunk-24: FAB, list pane, recent changes, settings changes and menu layout

**Kind:** rewrite · **Depends on:** chunk-19, chunk-22, chunk-23 · **Rows:** 16 (ML-OP-018, ML-MENU-002, 008, ML-ROW-028, 039, ML-CHROME-001 to 009, 016, 017)

## Goal

Add the list's remaining chrome: the compose FAB and toolbar item, the recent-changes snackbar, live reaction to general settings, the menu layout and recompute, and clearing "new" flags when leaving the New messages list.

## Scope

- **Compose:** FAB with its padding, and the toolbar item when the setting hides the FAB (ML-CHROME-001, ML-MENU-008); composer opened with the list's account or the default (ML-OP-018, host row); show/hide on active state (ML-CHROME-002, host row); scroll hide, snackbar dodge and 16dp placement (ML-CHROME-003, 004; start and end states only).
- **List pane:** the pane as a whole: pull-to-refresh area, list, centred empty state, banner, FAB and snackbar anchor (ML-CHROME-007). Its parts come from chunks 10, 12 and 23; this chunk asserts the composition.
- **Menu:** layout and order (ML-MENU-002). Other rows own each item's visibility; recompute is chunk-11's (ML-MENU-013).
- **Recent changes:** snackbar lifetime and marked-seen rules (ML-CHROME-005, 006).
- **Settings:** threading and date-format changes applied in place, including while stopped (ML-CHROME-008); the display-settings set that makes the host relaunch the activity (ML-ROW-028, host-owned), which covers settings rendered by chunks 08 to 23, so the new list must expose them to `MessageListActivityConfig`; ML-ROW-039 (T0b, `JVM (bridge)`): the relaunch loses the folder, bridge check only.
- **New messages:** clear the "new" flags on leaving (ML-CHROME-016).
- **bug-port:** unthreaded lists flip to threaded on any settings change (ML-CHROME-009); thread opened from New messages clears the flags at once (ML-CHROME-017).
- All other rows are `keep`: write fresh. No port, accepted-difference or T0b rows. ML-CHROME-003 is the animation row: assert end states only.

## Builds on

- chunk-12: progress and refresh behaviour behind the menu triggers.
- chunk-23: snackbars in the list pane that the FAB dodges.
- Earlier chunks own each menu item's visibility, the threading and date rendering, and the swipe snackbar.

## Stubs allowed

None. Hotkey `c` reuses the compose path from here; ML-KEY-004 (chunk-25) asserts it.

## Tests

- e2e scenarios for 15 rows; JVM bridge check for ML-ROW-039. ML-ROW-028 changes each setting in turn and returns to the list. ML-CHROME-004's inert insets means assert the 16dp margin only.
- JVM UI tests for the FAB padding and menu order.
- bug-port rows assert the defects (flip to threaded; empty list after Back).

## Done when

All 16 rows pass; with the setting off, no FAB and no list padding.

## Open questions (maintainer decides)

- ML-CHROME-003: after the phone reader closes, a FAB that was scrolled off stays off-screen until the next scroll up (device check 2026-12-10, `../inventory/DEVICE-CHECKS.md`). Reproduce it or show the FAB? Recommendation: show it, as an accepted difference.
- UNKNOWN in ML-CHROME-009: whether a widget-opened cold start flips an unthreaded list. A launcher cold start doesn't reload or flip (device check 2026-12-10, `../inventory/DEVICE-CHECKS.md`); the widget case is on the needs-a-human list. Recommendation: if confirmed, reproduce for the unthreaded case.

