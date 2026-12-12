# chunk-06: Data interface and single-account loading

**Kind:** rewrite · **Depends on:** chunk-04, chunk-05 · **Rows:** 8

## Goal

Load the right messages for every single-account list shape and keep them up to date, through `MessageListDataSource`. Follow section 3 of the data-layer design (`../data-layer.md`), and section 4 for the single-account keyset queries.

## Scope

- **`MessageListDataSource`** in the new module's `commonMain` `:api`, implemented in its `:internal` against a `MessageListStore` port. The port's adapter in `app-common` calls new typed paging methods on `MessageStore` in `legacy/storage`.
- **Single-account paging:** folder, thread, new messages and account-scoped search, one keyset query per page, ordered by date, newest first.
- **`MessageListFolderState`:** has more on server, has remote folders, has unsynced folders, from folder metadata.
- **Active message parameter:** the `(uid, folder_id)` OR clause, so chunk-15 only passes the message in.
- **Debounced invalidation** on `MessageListRepository` change notifications (ML-VIEW-022).

The rows cover:

- single-account and single-folder classification (ML-VIEW-001);
- thread display (009);
- the has-remote-folders and not-synced-yet flags (018, 020);
- live updates while started, and no reload while stopped (022);
- showing the previous list at once after rotation (023);
- the defects the ViewModel fixes by design: unordered loads (028) and the listener leak (029).

## Stubs allowed

- Rendering is a plain debug list until chunk-08.
- Sort order is fixed at date, newest first, until chunk-13, behind the sort type from chunk-05.
- Unified and all-account scopes, and the threaded list: `TODO(chunk-07)`.
- Remembered positions: `TODO(chunk-15)`.

## Tests

- JVM tests of the data interface against fake account stores. The classification and flag rows (ML-VIEW-001, 018, 020) are `JVM (data)`: their UI effects are asserted by the rows that render them, in later chunks.
- Unit tests of the keyset queries: page boundaries and the `id` tie-break.
- e2e scenarios for the e2e rows, run against both lists.

## Done when

All 8 rows pass.
