# chunk-16: Delete and spam commands with confirmations

**Kind:** rewrite · **Depends on:** chunk-15 · **Rows:** 7

## Goal

Implement delete and spam on selected messages through the commands interface, with their two confirmation dialogs in Compose and the selection and restore behaviour around them.

## Scope

- **Delete:** ML-OP-001 (messages leave the list at once, thread deletes per row folder, Trash and delete-policy handling, confirmation first when on), ML-OP-002 (dialog title, message and count), ML-OP-003 (Yes clears the opened-message highlight; No or dismiss deletes nothing and resets a single swiped row).
- **Spam:** ML-OP-005 (per-account move, accounts without a spam folder or already in it left alone, check after Yes), ML-OP-006 (dialog text, Yes and No).
- **Dialogs:** both confirmations move to Compose using `AlertDialog` from `components/ui/bolt`. The state needed to survive recreation (messages remembered when opened) is saved with the ViewModel state; the restore scenarios (ML-OP-004) are chunk-17's tests.
- **Bug-port:** ML-SEL-016. The selection ends even when the action then doesn't happen. Mark `BUG(port)`; assert it for cancelled delete and spam confirmations, a cancelled folder picker and the unsynced-message toast.
- **Accepted difference:** ML-OP-020. Yes on a delete confirmation restored into a list that fails to load must not crash; assert the fixed behaviour.

## Builds on

chunk-15: the commands, ML-OP-008's checks and the unsynced toast, which spam reuses. chunk-13: the opened-message highlight that Yes clears. chunk-08: the error-state list used by ML-OP-020.

## Stubs allowed

- Swipe reset after No (ML-OP-003) and swipe-triggered delete and spam: `TODO(chunk-18)` for the reset, `TODO(chunk-19)` for the triggers.
- Hotkey 'd' and Delete/Backspace: `TODO(chunk-23)`.

## Tests

e2e for all rows (delete with and without confirmation, threaded and unified lists, Trash and no-Trash accounts). JVM tests for the dialog count text. ML-OP-020 needs a list opened on a missing folder.

## Done when

All 7 rows pass on both lists. Dialog text and counts match the strings used today.

## Open questions

- ML-OP-020 UNKNOWN (real in code, unconfirmed on device). Recommendation: assert the fixed behaviour only; no device check needed.

