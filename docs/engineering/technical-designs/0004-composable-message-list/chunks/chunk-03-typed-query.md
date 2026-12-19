# chunk-03: Typed query

**Kind:** prep · **Depends on:** - · **Rows:** none

## Goal

Replace `LocalMessageSearch`'s condition tree with the typed `MessageListQuery`, so the legacy list, the host, widgets, notifications and the new list share one query type. Follow section 1 of the data-layer design (`../data-layer.md`). The legacy list's behaviour doesn't change.

## Scope

The data-layer design, section 1, in its five PRs:

1. the `MessageListQueryScope` and `MessageListQuery` types in a new `feature:search:api` module, the new intent extra, and the fallback to the default list for a missing or undecodable search;
2. producers: `MessageHomeActivity`, notifications, widgets, compose;
3. consumers: both list fragments, the loaders, `NotificationOperations`;
4. the typed store API (`RetrieveMessageListOperations`, `RetrieveFolderOperations`, `LocalStore.searchForMessages`) and the typed count method for the drawer and widgets;
5. deleting `SearchConditionTreeNode`, `SqlWhereClause` and their tests.

There is no decoder for the old `search_bytes` format, and no adapter at the bridge.

## Tests

- Serializer round-trip tests, and fallback tests for a missing, old-format, garbage or empty extra.
- Unit tests for each typed store query, including the drawer and widget counts.
- The legacy list's e2e scenarios pass unchanged after each PR.

## Done when

- No production code uses `SearchConditionTreeNode` or `SqlWhereClause`.
- `./gradlew build` passes, and the legacy list's scenarios pass.

## Decided

- `MessageListQuery` and `MessageListQueryScope` live in a new KMP `feature:search:api` module, which the widgets, notifications, host and both lists depend on (maintainer, 2026-12-10).

