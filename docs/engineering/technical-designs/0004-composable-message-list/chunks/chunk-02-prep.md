# chunk-02: Preparatory moves

**Kind:** prep · **Depends on:** - · **Rows:** none

## Goal

Remove the dependencies that would force the new module to reach into `legacy:*` or another module's `:internal` (ADR-0009). These are the preparatory changes in `../inventory/DECISIONS.md`. No behaviour changes.

## Scope

1. **`DefaultFolderProvider`:** move it out of `legacy/ui/legacy/.../ui/messagelist/`: the interface into `feature:mail:folder:api`, the implementation into `app-common`, so the new list and the host can resolve an account's default folder (ML-VIEW-024). Today it's bound in `MessageListUiDiModule.kt`; it's used by `MessageHomeActivity`, `MessageCompose` and the unread widget (callers corrected 2026-12-18 by the first workflow run).
2. **Drawer Koin include:** `MessageListUiDiModule.kt` includes `featureNavigationDrawerDropdownDiModule`. Move that include to the app wiring layer (`app-common`), so the list's DI module doesn't wire the drawer.
3. **Changelog `:internal` import:** `LegacyMessageListFragment` uses `RecentChangesContract` and `RecentChangesViewModel` from `feature:changelog:internal`, and `legacy:ui:legacy` depends on that module. Expose what the list needs (ML-CHROME-005/006) through `feature:changelog:api`.

## Tests

Existing tests pass. `LegacyDefaultFolderProviderTest` covers the fallback order, with `FakeOutboxFolderManager` shared from `feature:mail:folder:testing` (added by the maintainer after the first run).

## Done when

- Each item is a separate refactor commit or PR.
- Neither the list code in `legacy:ui:legacy` nor the new module needs the drawer or changelog `:internal` modules.
- `./gradlew build` passes.

## Open questions (maintainer decides)

None. `DefaultFolderProvider`'s target was decided 2026-12-18: an interface in `feature:mail:folder:api`, its implementation bound in `app-common` (`../inventory/DECISIONS.md`).

