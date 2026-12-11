# chunk-21: Swipe actions wired to commands

**Kind:** rewrite · **Depends on:** chunk-18, chunk-20 · **Rows:** 9

## Goal

Connect the swipe gesture to the commands interface: each swipe action calls the delete, spam, archive, move or flag command, and the swipe's confirmation, chooser and snackbar paths.

## Scope

- **Commands:** ML-SWIPE-010 (delete, thread delete per row folder, confirmation, row returns on cancel), ML-SWIPE-011 (spam), ML-SWIPE-012 (archive, marks read), ML-SWIPE-013 (move: the row snaps back, the chooser opens, unsynced toast), ML-SWIPE-015 (ToggleRead and ToggleStar, whole thread above one message).
- **Archive variants:** ML-SWIPE-014. ArchiveDisabled shows a snackbar, ArchiveSetupArchiveFolder opens the set-up-archive-folder dialog and dismissing it reloads the list. This dialog moves to Compose, ported from the new-state list (`SetupArchiveFolderDialogContract`).
- **Bug-port rows:** ML-SWIPE-017 (a selected row stays deselected after a removing swipe that did nothing), ML-SWIPE-018 (a swiped Archive or Spam that can't move leaves the row off screen until the next update), ML-SWIPE-019 (the swipe confirmation says '0 messages' in the non-threaded list). Mark `BUG(port)` and assert each defect.

## Builds on

chunk-18 and chunk-17 for the commands and dialogs; chunk-20 for the swipe states and the deselect-and-reselect logic. The confirmation dialogs from chunk-18 are reused, not rebuilt.

## Stubs allowed

- Hotkey versions of the same commands: `TODO(chunk-25)`.

## Tests

e2e for all rows. Threaded and unified variants for ML-SWIPE-010 and ML-SWIPE-012 (per-folder threads, ML-OP-024). ML-SWIPE-018 uses a POP3 account and an unsynced message.

## Done when

All 9 rows pass on both lists, and every swipe action leaves the list, selection and ActionMode in the state the legacy list does.

## Open questions (maintainer decides)

- ML-SWIPE-013 UNKNOWN (where the last-used folder is read back). Recommendation: reproduce only what ML-OP-011 says: the list's chooser doesn't preselect it.
- ML-SWIPE-018 UNKNOWN (how the stuck row looks). Recommendation: assert that the row stays off screen until the list updates, and don't assert its look.

