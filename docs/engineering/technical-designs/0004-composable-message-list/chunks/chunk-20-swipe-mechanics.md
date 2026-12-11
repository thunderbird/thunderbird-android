# chunk-20: Swipe gesture, visuals and selection swipes

**Kind:** rewrite · **Depends on:** chunk-12, chunk-16 · **Rows:** 12

## Goal

Build the swipe gesture: which swipes each row supports, thresholds, the revealed background, the release behaviour, and the swipes that toggle selection. Actions that change data are wired in chunk-21.

## Scope

- **Port rows** start from `MessageListSwipeableItem`, `SwipeableRow`, `SwipeableRowState`, `SwipeBehaviour` and `MessageItemSwipeBackground`: ML-SWIPE-002 (actions from the global swipe settings, Archive variants per account), ML-SWIPE-003 (72dp threshold, no fling), ML-SWIPE-005 (toggled labels and icons), ML-SWIPE-007 (removing actions leave the row off screen until the list updates; non-removing actions spring back).
- **Which swipes exist:** ML-SWIPE-001 (per action, folder and account; parameterised).
- **Selection swipes:** ML-SWIPE-008 (deselect while swiping a selected row toward another action, reselect on spring-back), ML-SWIPE-020 (ToggleSelection swipe toggles the row's selection).
- **Pull-to-refresh:** ML-SWIPE-009 (disabled while a row is swiped).
- **Accepted differences:** ML-SWIPE-004 and ML-SWIPE-021 (the in-drag look; screenshot or JVM UI, start and end states only), ML-SWIPE-006 (drag limit for non-removing actions), ML-SWIPE-016 (settings changes apply to an open list; assert the new behaviour).

## Builds on

chunk-14 (via chunk-16): selection and ActionMode start/end. chunk-16: the capability half of the commands interface, for ML-SWIPE-001. chunk-12: pull-to-refresh enabling (ML-REFRESH-002).

## Stubs allowed

- What a swipe does for Delete, Spam, Archive, Move, ToggleRead, ToggleStar, and the Archive snackbar and setup dialog: `TODO(chunk-21)` (ML-SWIPE-010..015). A fired removing action leaves the row off screen until the next list update.

## Tests

e2e for the behavioural rows; the visual rows (ML-SWIPE-004, 005, 021) as JVM UI tests where the row allows. ML-SWIPE-001 is parameterised per action and folder type. ML-SWIPE-002 builds with several accounts.

## Done when

All 12 rows pass. The swipe state of a row never survives its message leaving the list.

## Open questions (maintainer decides)

- ML-SWIPE-002 UNKNOWN (account added while a unified list is open could crash legacy): not reachable through the UI, and the new list reads the current accounts. Recommendation: no extra work.
- ML-SWIPE-008 UNKNOWN (ActionMode flicker on deselect and reselect): legacy finishes and restarts the ActionMode with a cross-fade each time (device check 2026-12-10, `../inventory/DEVICE-CHECKS.md`); whether that's a flicker to avoid is on the needs-a-human list. Recommendation: keep the selection transition in the ViewModel.

