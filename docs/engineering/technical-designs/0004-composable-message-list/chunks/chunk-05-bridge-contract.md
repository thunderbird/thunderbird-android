# chunk-05: Module, flag, bridge contract and Fragment shell

**Kind:** contract · **Depends on:** chunk-02, chunk-03 · **Rows:** 5 (ML-HOST-004, 010, 011, 012, 014)

## Goal

Create the skeleton that every later chunk fills in: the new KMP module, the feature flag, and a Fragment shell that implements `MessageListFragmentBridgeContract`, so `MessageHomeActivity` can host the new list unchanged. No list behaviour yet.

## Scope

- **Module:** a new KMP feature module split into `:api` and `:internal` (ADR-0009), with new code in `commonMain` where possible. It is not a conversion of `feature:mail:message:list`.
- **Feature flag:** a new flag, off by default, that makes the host create the new Fragment instead of `LegacyMessageListFragment`.
- **Fragment shell:** implements the bridge interface for every member that ML-HOST-001..016 describe. It renders toolbar state hoisted into the ViewModel (menu, ActionMode, SearchView) on the host's View toolbar.
- **ViewModel skeleton:** a `BaseViewModel` (`core:ui:contract`) with empty state, event and effect types, ready for slices, and `SavedStateHandle` injected by Koin. Follow the KMP conventions in `../inventory/DECISIONS.md`.
- **Common types:** message reference (account plus message ID) and sort type and direction, mapped at the bridge.
- **List item types:** a sealed item type for everything the list shows: message row, footer and in-app notification banner. Each has a stable key (message items keyed by account plus local database ID, so unified rows with the same local ID stay distinct; never by the server UID, which repeats across folders and accounts and crashes the new-state list, ML-ROW-036) and a content type, so later chunks build the `LazyColumn` keys and position logic on the final shape. Footer and banner items render as empty stubs until chunk-12 and chunk-23.
- **Interfaces with no implementation yet:**
  - the data interface (chunk-06);
  - the fire-and-forget commands interface for mutations and capability checks (capability half in chunk-16, mutations in chunks 17 to 19);
  - the reader paging interface (ML-HOST-003, chunk-15).
- **Owned rows:** the five unit-level contract rows: active state (ML-HOST-004), search view (010), finishActionMode (011), hotkey commands (012) and ActionMode start (014). They are covered by unit tests of the shell against a fake host.

## Stubs allowed

Every bridge member may be a no-op, or forward to an unimplemented ViewModel event, marked with the chunk that owns the effect (for example `TODO(chunk-14)` for selection, `TODO(chunk-25)` for hotkeys).

## Tests

- Unit tests for the five owned rows.
- A smoke test that, with the flag on, `MessageHomeActivity` creates the new Fragment and survives rotation.

## Done when

- The module builds for the JVM and Android targets, and detekt, Konsist and the ADR-0009 boundary checks pass.
- With the flag off, nothing changes.

## Open questions (maintainer decides)

- Module name and path. Recommendation: `feature:mail:message:list` stays as it is; the new module sits next to it with a distinct name chosen at implementation.

