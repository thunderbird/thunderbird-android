# chunk-03: Typed query

**Kind:** prep · **Depends on:** - · **Rows:** none

## Goal

Replace `LocalMessageSearch`'s condition tree with the typed `MessageListQuery`, so the legacy list, the host, widgets, notifications and the new list share one query type. Follow section 1 of design 0006 (`../../0006-message-list-data-layer.md`). The legacy list's behaviour doesn't change.

## Scope

Design 0006, section 1, in its five PRs:

1. the `MessageListScope` and `MessageListQuery` types, the new intent extra, and the fallback to the default list for a missing or undecodable search;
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

## Open questions (maintainer decides)

- Target module for `MessageListQuery`. Recommendation: a new `feature:search:api` next to `feature:search:impl-legacy`, which the widgets, notifications, host and both lists can depend on.

