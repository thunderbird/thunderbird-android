# chunk-06: Query type, data interface and loading

**Kind:** placeholder · **Depends on:** chunk-04, chunk-05 · **Rows:** 10

## Waiting on

A short data-layer design. It covers the paging source for chunk-07, and the query type: `MessageListQuery` (scope plus text query), the bridge adapter that classifies the host's `LocalMessageSearch`, typed queries per shape, and where the typed storage queries live, given that `MessageListRepository` is in `legacy:*` (`../inventory/README.md`, Remaining work, item 2). Re-cut this chunk once that design is settled; it may split in two.

## Goal

Load the right messages for every list shape the host builds, and keep them up to date, through a typed common interface bridged in `app-common`.

## Settled inputs

`../inventory/DECISIONS.md`, Architecture:

- Keep `MessageListRepository`. Replace the loader, mapper and LiveData.
- The adapter throws at the bridge for shapes it doesn't support. The error message never contains query text.
- The host still reads the original `LocalMessageSearch` back through the bridge.
- Don't reuse the legacy SQL builder.
- Fix only the debounce on reloads (ML-VIEW-022).

## Scope

The rows cover:

- list shapes: single-account and single-folder classification, unified folders and thread display;
- thread aggregation;
- the flags the loader reports: has remote folders and not synced yet;
- live updates while started, and no reload while stopped;
- showing the previous list at once after rotation;
- the defects that the ViewModel fixes by design: unordered loads (ML-VIEW-028) and the listener leak (ML-VIEW-029).

## Stubs allowed

- Rendering is a plain debug list until chunk-08.
- Sort order is fixed at date, newest first, until chunk-13, behind the sort type from chunk-05.
- Load the full match set until chunk-07 adds paging.

## Tests

- Unit tests for the query adapter, including the throw for unsupported shapes, with no query text in the message.
- JVM tests of the data interface against a fake repository. The classification, aggregation and flag rows (ML-VIEW-001, 010, 018, 020) are `JVM (data)`: their UI effects are asserted by the rows that render them, in later chunks.
- e2e scenarios for the e2e rows, run against both lists.

## Done when

All 10 rows pass, and every shape the host builds is either classified or rejected at the bridge.

## Open questions (maintainer decides)

- The query type design, above.
- Whether typed storage queries can live outside `legacy:*` before the global database arrives.

