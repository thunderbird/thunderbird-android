# chunk-07: Paging source

**Kind:** placeholder · **Depends on:** chunk-06 · **Rows:** 1 (ML-VIEW-016)

## Waiting on

The data-layer design that chunk-06 also waits on. It must cover the paging source as well as the query type (`../inventory/README.md`, Remaining work, item 2).

## Goal

Load the list in pages as the user scrolls, instead of loading every matching message (Decision B in design doc 0004: pagination). This sits behind the data interface from chunk-06.

## Settled inputs

`../inventory/DECISIONS.md`, Architecture:

- Use Paging3 (the KMP-compatible 3.4+) with a custom `PagingSource` that merges results across account databases. Fall back to custom pagination only if Paging3 can't be made to work across databases.
- Remove `MessageListCache`.
- Pagination must reproduce the legacy sort orders (ML-SORT-007, ML-SORT-014..017, ML-VIEW-014). The hard cases:
  - the Sender sort, which uses the displayed (contact-resolved) name;
  - the remembered pre-open positions;
  - the thread aggregates;
  - the cross-account merge.
- Any DB schema change must be minimal and escalated to a maintainer.

## Scope

- **ML-VIEW-016** (`accepted-difference`): the new list doesn't hold every matching message. Assert that scrolling reaches every matching message, in order, and that only the remote 'load more' footer (ML-REFRESH-008/010, chunk-12) fetches from the server.
- **Sort hook:** the paging source orders by date, newest first. It exposes the hook that chunk-13 fills with every sort type and direction, and that chunk-15 fills with the remembered positions.

## Stubs allowed

The other sort types: `TODO(chunk-13)`. Remembered positions: `TODO(chunk-15)`.

## Tests

- Unit tests of the paging source against fake account stores, including the cross-account merge and page boundaries.
- An e2e scenario for ML-VIEW-016 on a folder larger than several pages.

## Done when

ML-VIEW-016 passes, and chunk-06's rows still pass on top of paging.
