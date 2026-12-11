# chunk-18: Delete and spam commands with confirmations

**Kind:** rewrite · **Depends on:** chunk-17 · **Rows:** 9

## Goal

Implement delete and spam on selected messages through the commands interface, with their two confirmation dialogs in Compose and the selection and restore behaviour around them.

## Scope

- **Delete:** ML-OP-001 (messages leave the list at once, thread deletes per row folder, Trash and delete-policy handling, confirmation first when on), ML-OP-002 (dialog title, message and count), ML-OP-003 (Yes clears the opened-message highlight; No or dismiss deletes nothing).
- **Spam:** ML-OP-005 (per-account move, accounts without a spam folder or already in it left alone, check after Yes), ML-OP-006 (dialog text, Yes and No).
- **Dialogs:** both confirmations move to Compose using `AlertDialog` from `components/ui/bolt`. The state needed to survive recreation (messages remembered when opened) is saved with the ViewModel state; the restore scenarios (ML-OP-004) are chunk-19's tests.
- **Bug-port:** ML-SEL-016. The selection ends even when the action then doesn't happen. Mark `BUG(port)`; assert it for cancelled delete and spam confirmations, a cancelled folder picker and the unsynced-message toast.
- **Selection:** delete and spam end selection mode at once (ML-SEL-023); in a unified selection, choosing spam for an account that can't move does nothing but ends selection (ML-SEL-024, `bug-port`).
- **Threads per folder:** ML-OP-024 (T0b, `JVM (bridge)`): delete, archive, move and copy of a threaded row act only on its members in that folder. Bridge check only; chunk-17's commands plus this chunk's delete complete the set.
- ML-OP-020 (restored confirmation into a failing list) is chunk-19, with the dialog restore.

## Builds on

chunk-17: the commands, ML-OP-008's checks and the unsynced toast, which spam reuses. chunk-15: the opened-message highlight that Yes clears.

## Stubs allowed

- Swipe-triggered delete and spam, and restoring the swiped row on No: chunk-21 (ML-SWIPE-010, 011).
- Hotkey 'd' and Delete/Backspace: `TODO(chunk-25)`.

## Tests

e2e for all rows (delete with and without confirmation, threaded and unified lists, Trash and no-Trash accounts). JVM tests for the dialog count text.

## Done when

All 9 rows pass on both lists. Dialog text and counts match the strings used today.

