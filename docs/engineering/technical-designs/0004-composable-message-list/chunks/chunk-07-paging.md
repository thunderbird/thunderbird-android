# chunk-07: Paging source, cross-account merge and threads

**Kind:** rewrite · **Depends on:** chunk-06 · **Rows:** 3 (ML-VIEW-010, 012, 016)

## Goal

Complete the Paging3 source: lists across accounts, the threaded list, refresh keys, and the indexes. Follow section 4 of design 0006 (`../../0006-message-list-data-layer.md`), and section 6 for migration 93.

## Scope

- **Cross-account merge:** the k-way merge over per-account pages for unified folders and all-account search, with one cursor per account in the page key, and a stable account order for ties (ML-VIEW-012).
- **Threads:** the query-time thread aggregate, with the deterministic representative row (newest date, then highest ID) (ML-VIEW-010).
- **Refresh keys:** `getRefreshKey` from the anchor item, so a refresh keeps the scroll position.
- **ML-VIEW-016** (`accepted-difference`): the list doesn't hold every matching message. Assert that scrolling reaches every matching message, in order, and that only the remote 'load more' footer (ML-REFRESH-008/010, chunk-12) fetches from the server.
- **Migration 93:** the `msg_list_date` and `msg_list_internal_date` indexes, replacing `msg_folder_id_deleted_date`.
- **Sort hook:** the merge comparator and per-account queries take the sort key that chunk-13 fills with every sort type and direction, and the override set that chunk-15 fills with remembered positions.

## Stubs allowed

The other sort types: `TODO(chunk-13)`. Remembered positions: `TODO(chunk-15)`.

## Tests

- Unit tests of the paging source against fake account stores: merge order equals a reference sort, page boundaries, refresh keys and ties across accounts.
- `MigrationTo93Test`, and `StoreSchemaDefinitionTest`'s fresh-versus-migrated comparison.
- e2e scenarios for ML-VIEW-012 and ML-VIEW-016, the latter on a folder larger than several pages.

## Done when

All 3 rows pass, and chunk-06's rows still pass.
