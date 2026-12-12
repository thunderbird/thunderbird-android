# chunk-19: Folder-wide overflow actions

**Kind:** rewrite · **Depends on:** chunk-18 · **Rows:** 13

## Goal

Add the folder-wide overflow actions (mark all as read, empty spam, empty trash, expunge, send messages), when each is offered, and the saved state of every confirmation dialog.

## Scope

- **Actions:** ML-OP-013 (mark all as read, with confirmation if on), ML-OP-014 (empty spam), ML-OP-015 (empty trash), ML-OP-016 (expunge, no confirmation), ML-OP-017 (send messages, with send progress in the title).
- **Visibility:** ML-MENU-011 (parameterised per list type), plus the defects and differences around it:
  - ML-OP-021 `bug-port`: mark all as read from a search marks the whole folder.
  - ML-OP-022 `bug-port`: expunge is shown but inert in a unified or multi-folder list.
  - ML-MENU-014 `bug-port`: expunge is offered in the folder-not-found error state.
  - ML-MENU-016 `accepted-difference`: the Spam/Trash actions follow the account's current settings; assert the fixed behaviour.
  - ML-OP-023: Empty Spam/Trash from a search empties the whole folder (not a defect).
- **Dialogs:** mark all as read, empty spam and empty trash confirmations move to Compose (`AlertDialog` from `components/ui/bolt`), reusing the Yes and No texts of the delete dialog.
- **Restore:** ML-OP-004 covers all five confirmations surviving rotation and process death. Delete and spam were built in chunk-18; this chunk finishes and tests all five together. ML-OP-020 (`accepted-difference`): Yes on a delete confirmation restored into a list that fails to load must not crash; assert the fixed behaviour on a list opened on a missing folder (real in code, unconfirmed on device).

## Builds on

chunk-18: the dialog pattern and the commands interface. chunk-10: toolbar title (for send progress) and the error state. chunk-11: search results started from a folder.

## Stubs allowed

- Overflow menu layout beyond these items: `TODO(chunk-24)` (ML-MENU-002).
- Sync notification text and authentication-failure handling stay in the backend.

## Tests

e2e for all rows, ML-MENU-011 parameterised per list type. ML-OP-017 checks the title shows send progress, relayed by the shell. ML-OP-004 rotates the screen and kills the process with each dialog open.

## Done when

All 13 rows pass on both lists, and every folder-wide action is offered in exactly the lists the legacy menu offers it.

## Open questions (maintainer decides)

- ML-OP-004: real process death was not reproduced on device (foreground service). Recommendation: use `adb shell am kill` on a backgrounded app in the e2e run and accept the activity-recreation check if it can't be reproduced.

