# chunk-09: Search field, local search results and menu gating

**Kind:** rewrite · **Depends on:** chunk-08 · **Rows:** 10 (ML-SEARCH-001, 002, 003, 009, ML-MENU-001, 003, 012, 013, ML-VIEW-031, 032)

## Goal

Let the user search from a list: the toolbar search field with its state, submitting a query to the host, and the local search-results list that comes back, including "Search everywhere". Server search is chunk-20.

## Scope

- **Search field (toolbar state hoisted into the ViewModel, rendered by the shell):** expand, submit, trimming, no filtering while typing (ML-SEARCH-001); expanded state and unsubmitted text surviving rotation and process death (ML-SEARCH-003).
- **Submit and scope:** the query goes to the host, which opens the search-results screen; scope rules for single-folder versus every other list (ML-SEARCH-002). The results list is a manual, unthreaded local search with the existing title and empty state (chunk-08).
- **Visibility:** Search item shown everywhere except search results (ML-MENU-003); "Search everywhere" only in folder-scoped results, replacing the results in place (ML-MENU-012, host row; the host reads the query from its own intent).
- **Menu gating and recompute:** the list's toolbar items appear only while it is the active pane and resumed (ML-MENU-001, host row), and the menu is recomputed when the list becomes active or inactive and after every load (ML-MENU-013). The Search item is the first item, so this is where both become testable; later chunks add items on top.
- **Search results screen:** the 'Search results' title (ML-VIEW-031) and the 'No results' empty state (ML-VIEW-032).
- Host coordination of the search field (Back, Search key, collapse triggers, ML-SEARCH-004) is chunk-12, where all its collapse triggers exist. Keep the three bridge members from chunk-03.
- All rows are `keep`: write fresh, nothing to port. No bug-port, accepted-difference or T0b rows.

## Builds on

- chunk-03: the bridge members for the search view and the shell's toolbar rendering.
- chunk-08: "Search results" title and "No results" empty state.

## Stubs allowed

- Hotkey gating while the field is expanded (ML-KEY-001, ML-KEY-014): `TODO(chunk-23)`.
- The server-search item and pull-to-server-search: chunk-20.

## Tests

- e2e scenarios for all 10 rows, run against both lists. ML-MENU-001 and ML-MENU-012 are host rows: drive them through the real host.
- JVM tests for the ViewModel's search state (trim, empty rejection is platform behaviour, restore) against a fake host.
- Rotation scenario for ML-SEARCH-003 as in DEVICE-CHECKS.md (two rotations while active).

## Done when

All 10 rows pass.

## Open questions

- Whether the search field state survives in the ViewModel or in saved state alone. Recommendation: both, as the row needs process death; the ViewModel holds it for configuration changes.

