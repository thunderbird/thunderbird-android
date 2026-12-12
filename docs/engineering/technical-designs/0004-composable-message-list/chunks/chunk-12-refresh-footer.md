# chunk-12: Pull-to-refresh, progress and folder footer

**Kind:** rewrite · **Depends on:** chunk-10 · **Rows:** 16

## Goal

Make refreshing work: pull-to-refresh with correct availability and completion, the host's progress bar, and the single-folder footer ('Loading messages…', load more).

## Scope

- **Pull-to-refresh:** what a pull syncs per list type (ML-REFRESH-001), when it is enabled (002), when the spinner stops (004), and the reload of the not-yet-synced empty state when progress ends (007). Use `PullToRefreshBox`, wired to the ViewModel.
- **Defects fixed by design:** the spinner stopping on a reload (014) and on the first of several syncs (015) are `accepted-difference` rows: don't reproduce them, and assert the fixed behaviour. The ViewModel passes per-request listeners to `checkMail` and `synchronizeFolder`, wraps them in a `callbackFlow` and reports failures (`../inventory/DECISIONS.md`, Progress).
- **Progress bar:** the host bar's visibility and level (005, 006). The shell relays sync progress events to the host through the bridge. 006 is `e2e or JVM UI`: use JVM UI for the level calculation.
- **Loader flags:** more on server (ML-VIEW-017) and the load-failure defect (ML-VIEW-021, `bug-port`: empty state, pull still available, footer gone, thread closes), both asserted through this chunk's UI.
- **Empty-state hint:** 'Pull down to sync' only when check-mail is allowed (ML-REFRESH-016).
- **Footer:** the footer item type from chunk-05 gets its real UI here. Adapter mechanics (ML-ROW-034, port; start from the new-state `MessageListFooter`), text rules (008), layout (009, port, JVM UI), tap to load more (010), and the defect where extra taps raise the limit (013, `bug-port`: reproduce, mark `BUG(port)`, assert the defect).

## Builds on

chunk-10's empty state. The pane layout as a whole (ML-CHROME-007) is asserted in chunk-24. chunk-06 for the has-remote-folders and more-on-server flags.

## Stubs allowed

- Server-search effects on pull-to-refresh, spinner and progress bar: chunk-22 (ML-REFRESH-003, 011, 012, ML-SEARCH-005..007). Swipe disabling the pull: chunk-20 (ML-SWIPE-009). None of this chunk's rows asserts them.

## Tests

- e2e for 14 rows; JVM UI for ML-REFRESH-009 and the level calculation in 006.
- Sync is exercised against the Migadu test accounts, with the sync made slow enough to see 'Loading messages…'. Tests for 014 and 015 need two accounts.

## Done when

- The spinner stops only when every sync the pull started has finished or failed, and not on reloads or unrelated mail checks.

## Open questions (maintainer decides)

- ML-REFRESH-005/006 progress bar appearance: now recorded on ML-REFRESH-005 (device check 2026-12-10, `../inventory/DEVICE-CHECKS.md`). Recommendation: assert the bridge calls (visibility and level) only, not pixels.
- ML-REFRESH-004 asks whether disabling the swipe-refresh resets the spinner. Not relevant to `PullToRefreshBox`; recommendation: drop it.

