# chunk-23: In-app notifications and list item identity

**Kind:** rewrite · **Depends on:** chunk-12, chunk-15, chunk-16 · **Rows:** 11 (ML-ROW-033, 035, ML-VIEW-030, ML-MENU-010, ML-NOTIF-001 to 007)

## Goal

Host the in-app notifications in the new list (banner, inline banner item and snackbar) and run the post-load authentication check, all behind `display_in_app_notifications`. The banner item type exists from chunk-05, with a stub UI; this chunk gives it its real UI and asserts list item identity across messages, footer and banner.

## Scope

- **Banner and inline item:** the global banner overlay with list padding that follows its height (ML-NOTIF-001, port); the inline banner list as the first item on every load, with the empty state and footer (ML-NOTIF-002, ML-ROW-033, both port). Port starts from `MessageListPage` and `InAppNotificationScaffold`; the new-state page hosts banners above the list, but the rows say first list item, so follow the rows.
- **Filtering and actions:** only the list's accounts, never "sent folder not found" or account-less notifications (ML-NOTIF-003, ML-ROW-033); inline actions open server settings or the error notifications dialog (ML-NOTIF-005). Wire the incoming/outgoing actions, which the new-state page doesn't forward.
- **Snackbar:** durations and action button (ML-NOTIF-004, port).
- **Auth check:** after every load, per account in the list (ML-VIEW-030).
- **Item identity:** rows keep identity by unique message ID, and the banner and footer items keep theirs (ML-ROW-035, port, animation: assert start and end states only).
- **bug-port:** banner action does nothing (ML-NOTIF-006); snackbar action only dismisses (ML-NOTIF-007); Select all on an empty list that still has a banner or footer starts selection mode titled '0 selected' (ML-MENU-010).
- **Dialogs to Compose:** the error notifications dialog, using `AlertDialog` from `components/ui/bolt`.
- No accepted-difference or T0b rows.

## Builds on

- chunk-08: item rendering and the load that the banner item joins.
- chunk-10: empty state and the load that triggers the auth check.
- chunk-12: the footer item.
- chunk-15 and chunk-16: active-message scroll and Select all, which must account for the banner item.

## Stubs allowed

- FAB dodging a snackbar (ML-CHROME-003): `TODO(chunk-24)`.
- Position-based logic in earlier chunks (active-message scroll in chunk-15, the Select all guard ML-SEL-005 in chunk-16) already runs over the typed item list from chunk-05, so the banner shifts nothing they haven't accounted for. Add a test per consumer with the banner present.

## Tests

- e2e scenarios for all 11 rows with the flag on (Thunderbird debug build); ML-VIEW-030 needs an account with missing credentials and an XOAUTH2 account without OAuth state.
- JVM UI tests for banner placement, the empty-state coexistence and the filter.
- For ML-NOTIF-006 and 007, assert the defect.

## Done when

All 11 rows pass with the flag on, and nothing is added to the list with the flag off.

## Open questions (maintainer decides)

- ML-NOTIF-004: no production in-app notification uses the snackbar style (device check 2026-12-10, `../inventory/DEVICE-CHECKS.md`), so its e2e scenario needs a test-only notification. Recommendation: keep the row and drive it from a fake notification in the test.

