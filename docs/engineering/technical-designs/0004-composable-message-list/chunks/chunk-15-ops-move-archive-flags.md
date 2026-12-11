# chunk-15: Archive, move, copy, move to Drafts and flag commands

**Kind:** rewrite · **Depends on:** chunk-13, chunk-14 · **Rows:** 11

## Goal

Implement the remaining selection commands: archive, move, copy, move to Drafts and the flag toggles (star here, read/unread via the same interface), with the capability and unsynced checks that guard them.

## Scope

- **Archive:** ML-OP-007 (per-folder thread archive, marks read, skips archive folder and accounts without one), ML-OP-009 (`bug-port`: in a multi-account selection only the first message's account is checked for move capability).
- **Move and copy:** ML-OP-010 (folder chooser for the first message's account, excluded folder, no Outbox), ML-OP-011 (picked folder moves or copies, skips messages already there, remembered folder).
- **Checks:** ML-OP-008 (move, copy and archive refused when the list is empty, account missing or server can't move or copy; long toast for unsynced messages). Spam's checks are chunk-16 (ML-OP-005).
- **Move to Drafts:** ML-OP-012 (Outbox only).
- **Read and star choice:** ML-SEL-006 (the ActionMode offers mark read or unread, star or unstar, from the selection; hidden in Outbox), tested by choosing them.
- **Selection side effects:** ML-SEL-007 (archive, move, copy and move to Drafts end selection mode; mark and select all don't), ML-SEL-017 (`bug-port`: archive and spam offered for accounts that can't move, choosing archive does nothing, and archive offered for messages already archived), ML-SEL-015 (`accepted-difference`: the read and star choice follows current data; assert the fixed behaviour).
- **Star tap target:** ML-ROW-018 is `port`: start from `FavouriteButtonIcon`, but the target must be the 48dp full-height strip at the row's end, above the date, and a threaded row with more than one message toggles the whole thread.

The folder picker (`ChooseFolderActivity`) stays an Activity; the shell launches it and forwards the result.

## Builds on

chunk-14 for the ActionMode visibility rules and the capability half of the commands interface. chunk-13 for the opened-message highlight, which a move clears.

## Stubs allowed

- Swipe, hotkey and reader triggers of the same commands: `TODO(chunk-19)`, `TODO(chunk-23)`; the reader's own chooser is outside the list.
- Spam uses the same checks; chunk-16 wires it.

No row here needs a later chunk to be tested.

## Tests

e2e for all rows, parameterised by account type (IMAP and POP3) and threaded setting. ML-OP-009 selects non-move-capable messages first, as its note describes, or asserts either outcome. JVM tests for the first-message-account rule against a fake commands implementation.

## Done when

All 11 rows pass.

## Decided

- Account capability (can move or copy) is checked for the first message's account only, as legacy does (`LegacyMessageListFragment.kt:1717-1745`). The per-message check is the unsynced-message check. ML-OP-009, ML-SEL-017 and ML-SEL-024 stay `bug-port`. The all-accounts rule comes after parity (`../inventory/POST-PARITY.md`).

