# chunk-07: Row styling, layout and display settings

**Kind:** rewrite · **Depends on:** chunk-06 · **Rows:** 11

## Goal

Make rows look like legacy rows: weight, colours, sizes, density, layout, star display, and the settings that change them.

## Scope

- **Typography and colour:** bold for unread (ML-ROW-012, port), per-part row colours by selected/active/read state (013, port), row background (014, port), font size settings (026, keep).
- **Layout:** density spacing (027, port), ripple and divider (031, port), first/second line layout with chip, status icon, count and attachment (032, port). Port rows start from the new-state `MessageItem` and its adaptive header row. 032 is close to a rewrite of the row layout, as its note says.
- **Star display:** filled/outlined star, content descriptions, hidden in a single account's Outbox (017, port).
- **Contact pictures off:** layout without a picture column, and no check button (021, port).
- **Settings:** the display-settings set that makes the host relaunch the activity (028, host-owned, e2e). The new list must expose those settings to `MessageListActivityConfig` and redraw correctly after the relaunch. ML-ROW-039 (T0b, `JVM (bridge)`): the relaunch loses the folder; plumb through and check the bridge calls only, no e2e scenario.

## Stubs allowed

- Star tap: `TODO(chunk-15)` (ML-ROW-018). Show the star, no action.
- Selected and active row states come from later chunks (ML-ROW-020/SEL-004 chunk-12, ML-ROW-015 chunk-13). The JVM UI tests drive them through state.
- Picture, check and tap column with pictures on: `TODO(chunk-12)` (ML-ROW-019/020).

## Tests

- JVM UI tests for 012, 013, 014, 026, 027, 031, 032; assert text style, colours and dimensions by state and setting.
- e2e for 017, 021 and 028. 028 changes each setting in turn and returns to the list.

## Done when

- Every display setting named in ML-ROW-028 is read by the new list and covered by a relaunch scenario.

## Open questions

- Font sizes (026) have no source in the new-state preferences. Recommendation: read them from the same settings the legacy row uses, through the preferences interface.

