# chunk-09: Row styling, layout and display settings

**Kind:** rewrite · **Depends on:** chunk-08 · **Rows:** 9

## Goal

Make rows look like legacy rows: weight, colours, sizes, density, layout, star display, and the settings that change them.

## Scope

- **Typography and colour:** bold for unread (ML-ROW-012, port), per-part row colours by selected/active/read state (013, port), row background (014, port), font size settings (026, keep), thread count badge colour and size (041, port).
- **Layout:** density spacing (027, port), first/second line layout with chip, status icon, count and attachment (032, port). Port rows start from the new-state `MessageItem` and its adaptive header row. 032 is close to a rewrite of the row layout, as its note says.
- **Star display:** filled/outlined star, content descriptions, hidden in a single account's Outbox (017, port).
- **Contact pictures off:** layout without a picture column or tap area (021, port).
- Ripple and divider (ML-ROW-031) are chunk-14, since the divider starts after the contact-picture area. The settings relaunch (ML-ROW-028, 039) is chunk-24, since it covers settings that later chunks render.

## Stubs allowed

- Star tap: `TODO(chunk-17)` (ML-ROW-018). Show the star, no action.
- Selected and active row states come from later chunks (ML-ROW-020/SEL-004 chunk-14, ML-ROW-015 chunk-15). The JVM UI tests drive them through state.
- Picture, check and tap column with pictures on: `TODO(chunk-14)` (ML-ROW-019/020).

## Tests

- JVM UI tests for 012, 013, 014, 026, 027, 032 and 041; assert text style, colours and dimensions by state and setting.
- e2e for 017 and 021.

## Done when

- All 9 rows pass at their test layer.

## Open questions (maintainer decides)

- Font sizes (026) have no source in the new-state preferences. Recommendation: read them from the same settings the legacy row uses, through the preferences interface.

