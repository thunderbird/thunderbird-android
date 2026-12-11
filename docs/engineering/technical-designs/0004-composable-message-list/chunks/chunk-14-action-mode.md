# chunk-14: ActionMode menu, capability checks and select all

**Kind:** rewrite · **Depends on:** chunk-12 · **Rows:** 6

## Goal

Decide which ActionMode items are shown for the current selection and list, declare the menu in the legacy order, and implement Select all in both the ActionMode and the overflow menu. This chunk also implements the read-only capability half of the commands interface (can move, can copy, archive and spam folders). Choosing the actions is later chunks' work.

## Scope

- **Menu declaration:** ML-SEL-018 (item order, icon vs overflow, Move to Drafts hidden by default). The ViewModel owns the menu state and the shell renders it.
- **Visibility:** ML-SEL-008 (single account: copy, move, archive, spam, Outbox cases, applied once when the mode starts), ML-SEL-009 (unified or multi-account, recomputed on invalidate). The read/unread and star/unstar choice (ML-SEL-006) is chunk-15, with the flag commands.
- **Select all:** ML-SEL-005 (ActionMode item, shown only while not everything is selected) and ML-MENU-009 (overflow item in every list type, starts selection mode, title 'N selected', does nothing on a list with no items).
- **Error state:** ML-VIEW-025 (`accepted-difference`): Select all in the Folder not found state (chunk-08) must not crash; assert the fixed behaviour.
- The Select all defect with a banner or footer on an empty list (ML-MENU-010) is chunk-21, where the banner exists.

## Builds on

chunk-12: selection state and ActionMode start/end. chunk-03's commands interface, whose capability half is implemented here (bridged in `app-common`); refusal, toasts and unsynced checks (ML-OP-008) stay in chunk-15.

## Stubs allowed

- Position logic (scroll targets, selectable counts) runs over chunk-03's typed item list, and must treat footer and banner items as non-message items even while their UI is a stub.

- Choosing archive, move, copy, move to Drafts: `TODO(chunk-15)` (ML-SEL-007); delete and spam: `TODO(chunk-16)` (ML-SEL-023).

- Mark read/unread and star/unstar actions: `TODO(chunk-15)`; only which item shows is built here.

- Other overflow items (mark all as read, empty, expunge, send): `TODO(chunk-17)`; menu layout `TODO(chunk-22)`.

## Tests

e2e, with ML-SEL-008 parameterised per account type and folder. Add JVM ViewModel tests for the visibility rules against a fake capability provider.

## Done when

Menu items match the legacy list for every list type and account type in the rows. The overflow Select all works in every list type, including the Folder not found error state.

