# chunk-11: Sort order, persistence and sort menu

**Kind:** rewrite · **Depends on:** chunk-05, chunk-06, chunk-09 · **Rows:** 15

## Goal

Sort the list the way legacy does, pick the sort per account or globally, persist it, and offer the Sort by… menu with its toast.

## Scope

- **Sort selection:** the default (ML-SORT-001, port: reuse the `GetSortCriteriaPerAccount` and default-criteria use cases), choosing per-account or global criteria by the number of accounts the list resolves to (002).
- **Order produced:** each type's order, the multi-account merge and the id tie-break (007), the date tie-break for the other types (008), thread aggregates (017), and the cross-reference rows ML-VIEW-013 and 014, which add nothing to 007/008 beyond e2e cases. ML-VIEW-015 is chunk-13, with the remembered positions.
- **Changing sort:** menu mapping (ML-MENU-007), choosing a type or re-picking to reverse (004, 005), remembered directions, toast text for 14 orders (006).
- **Persistence:** single-account to the account, multi-account to global settings (009, 010). ML-SORT-011 (global persistence loses other types' directions) is T0b, `JVM (bridge)`: check the calls only.
- **Menu:** the Sort by… submenu with a `• ` marker (003). The new-state Compose menu is not reused, because the spec is a 7-item submenu; build it in the shell as hoisted toolbar state. Its position in the toolbar is ML-MENU-002 (chunk-22).

Implement the order in chunk-05's paging source, through its sort hook, not over a loaded list. The Sender sort by displayed name is the hardest case; follow the data-layer design, and escalate any schema change.

## Builds on

chunk-06's correspondent name resolution for the Sender sort (007).

## Stubs allowed

- Cycle and reverse hotkeys (ML-KEY-016/017): `TODO(chunk-23)`. The toast is shared.
- Remembered sort positions for Read/unread and Star (ML-SORT-014..016): `TODO(chunk-13)`.
- Sender sort uses chunk-06's names for Sent, Drafts and Outbox.

## Tests

- e2e for 14 rows; ML-SORT-006 is parameterised over 7 types x 2 directions and needs a driver that sees toasts.
- Sort orders can also be unit-tested against a fake data source.

## Done when

- A sort change reloads the list and moves the `•` marker, and survives restart per account.

## Open questions

- The toast is a platform effect in a KMP module. Recommendation: an effect handled by the shell fragment.

