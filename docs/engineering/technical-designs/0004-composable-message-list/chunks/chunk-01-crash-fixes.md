# chunk-01: Legacy crash fixes

**Kind:** legacy · **Depends on:** - · **Rows:** 1 (ML-HOST-017)

## Goal

Fix the T0a crashes in `../inventory/EXTERNAL-BUGS.md` in legacy code, before any rewrite chunk, so the differential scenarios can assert the fixed behaviour on both lists.

## Scope

- **ML-HOST-017** (owned here): in split view, opening a Drafts message leaves `displayMode` as `MESSAGE_LIST`, and the next message tap or reader close crashes. One cause, one fix, in `MessageHomeActivity`.
- **Reader hotkey crashes** (fixed here, but their rows are owned by chunk-25 because the list-side hotkey behaviour is implemented there):
  - 'm'/'y' on an account that can't move or copy (ML-KEY-006/007);
  - 'g'/'z' on an Outbox message (ML-KEY-007);
  - 'd', 'a', 'f', 'z' right after opening a message, and any reader hotkey before the reader is resumed (ML-KEY-006/007/008).

  The fix makes the hotkeys skip actions the reader menu would hide or can't run yet. chunk-25's scenarios assert it.

- **Promoted T0b defects** (maintainer 2026-12-11; fixed here because they derail other scenarios, rows owned elsewhere):

  - the host losing its current account in unified folders after recreation or Back from a thread display: Back leaves the app (ML-HOST-018) and the drawer highlights a single account (ML-HOST-019); one cause in `MessageHomeActivity`, rows owned by chunk-26;
  - the display-settings relaunch landing in the Unified Inbox or default folder instead of the current folder (ML-ROW-039), row owned by chunk-24.

## Out of scope

The other T0b defects in `EXTERNAL-BUGS.md`. They are plumbed through as-is by the chunks that own their rows.

## Tests

- An e2e scenario for ML-HOST-017 that asserts the fixed behaviour on the legacy list. It runs again against the new list in chunk-26.
- Regression tests at the lowest layer that reproduces each reader crash (JVM where the reader allows it, otherwise e2e).

## Done when

- Each crash listed above has an issue, a fix, and a test that fails before the fix.
- `EXTERNAL-BUGS.md` links the issues.

## Open questions (maintainer decides)

- One PR per crash, or one PR for the reader hotkeys plus one for ML-HOST-017? Recommendation: two PRs, since the causes are in different classes.

