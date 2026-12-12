# chunk-08: Row text content

**Kind:** rewrite · **Depends on:** chunk-07 · **Rows:** 18

## Goal

Render what each message row says: lines, preview, correspondent, date, icons and the accessibility text. Styling (colour, font, density, layout) is chunk-09, so rows here can be plainly laid out.

## Scope

- **Lines and preview:** first and second line content, preview continuation, line capping and empty-preview handling (ML-ROW-001, 002, 003, 008). Port rows: start from the new-state `MessageItem` composables and take its sender/subject and body-content parts, then implement the missing preview, capping and ordering logic in the new ViewModel.
- **Subject:** `(No subject)` substitution (004), thread-row prefix and list-tag stripping (006), and the `*Encrypted*` preview (007). Thread count badge after the first line (005, port; threaded rows need chunk-06's thread aggregation).
- **Correspondent:** To/From choice by folder type (009), unknown sender/recipient text (010), name resolution from the display settings and contacts (011).
- **Icons and chip:** account chip in unified and multi-account lists (016, port), attachment icon (022, port), answered/forwarded status icon (023).
- **Date:** formatting per the date/time format setting (024), in-place re-render when the setting changes (025), and the stale Contextual dates after midnight (038, `bug-port`: reproduce, mark `BUG(port)`, assert the defect).
- **Accessibility:** `unread, <first line>` content description (029, port).

## Builds on

chunk-06 and chunk-07 for the row data (thread count, folder type, account) and the unified/multi-account shape.

## Stubs allowed

- The star and picture parts of the row are other chunks' (chunk-09 star display, chunk-14 picture and selection). Leave them out.
- Row tap and long press are chunk-14 (ML-ROW-030).

## Tests

- e2e scenarios for all 18 rows, parameterised over the settings each row names. Subject stripping (006) and date formats (024) have enough cases to deserve JVM unit tests as well.
- 038: assert the stale date after a clock change past midnight.

## Done when

- The prefix-stripping helper is reusable: chunk-10 uses it for the thread title (ML-VIEW-007).
- Correspondent name resolution is reusable: chunk-13 needs the same names for the Sender sort (ML-SORT-007).

## Decided

- Date formatting and contact lookup: interfaces in `commonMain` with `Android…` implementations bound in `app-common` (`../inventory/DECISIONS.md`, KMP conventions).
- ML-ROW-038: dates are formatted at render time with the injected `kotlin.time.Clock`, and nothing re-renders on a day change, which reproduces the defect. The test advances `TestClock` past midnight.

