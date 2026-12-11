# chunk-20: Server search

**Kind:** rewrite · **Depends on:** chunk-09, chunk-10 · **Rows:** 14 (ML-SEARCH-005, 006, 007, 008, 010, 011, 012, ML-REFRESH-003, 011, 012, ML-MENU-004, 005, 006, ML-CHROME-015)

## Goal

Run, show and abort a server search from folder-scoped search results: starting it, the footer and progress states, completion and failure, and the "Load up to N more" footer.

## Scope

- **Start and gate:** menu item visibility and tap (ML-MENU-004, 005), the pull-to-refresh path with no connectivity check (ML-REFRESH-003), progress bar, footer and no-empty-state while running (ML-SEARCH-005).
- **Progress and results:** "Fetching N results" and "Fetching L of N results", and the title set again (ML-SEARCH-006); finish, leftover footer and empty state (ML-SEARCH-007); failure toast (ML-SEARCH-008).
- **Load more:** the "Load up to N more" footer (ML-REFRESH-011).
- **Abort:** Back aborts a running search (ML-SEARCH-010).
- **Lifecycle:** progress events from work the list started versus other syncs, while paused (ML-CHROME-015, host row).
- **bug-port (reproduce, mark `BUG(port)`, assert the defect):** abort on every stop leaves the search unrestartable (ML-SEARCH-011); stale connectivity sample behind the menu path (ML-MENU-006; sample once on the first resume, as legacy); footer lost on any reload (ML-REFRESH-012).
- **T0b `JVM (bridge)`:** ML-SEARCH-012 (body-only matches counted but not listed). JVM check that the new list makes the same bridge calls as legacy; no e2e.
- All other rows are `keep`: write fresh. Progress is the ViewModel's: per-request listeners for syncs it starts, relay of the rest by the shell (DECISIONS, Progress).

## Builds on

- chunk-10: progress bar, footer plumbing, pull-to-refresh completion and the remote "load more" footer, which this chunk adds server-search states to.
- chunk-09: the search-results list and the title.

## Stubs allowed

- Menu layout (ML-MENU-002): `TODO(chunk-22)`. Recompute (ML-MENU-013) exists from chunk-09; ML-MENU-004 owns the server-search-start trigger.
- The host's Back and abort-on-stop wiring is exercised in chunk-24 only where it needs full-host navigation; the list-side abort is tested here.

## Tests

- e2e scenarios for 13 rows (not ML-SEARCH-012); the test server needs a push-capable IMAP account with more matches than the account's server search limit.
- JVM bridge check for ML-SEARCH-012.
- For the bug-port rows, assert the defect (inert icon and pull after abort; footer gone after a reload).

## Done when

All 14 rows pass at their layer. Reload behaviour is unchanged except the debounce (DECISIONS).

## Open questions (maintainer decides)

- UNKNOWN in ML-SEARCH-008, 010 and 011: toast on an abort while attached, and a late controller callback after an abort. Recommendation: check on device with the abort scenarios, then record the observed behaviour on the rows before asserting.
- UNKNOWN in ML-CHROME-015: whether the host's progress bar sticks after a background sync ends while paused. Recommendation: reproduce legacy behaviour; check push or polling on device only if cheap.

