# chunk-25: Hotkeys

**Kind:** rewrite · **Depends on:** chunk-18, chunk-24 · **Rows:** 17 (ML-KEY-001, 003 to 018)

## Goal

Make every hotkey work against the new list through the bridge's hotkey commands: the host dispatches, the list acts on the focused row, sorts, and gives the reader what it needs.

## Scope

- **List-only row hotkeys:** `s`, `d`, `g`, `z`, `m`, `y`, `v` and Backspace on the focused row, with the capability checks that differ from the menu (ML-KEY-001, 006, 015, 018).
- **Sort hotkeys:** `o` cycles and `i` reverses, from any display mode (ML-KEY-005, 016, 017).
- **Compose:** `c` in every mode (ML-KEY-004).
- **Reader hotkeys, host-dispatched:** act on the open message, not the focused row; `j/p/k/n` paging, volume keys, D-pad (ML-KEY-007 to 011).
- **Gating:** key-down only, no modifiers, search view collapsed, layout-dependent letters (ML-KEY-014).
- **bug-port:** delete dialog shows the selection count (ML-KEY-003); `v` silent with no archive folder (ML-KEY-012).
- **T0b `JVM (bridge)`:** ML-KEY-013 (volume key-up swallowed). JVM check of the bridge calls only.
- All other rows are `keep`. Reader crashes in the preconditions are fixed by chunk-01.

## Builds on

- chunk-18 and chunk-17: delete, archive, move, copy and flag commands, plus the dialogs, which hotkeys reuse.
- chunk-13 and chunk-15: sort cycling, reader paging and the active-message relay (ML-HOST-003, 005) the paging keys use.
- chunk-11 and chunk-14: the search view whose collapsed state gates hotkeys.
- chunk-24: the compose path for `c`.
- chunk-14 and chunk-16: selection toggle and the ActionMode start.

## Tests

- e2e scenarios for 16 rows with a hardware keyboard (`adb shell input keyevent`); JVM check for ML-KEY-013.
- Table-driven JVM tests of the dispatch gating and the focused-row mapping.
- For bug-port rows, assert the defects.

## Done when

All 17 rows pass.

## Open questions (maintainer decides)

- UNKNOWN in ML-KEY-004 and 015: `messageListFragment!!` with no list attached. Recommendation: not reachable; a device check of the onNewIntent paths settles it.

