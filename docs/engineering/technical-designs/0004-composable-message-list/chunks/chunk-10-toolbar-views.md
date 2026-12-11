# chunk-10: Toolbar title, list types and empty states

**Kind:** rewrite · **Depends on:** chunk-07, chunk-08 · **Rows:** 11

## Goal

Make the list say what it shows: toolbar title and subtitle per list type, the empty and error states, and the host interactions tied to them.

## Scope

- **Title and subtitle:** unified titles by role (ML-VIEW-003), the title priority for other lists (004), subtitle with the account name (005), when the title is set (006, host-owned), thread subject title (007).
- **Thread display:** a thread that loads empty triggers Back (008). ML-VIEW-027 is T0b, `JVM (bridge)`: the list keeps calling `goBack()`, with a check that it does, and no e2e scenario.
- **Empty and error states:** the empty state and its text variants (019), the Folder not found error screen (002), and the stale folder name after a rename, which is fixed (026, `accepted-difference`: assert the updated title).
- **Host:** the default folder opened for an account (ML-VIEW-024).

New-state composables: the shell's title logic is evidence only; the error layout is a plain Compose rewrite of the XML error screen.

## Builds on

chunk-08's reply/forward prefix stripping, for the thread title (ML-VIEW-007).

## Stubs allowed

- 'Search results' title and 'No results' empty state: chunk-11 (ML-VIEW-031, 032). The 'Pull down to sync' hint: chunk-12 (ML-REFRESH-016). Title after a server query: chunk-22 (ML-SEARCH-006). None of this chunk's rows asserts them.

## Tests

- e2e for the 10 e2e rows; one JVM bridge check for ML-VIEW-027.
- The Folder not found select-all crash fix (ML-VIEW-025) is tested in chunk-16, with Select all.
- Thread rows (007, 008) are opened by launching the host with a thread search, since row taps arrive in chunk-14.

## Done when

- Every list type chunks 06 and 07 load has a title, subtitle and empty state.

## Open questions (maintainer decides)

- ML-VIEW-024: can an account with no Inbox, default folder or Outbox occur? Not checked on device. Recommendation: keep the throw as legacy does, and decide after the host scenarios.

