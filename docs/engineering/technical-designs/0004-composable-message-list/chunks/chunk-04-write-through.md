# chunk-04: Write-through

**Kind:** prep · **Depends on:** - · **Rows:** none

## Goal

Make the local database the single source of truth for the list and delete `MessageListCache`. Follow section 2 of the data-layer design (`../data-layer.md`). Failure handling stays as legacy does it: no rollback (`../inventory/POST-PARITY.md`).

## Scope

The data-layer design, section 2, in its five PRs:

1. the local-write repository (interface and storage port in `feature:mail:message:api`, logic in a new `feature:mail:message:internal`, storage adapter over `LocalStore` in `app-common`) on `Dispatchers.IO.limitedParallelism(1)`, with batched moves and deletes in one transaction and one change notification;
2. mark all as read locally first, with `PendingMarkAllAsRead` server-only (ML-OP-013);
3. dropping the flag overlay;
4. dropping suppression, with `syncFlagChanged` checking the deleted placeholder;
5. deleting `MessageListCache` and `CacheAwareMessageMapper`.

`MessagingController` keeps notifying through `MessageListRepository.notifyMessageListChanged`, and pending-command processing stays on its queue.

## Tests

- Unit tests per operation for ordering (star then unstar queues in that order), batching and a single change notification.
- The existing failure behaviour is unchanged: transient failures stay queued, permanent ones are dropped.
- The legacy list's e2e scenarios pass after each PR, in particular the timing rows in the data-layer design, section 7 (ML-OP-001/005/007/011/013, ML-SWIPE-007/010..013/018).

## Done when

- `MessageListCache` and `CacheAwareMessageMapper` are gone.
- `./gradlew build` passes, and the legacy list's scenarios pass.

## Decided

- No new code in `legacy:*`. Only the storage adapter in `app-common` touches legacy, so the global database replaces only the adapter (maintainer, 2026-12-10).

