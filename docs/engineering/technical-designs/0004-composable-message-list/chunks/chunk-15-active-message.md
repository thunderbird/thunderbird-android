# chunk-15: Active message, reader paging and remembered sort position

**Kind:** rewrite · **Depends on:** chunk-13, chunk-14 · **Rows:** 11

## Goal

Make the list follow the message open in the reader: highlight its row, keep it in the list, scroll to it, and keep the three most recently opened messages where they were while sorting by Read/unread or Star.

## Scope

- **Highlight:** the active row (ML-ROW-015, host-owned), kept across rotation and process death (ML-CHROME-011). Port rows start from the new-state active-row handling.
- **Scroll:** smooth scroll to the active row (ML-ROW-037) and the same behind the phone reader (ML-CHROME-012). A message not yet loaded causes no scroll and no retry.
- **Keep in list:** the open message stays in the list even if it no longer matches the search (ML-VIEW-011). The data interface from chunk-06 takes the active message in its config.
- **Host relay:** the reader pages through the list's current items in its order and filtering, behind the reader paging interface from chunk-05 (ML-HOST-003), and the host relays which message the reader shows (ML-HOST-005). Both are host rows, owned here because every other row in this chunk needs them.
- **Remembered sort position:** the pre-open read/starred state (ML-SORT-014, and its cross-reference row ML-VIEW-015), the three-message window (015), and clearing when no message is active (016). Entries live in the ViewModel and survive rotation.

## Builds on

chunk-09 for the active row colours (ML-ROW-013/014), chunk-13 for the sort engine the overrides plug into, and chunk-14 for opening messages and for selection colour taking precedence (ML-ROW-015).

## Stubs allowed

- Position logic (scroll targets, selectable counts) runs over chunk-05's typed item list, and must treat footer and banner items as non-message items even while their UI is a stub.

- Hotkey paging in the reader (ML-KEY-009..011): chunk-25 asserts it on top of this chunk's paging.

## Tests

- e2e for all 11 rows, with a message opened by tapping its row, in split view and on the phone layout.
- ML-SORT-014..016 are tested by opening messages and marking them read or starred.

## Done when

- After rotation and process death the highlight and the kept-in-list message return without the host setting them again.

## Open questions (maintainer decides)

- The remembered positions have to be applied in chunk-07's paging source, through the sort hook, so a page boundary never splits the override order: the `CASE` override in design 0006, section 4 (`../../0006-message-list-data-layer.md`).

