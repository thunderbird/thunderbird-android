# chunk-14: Opening messages and selection

**Kind:** rewrite · **Depends on:** chunk-09, chunk-11 · **Rows:** 22

## Goal

Make rows interactive: tapping opens a message or thread, long-press, the contact picture and tap-while-selecting manage the selection, and the selection state is kept per message, survives recreation and follows the list's active state. The ActionMode itself starts and ends here; what it offers is chunk-16.

## Scope

- **Opening:** ML-CLICK-001 (open, thread view, Drafts to composer, 200 ms and active-pane guards), ML-CLICK-004 (account indicator flag), ML-CLICK-003 (collapse the search field on open), ML-SEARCH-004 (host coordination of the search field: Back, Search key and every collapse trigger), ML-ROW-030 (row click and long-press mechanics), ML-ROW-036 (unified rows keyed by account plus ID).
- **Starting and ending selection:** ML-SEL-001 (long-press), ML-SEL-002 (picture tap, guard bypass, absent when pictures are off), ML-SEL-003 (tap while selecting), ML-SEL-004 (first select starts the ActionMode, last deselect ends it, count in threaded lists).
- **Contact picture:** ML-ROW-019 and ML-ROW-020 are `port`: start from `MessageItemAvatarCircle` and the `MessageItem` selection toggle. The new-state version needs the 40dp picture in a full-height 72dp target, the select/deselect content descriptions, a check icon in place of the picture when selected, and the first To recipient's picture in Sent, Drafts and Outbox. ML-ROW-031 (ripple, and the divider starting after the 72dp picture area) lands here too.
- **Selection state:** ML-SEL-019 (kept per message across reloads), ML-SEL-011 (rows that leave the list drop out), ML-SEL-010 (saved across configuration change and process death, restored after the first load, not saved in the error state), ML-SEL-012 and ML-SEL-013 (cleared when the list stops being active or the drawer opens), ML-SEL-022 (the ActionMode restarts when the list becomes active with a non-empty selection; reached by activity recreation behind the phone reader, see its notes).
- **Bug-port:** ML-SEL-021 (a selected thread silently drops out when its newest message changes). Mark `BUG(port)`; the row key is the ID of the thread's newest message.
- **New-state defect, fixed in the port:** ML-ROW-036. The new-state `LazyColumn` keys rows by server UID (`MessageList.kt:61`, also the lookup at 141), so two folders or accounts sharing a UID crash it on a duplicate key. Don't port that key; use chunk-05's account-plus-database-ID key. Test a unified inbox where two accounts hold messages with the same UID and the same database ID.
- **Accepted differences:** ML-ROW-040 (null-address row gets a placeholder avatar instead of a bare check icon; test the fixed look), ML-SEL-014 (threaded count follows the current data).

## Builds on

chunk-05 owns the unit-level contract for ActionMode start (ML-HOST-014), `finishActionMode` (ML-HOST-011) and active state (ML-HOST-004); this chunk adds the ViewModel behaviour behind them. chunk-09 provides row layout and the contact-picture setting.

## Stubs allowed

- ActionMode menu items beyond title and count: `TODO(chunk-16)`.
- Highlighting the opened message in split view (ML-ROW-015): `TODO(chunk-15)`.
- Host side of open and thread (ML-HOST-007, 008) is asserted in chunk-26; the existing host already does it, so no stub is needed on the list side.
- Hotkey gating while the search field is expanded (ML-KEY-014): `TODO(chunk-25)`.
- Hotkey 's' (ML-KEY-015): `TODO(chunk-25)`.

## Tests

e2e for all rows. Split-view parts of ML-CLICK-001 and ML-SEL-012 need a tablet or landscape layout. ML-SEL-002 can be a JVM UI test for the pictures-off case. Selection save and restore (ML-SEL-010) also gets a ViewModel unit test.

## Done when

All 22 rows pass on both lists, and the legacy and new list agree on guards (200 ms, inactive pane).

## Open questions (maintainer decides)

- ML-ROW-019 UNKNOWN (stale Glide load overwriting the check): a Glide-specific defect, not seen once scrolling stops (device check 2026-12-10, `../inventory/DEVICE-CHECKS.md`); a flash during a fling is on the needs-a-human list. Recommendation: don't reproduce it; Compose image loading has no recycled views.

