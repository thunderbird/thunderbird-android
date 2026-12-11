# Message List Data Layer

An implementation design for the rewrite in technical design 0004, kept with the inventory and chunks it feeds. It isn't a numbered technical design.

- Issue: [#12063](https://github.com/thunderbird/thunderbird-android/issues/12063)
- RFC: [RFC 0010: Composable Message List](https://github.com/thunderbird/thunderbird-android/pull/12032)
- Parent design: Composable Message List (0004), with the AI Rewrite Workflow (0005)
- Status: **Accepted**

## Summary

How the Compose message list gets its data:

- a typed query replaces `LocalMessageSearch`'s condition tree;
- the local database becomes the single source of truth;
- a Paging3 source pages across the per-account databases and reproduces the legacy sort orders.

Two preparatory chunks (the typed query and write-through, chunk-03 and chunk-04) come before the rewrite. The only schema change is two indexes.

Chunks 03, 04, 06 and 07 (`chunks/`) are cut from this design. Settled inputs are in `inventory/DECISIONS.md`.

## Current State

**Query.** `LocalMessageSearch` (`feature/search/impl-legacy`) wraps a `SearchConditionTreeNode`, which `SqlWhereClause` turns into SQL.

- Production builds only eight shapes:
  - one account and folder;
  - a unified folder role;
  - a thread;
  - new messages;
  - a manual text search over six fields, including full text;
  - the drawer count query;
  - per-folder counts;
  - legacy `INTEGRATE` blobs, which can only arrive by decoding.
- No searches are persisted. Notification and widget `PendingIntent`s carry the search as JSON (`search_bytes`). After an update, `MY_PACKAGE_REPLACED` starts the app and `Core.init` re-posts every new-mail notification with fresh intents (`Core.kt:44,90`). Widget intents are rebuilt on each widget update. Launcher shortcuts carry only an action and extras.
- There are about 45 call sites in 12 modules, and 13 test files.

**Load path.** `MessageListLoader` → `DefaultMessageListRepository` (with the `MessageListCache` overlay) → `RetrieveMessageListOperations`.

- Each account is queried in turn with no `LIMIT`. The rows are merged and re-sorted in memory (`MessageListLoader.kt:201-265`); the SQL `ORDER BY` only pre-orders.
- Every change notification reloads everything, with no debounce.
- Thread rows come from a `GROUP BY threads.root` aggregate over every live message in the account, with an arbitrary representative row when dates tie.

**Writes.** `MessagingController` already writes the database before queuing the server command, for flags, move, copy, archive, delete, empty trash or spam, and move to Drafts. Mark all as read is the exception: its local write happens inside the pending command.

- Every action hops onto the one controller thread, which it shares with sync and send. `MessageListCache` (`legacy/core/.../mailstore/MessageListCache.kt`) papers over that delay with an in-memory flag overlay and hidden-message set.
- The cache leaks: `moveOrCopyMessageSynchronous` and `deleteMessagesSynchronous` return early without unhiding, and a failed flag write never clears its overlay.
- A pending command that fails permanently is dropped with no rollback (TODO at `MessagingController.kt:750`).

**Schema** (per account, version 92, `StoreSchemaDefinition.java`):

- Sender and recipients are packed strings: `address[;\u0001personal]` entries joined by `,\u0001` (`Address.kt:237`).
- The only ordering index is `msg_folder_id_deleted_date(folder_id, deleted, internal_date)`.
- Folder roles (Sent, Drafts, Outbox) live in account config, not the database.

## Proposed Design

### Decisions this design rests on

Maintainer, 2026-12-10:

1. **Typed query cleanup before the rewrite:** remove `SearchConditionTreeNode` and `SqlWhereClause`, and reduce `LocalMessageSearch` to a typed query that both the legacy and new lists use. This replaces the bridge adapter in `DECISIONS.md`, and pulls the post-parity item "remove the legacy search SQL builder" forward.
2. **Write-through before the rewrite:** the database is the source of truth, ViewModel state is derived from the database, and `MessagingController` is only a requery trigger. `MessageListCache` is deleted. Failure handling stays as legacy does it: no rollback, with the next sync reconciling. Rollback is post-parity work.
3. **Pagination with Paging3** (Decision B), across the per-account databases.
4. **Subject sorts with `COLLATE LOCALIZED`:** Android's ICU collator at primary strength (`external/sqlite` `android/sqlite3_android.cpp:450`, present since API 24), so case- and accent-insensitive and locale-aware. An accepted difference from legacy's code-point `CASE_INSENSITIVE_ORDER`.
5. **Sender sorts by a name extracted in SQL** for the parity round. Contact-resolved names are an accepted difference: sorting on a Kotlin scalar function means a JNI call per matching row on every page, and an in-memory sort defeats paging.
6. **`LOCALIZED` uses the device locale** that the database opens with, even when the app language differs (`AppLanguageManager`), for the parity round.

### 1. Typed query (chunk-03)

A KMP type in a new `feature:search:api` module (next to `feature:search:impl-legacy`) that the host, the legacy list, widgets, notifications and the new list share. The scope is named `MessageListQueryScope` to avoid confusion with the new-state list's Compose `MessageListScope`:

```kotlin
sealed interface MessageListQueryScope {
    data class Folder(val accountId: AccountId, val folderId: Long) : MessageListQueryScope
    data class Unified(val role: FolderRole) : MessageListQueryScope
    data class Thread(val accountId: AccountId, val threadRootId: Long) : MessageListQueryScope
    data class NewMessages(val accountId: AccountId) : MessageListQueryScope
    data class AllAccounts(val accountId: AccountId? = null) : MessageListQueryScope // manual search only
}

data class MessageListQuery(
    val scope: MessageListQueryScope,
    val text: String? = null, // manual search: sender, to, cc, bcc, subject, or full text
)
```

- `isManualSearch` becomes `text != null`, and `remoteSearchArguments` becomes `text`, which removes the "TODO THIS HAS TO GO" hack.
- The scope keeps the optional single folder of a folder-scoped search (`Folder` with `text`).
- Multi-folder searches are dropped: `addAllowedFolder` ANDs equalities, so they never matched anything.
- The drawer and widget counts get a dedicated typed method on `MessageStore`, for example `getCounts(excludeFolderIds, includeFolderId, visibleOnly)`, instead of shape F.
- **Transport:** a new intent extra holds the new serialized type. There's no decoder for the old `search_bytes` format, since notifications are re-posted on update and widget intents refresh. A missing or undecodable search falls back to the default list instead of crashing (`MessageHomeActivity.kt:608-620` handles only `null` today), which covers the rare stale tap.
- **Storage:** typed per-shape queries in `RetrieveMessageListOperations` and `RetrieveFolderOperations`. Columns are table-qualified. The `addPrefixToSelection` helper (`RetrieveMessageListOperations.kt:70`) moves into `legacy/storage`. `LocalStore.searchForMessages` becomes a direct `threads.root = ?` query.
- **PR sequence:**
  1. the new type, the new intent extra and the decode fallback;
  2. producers: `MessageHomeActivity`, notifications, widgets, compose;
  3. consumers: both list fragments, the loaders, `NotificationOperations`;
  4. the store API and counts;
  5. delete the tree, `SqlWhereClause` and their tests.

  The legacy list's behaviour must not change; its inventory scenarios are the regression check.

### 2. Write-through (chunk-04)

- **Local writes through the repository:** each operation's local part (database write, queuing the pending command, the change notification) moves into a repository that runs on `Dispatchers.IO.limitedParallelism(1)`, not on the shared controller thread. An action then reaches the database without waiting behind sync or send. A parallelism of 1 keeps actions in order, so pending commands are queued in the order the user acted (star then unstar must not swap). Both lists call this path through the controller's existing methods. Pending-command processing stays on the controller queue.
- **Modules:** the repository interface and its storage port are in `feature:mail:message:api`, which `legacy:core` can depend on. The repository's logic (ordering, batching, notification) is in a new `feature:mail:message:internal`. The storage port's implementation is a thin adapter over `LocalStore` in `app-common`, like `DefaultLegacyAccountRepository`. No new code goes into `legacy:*`, and the global database (RFC 0007) replaces only the adapter.
- **Batched writes:** a move or delete of N messages is one transaction with one change notification, so the list never shows a half-moved set.
- **Mark all as read** writes locally first. `PendingMarkAllAsRead` becomes server-only.
- **Removals:** first the flag overlay, then suppression, then `MessageListCache` and `CacheAwareMessageMapper`. `syncFlagChanged` (`MessagingController.kt:2932`) checks the deleted placeholder instead of `isMessageSuppressed`.
- **Failure handling, unchanged from legacy:** transient failures stay queued and are retried. A permanent failure or unexpected exception drops the command without rollback (`MessagingController.kt:750-802`), and the next folder sync reconciles flags and deletions from the server. One existing gap remains: a dropped move leaves the source as a deleted placeholder, so the message can stay hidden locally. Rollback is in `POST-PARITY.md`.
- **Requery trigger:** `MessagingController` keeps notifying through `MessageListRepository.notifyMessageListChanged`. The new list's data source listens and debounces.
- **PR sequence** (refined from the survey):
  1. the local-write path and batched moves;
  2. mark all as read locally first;
  3. drop the flag overlay;
  4. drop suppression;
  5. delete the cache.

  Each PR is checked against the legacy list's inventory scenarios. Rows whose timing depends on the write are noted under Inventory impact.

### 3. Data interface (chunk-06)

- **`MessageListDataSource`**, in the new module's `commonMain` `:api`:
  - `pagingData(query, sort, overrides, activeMessage): Flow<PagingData<MessageListItem>>`;
  - `folderState(query): Flow<MessageListFolderState>`;
  - `changes(): Flow<Unit>`.
- **Modules:** the implementation, including the paging source and the cross-account merge (section 4), is in the new list's `:internal`, coded against a `MessageListStore` port for per-account typed queries and folder metadata. The port's implementation is a thin adapter in `app-common` over new typed paging methods on `MessageStore` in `legacy/storage`. The SQL stays in legacy storage until the global database (RFC 0007), which then replaces only the adapter. The new module never sees legacy types.
- **`MessageListFolderState`** replaces the loader's per-load flags with a flow computed from folder metadata, not from a message load:
  - `hasMoreOnServer` (single non-local folder, from `more_messages`);
  - `hasRemoteFolders`;
  - `hasUnsyncedFolders`.
- **The active message** stays in the list even when it doesn't match (ML-VIEW-011), through the same `(uid, folder_id)` OR clause legacy uses (`MessageListLoader.kt:130-166`), passed as a parameter.
- **Debounce:** change notifications are debounced before they invalidate the paging source, which is the decided debounce fix. The interval is a tuning constant, measured with the perf harness.

### 4. Paging source (chunk-07)

- **Paging3** `paging-common`, the KMP-compatible 3.4+. It's a new dependency, decided under Decision B. Custom pagination is the fallback only if Paging3 can't merge across databases.
- **Keyset per account:** each account query pages with `WHERE (sort key, tie-breaks) after cursor ORDER BY … LIMIT n`.
  - Mixed directions (the `id` tie-break is always descending) need expanded predicates, not row values.
  - Single-account scopes (folder, thread, new messages, account-scoped search) are one query per page.
- **Cross-account merge** (unified folders, all-account search): a k-way merge in Kotlin over per-account pages. The page key holds one cursor per account.
  - The merge comparator must match the SQL order exactly. Numeric keys are trivial.
  - `LOCALIZED` text keys compare with an ICU collator at primary strength for the database's locale, through a platform interface (KMP conventions).
  - Cross-account ties, which legacy leaves arbitrary (ML-SORT-007), break by a stable account order.
- **Refresh:** `getRefreshKey` returns the key of the item at the anchor position, so a refresh after invalidation keeps the scroll position.
- **Remembered positions** (ML-SORT-014..016, at most 3 messages): the read or starred value is replaced at query time, for example `CASE WHEN id IN (…) THEN ? ELSE read END`, both in the sort key and in the merge comparator.
- **Threads:** the aggregate stays a query-time `GROUP BY`, restricted by the scope filter first. The representative row becomes deterministic (newest date, then highest ID), so keysets are stable across pages. Per-page cost is O(live messages in scope). This is a potential performance hotspot, to be considered with the rest of the list's performance work; this design adds no mitigation.
- **Page sizes** are tuning constants, measured with the perf harness.

### 5. Sort keys under paging

|    Sort     |                              SQL key, then tie-breaks                              |                   Index                   |                    Difference from legacy                     |
|-------------|------------------------------------------------------------------------------------|-------------------------------------------|---------------------------------------------------------------|
| Date        | `date`, `id` desc                                                                  | new `msg_list_date`                       | none                                                          |
| Arrival     | `internal_date`, `id` desc                                                         | new `msg_list_internal_date`              | none                                                          |
| Subject     | `COALESCE(subject, '') COLLATE LOCALIZED`, date in its stored direction, `id` desc | none: the collation depends on the locale | accepted: locale-aware, ignores case and accents (decision 4) |
| Sender      | extracted name `COLLATE LOCALIZED`, date, `id` desc                                | none                                      | accepted: see below (decision 5)                              |
| Read/unread | effective `read` (with overrides), date, `id` desc                                 | none                                      | none                                                          |
| Star        | effective `flagged`, inverted, date, `id` desc                                     | none                                      | none                                                          |
| Attachments | `attachment_count > 0`, inverted, date, `id` desc                                  | none                                      | none                                                          |
| Threaded    | the same keys over the thread aggregates and representative row                    | none                                      | representative row deterministic (was arbitrary)              |

**The extracted Sender name.** Take the first entry of `sender_list`, or of `to_list` when the row's folder is the account's Sent, Drafts or Outbox (`CASE WHEN folder_id IN (?, ?, ?)`, IDs from account config). Use its personal part if present, otherwise the address:

```sql
CASE WHEN instr(e, ';' || char(1)) > 0 THEN substr(e, instr(e, ';' || char(1)) + 2) ELSE e END
-- e = substr(list, 1, instr(list || ',' || char(1), ',' || char(1)) - 1)
```

It differs from legacy in:

- contact-resolved names;
- the spoof heuristic;
- the localised "Unknown sender" and "To:" strings (empty lists sort as `''`);
- later recipients in Sent, Drafts and Outbox;
- backslash-escaped quotes in names.

The empty-list difference also shows in unified lists, where legacy sorts outgoing rows under "To: …".

### 6. Schema changes

All schema changes, settled now (migration 93):

- `CREATE INDEX msg_list_date ON messages(folder_id, deleted, date, id)`
- `CREATE INDEX msg_list_internal_date ON messages(folder_id, deleted, internal_date, id)`, replacing `msg_folder_id_deleted_date(folder_id, deleted, internal_date)`. The old index is a prefix of the new one, so SQLite can serve every query that used it from the new one, and keeping both would only cost writes and space. It's used only implicitly, by queries that filter by folder and order by arrival. `empty = 0` is checked per row, which is cheap because placeholders are rare.
- Mirrored in `dbCreateDatabaseFromScratch`, with a `MigrationTo93Test`. The global-database importer needs no entry, since indexes aren't data.
- Index builds are O(n log n) inside the upgrade transaction: seconds for 10⁵ rows, with no per-row Kotlin loop.

Considered and rejected:

- `subject_sort` / `sender_sort` columns: they need a per-row backfill, and are superseded by decisions 4 and 5.
- A contacts table: it brings contact data into the mail database, and still can't build the all-recipients key.
- Stored thread aggregates: high risk under moves and re-rooting, and RFC 0007 rebuilds threads anyway.
- An account-wide index for unified lists: SQLite can't use it with `folder_id IN (…)` ordering.

### 7. Inventory impact

Applied (maintainer accepted, 2026-12-10):

- **ML-SORT-007 and ML-VIEW-014:** the Subject collation and the Sender key are split into the `accepted-difference` rows ML-SORT-018 and ML-SORT-019, with the differences above.
- **ML-SORT-017:** the deterministic representative row.
- **ML-OP-013:** mark all as read becomes immediate, not delayed behind earlier queued commands.
- **Timing rows:** removal "at once" and swipe rows (ML-OP-001/005/007/011, ML-SWIPE-007/010..013/018) now depend on the fast write path rather than the cache. Their scenarios stay the same and must pass on both lists after each write-through PR.

### 8. Chunk impact

- **Two new prep chunks after chunk-02:** chunk-03 "Typed query" (section 1) and chunk-04 "Write-through" (section 2). Both change legacy code and are tested against the legacy list's scenarios. Later chunks are renumbered by two.
- **chunk-06 (data interface):** `MessageListDataSource`, folder state, single-account typed paging queries, debounced invalidation (ML-VIEW-001, 009, 018, 020, 022, 023, 028, 029).
- **chunk-07 (paging source):** the cross-account merge, refresh keys, the override hook, the thread aggregate query, migration 93 (ML-VIEW-010, 012, 016). Chunks 08 and 10 build on it, so every rewrite chunk sees unified and threaded lists.
- **chunk-13 and chunk-15** use the sort keys and override hook above.

## Migration and Rollout

The prep chunks ship on `main` without a flag, as refactors whose legacy-list scenarios must pass unchanged, apart from the inventory rows listed above. Migration 93 ships with the first release that contains chunk-07. The paging data source is behind the rewrite's feature flag, with the rest of the new list.

## Testing and Verification

- **Typed query:** serializer round-trip tests, and fallback tests for a missing, old-format, garbage or empty extra.
- **Write-through:** tests per operation for ordering, batching and a single notification; the existing failure behaviour is unchanged.
- **Paging source:** unit tests against fake account stores: merge order equals a reference sort, page boundaries, overrides, refresh keys, and ties across accounts.
- **Migration 93:** `MigrationTo93Test`, plus `StoreSchemaDefinitionTest`'s fresh-versus-migrated comparison.
- **Performance:** measured with the rest of the list's performance work. Threaded paging is the known hotspot.

## Open Technical Questions (maintainer decides)

None open.
