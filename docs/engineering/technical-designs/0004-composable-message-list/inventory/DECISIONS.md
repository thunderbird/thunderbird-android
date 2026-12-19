# Decisions for the message list rewrite

Decisions a maintainer has made for the Compose rewrite of `LegacyMessageListFragment` ([RFC 0010](https://github.com/thunderbird/thunderbird-android/pull/12032), technical design 0004). Treat them as settled unless a maintainer reopens them. Open questions live in the design docs. Decisions about single rows are in those rows' `notes`, and this file's history is in git.

## Architecture

- **Module:** a new KMP module, not a conversion of `feature:mail:message:list`. All new code lives outside `legacy:*`, including the Fragment shell.
- **Toolbar:** keep `MessageHomeActivity`'s View toolbar. Toolbar state is hoisted into the screen's ViewModel, and a Fragment shell renders it (menu, ActionMode, SearchView).
- **UI architecture:** a plain state/event/effect ViewModel (`BaseViewModel` in `core:ui:contract`), with slices, not a state machine.
- **Reuse of the new-state list (Decision A):** design doc 0004's option 2. The state machine is replaced, and the new-state UI and standalone use cases are ported. Per-row rules are in `TRIAGE.md`.
- **New-state fragment removed from `main`** (maintainer, 2026-12-11): `MessageListFragment`, `MessageListFragmentFactory` and their wiring in `UiDiModule` are deleted for an unrelated refactor. The rest of `feature:mail:message:list` stays and is still the source for `port` rows. No row ports from the fragment; rows that cite it treat it as a legacy fork that isn't reused, and line references stay pinned to `90c4acceb1`.
- **Data cut:** keep `MessageListRepository`, and replace the loader, mapper and LiveData with a typed common interface bridged in `app-common`.
- **Data layer:** the data-layer design (`../data-layer.md`), accepted 2026-12-10.
  - **Query type:** a typed `MessageListQuery` (scope + text) replaces `LocalMessageSearch`'s condition tree before the rewrite (chunk-03), for the legacy list, the host and the new list alike. `SearchConditionTreeNode` and `SqlWhereClause` are deleted. There's no bridge adapter and no decoder for the old intent format.
  - **Write-through:** the database is the source of truth, and `MessageListCache` is deleted before the rewrite (chunk-04). Failure handling stays as legacy does it; rollback is post-parity.
- **Design doc 0004's open decisions** are settled on its recommended options (maintainer, 2026-12-10). A is option 2, as above. B is pagination with Paging3. C is behind a feature flag on `main`, with stacked PRs.
- **Pagination (Decision B):** Paging3 (the KMP-compatible 3.4+) with a custom `PagingSource` across account databases. Custom pagination is the fallback only if Paging3 can't be made to work across databases. Pagination reproduces the in-memory sort orders (ML-SORT-007, ML-SORT-014..017, ML-VIEW-014), except Subject (`COLLATE LOCALIZED`, ML-SORT-018) and Sender (name extracted in SQL, ML-SORT-019), which are accepted differences. The only schema change is two indexes (migration 93).
- **Commands:** one fire-and-forget interface for mutations and capability checks.
- **Progress:**
  - The ViewModel tracks completion of a pull-to-refresh it triggered. It passes per-request listeners to the sync calls (`checkMail`, `synchronizeFolder`) and wraps them in a `callbackFlow`, as the drawer's `SyncAccount`/`SyncAllAccounts` do, but it also reports failures.
  - Other sync and remote-search progress is relayed by the shell.
- **Dialogs:** every dialog the list shows moves to Compose:
  - the five confirmations, using `AlertDialog` from `components/ui/bolt`;
  - archive setup, ported from the new-state list;
  - the error notifications dialog.

  The folder picker (`ChooseFolderActivity`) is an Activity and stays.

- **Common types:** new types for message references and sort, mapped at the bridge.

- **Reader paging** (`MessageViewContainerFragment` swiping through the list's data): assume it stays, behind a small interface. Whether it's worth the cost is a product question (RFC open question).

- **Preparatory changes first:** move `DefaultFolderProvider`, the drawer Koin include, and the changelog `:internal` import (chunk-02); then the typed query and write-through (chunk-03, chunk-04).

  - `DefaultFolderProvider` becomes an interface in `feature:mail:folder:api`, with its implementation (it needs `LegacyAccountManager`) bound in `app-common` (maintainer, 2026-12-18).
- **New module name** (maintainer, 2026-12-18): the new list is a new module with its own name, not `feature:mail:message:list` or a module nested in it, to avoid conflicts with the new-state code that is still the source for `port` rows. The name is chosen in chunk-05.
- **Where the work lands** (maintainer, 2026-12-18; rough, per chunk group):

  | Chunks  |                                                                                                                  Modules                                                                                                                  |
  |---------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
  | 02      | `feature:mail:folder:api`, `feature:changelog:api`/`:internal`, `app-common`; call sites in `legacy:ui:legacy` and `feature:widget:unread`                                                                                                |
  | 03      | new `feature:search:api`; producers and consumers in `legacy:ui:legacy`, `legacy:common`, `feature:widget:*` and the composer; typed queries in `legacy:storage`; the condition tree deleted from `feature:search:impl-legacy` and legacy |
  | 04      | `feature:mail:message:api`, new `feature:mail:message:internal`, adapter in `app-common`; `MessagingController` and the cache deletion in `legacy:core`                                                                                   |
  | 05      | the new list module (`:api`, `:internal`, Fragment shell in `androidMain`), the feature flag, the flag switch in `MessageHomeActivity`                                                                                                    |
  | 06, 07  | the new module's `:api` and `:internal`, adapter in `app-common`, typed paging queries and migration 93 in `legacy:storage`; Paging3 is a new dependency                                                                                  |
  | 08–25   | the new module's `:internal` `commonMain`, ported from `feature:mail:message:list`; platform interfaces bound in `app-common`; dialogs from `components/ui/bolt`                                                                          |
  | 26, e2e | not decided (#12061)                                                                                                                                                                                                                      |

  Chunks 03, 06 and 07 add SQL to `legacy:storage`, as the data-layer design allows; their allow lists say so explicitly.

- **Workflow** (maintainer, 2026-12-18): harness-agnostic (`../workflow/`). Safeguards are instructions, an isolated sandbox and a post-chunk gate, not hooks or a particular tool's permission settings.

  - Legacy code is edit-only: deletions and the edits a deletion or move forces. A bigger change is escalated, and the maintainer decides whether to convert the file to Kotlin first. The legacy list stays behaviourally unchanged; cleaning it up is out of scope.
  - Shared fakes live in `:testing` modules next to the `:api` they fake (`docs/architecture/module-structure.md`), not copied into test source sets. New ones use `:testing`, not `:fake`.
  - Koin definitions use the implementation as their type and `bind` the interface, so `verify()` checks their dependencies. Modules with a DI module resolve their injected types in a JVM test; the judge's smoke test is the last check.
  - Bindings for KMP code go in `app-composition`; `app-common` holds Android setup, legacy bridges and bindings that can't be shared yet (`docs/architecture/module-organization.md`). So the Koin modules of `feature:mail:message:internal` (chunk-04) and the new list's `:internal` (chunk-05) are included from `app-composition`; their legacy adapters stay in `app-common`.
  - E2e state that the UI can't reach (for example the recent-changes hint after an upgrade) is seeded by the harness itself, never through product debug flags, so it goes away with the harness (#12061).
- **Strings:** assume a supported path exists for porting translated strings to Compose resources.
- **Rollout:** behind a new feature flag.
- **Benchmarks:** a separate plan.

## KMP conventions

Patterns the new module follows. Each is already used in the repo, except saved state, where this is the first use (maintainer, 2026-12-10).

- **Platform services:** an interface in `commonMain`, with an `Android…` implementation (ADR-0004) bound in `app-common` or the app modules (ADR-0009; `docs/architecture/module-organization.md`). Example: `StringsResourceManager` → `AndroidResourceManager`. Date formatting and contact lookup get new interfaces in this pattern.
- **Time:** inject `kotlin.time.Clock` (bound in `core:common`); tests use `TestClock`.
- **Platform UI side effects** (toasts, snackbars, launching activities such as the folder chooser): a `BaseViewModel` effect, handled by the screen or Fragment shell (`docs/architecture/ui-architecture.md`, Effects).
- **Strings:** Compose Multiplatform resources (`Res.string`), as in `components/ui/bolt`, `core/featureflag`, `feature/notification` and `feature/mail/message/reader`.
- **Saved state:** `SavedStateHandle` from the KMP lifecycle-viewmodel-savedstate library, injected by Koin. Each slice saves only the small state the rows require across process death: selection, search field, open dialogs, active message.
- **List items:** a sealed item type (message, footer, banner) with stable keys and content types, defined in chunk-05.
- The new-state list (`feature:mail:message:list`) is Android-only (`src/main`). Porting its UI means moving that code into `commonMain` of the new module.

## Parity and bugs

- **Capabilities across accounts:** keep legacy's first-account capability check (ML-OP-009, ML-SEL-017, ML-SEL-024 stay `bug-port`) until parity. After parity, capabilities consider every account of the selected messages (`POST-PARITY.md`).
- **Parity:** plan for full parity. Animation feel is an accepted difference, and tests assert only start and end states. Work deferred past parity is in `POST-PARITY.md`.
- **Legacy defects in list code:** replicate them (`bug-port`), mark them `BUG(port)`, and fix them after parity, tracking the count. The exceptions are crashes, leaks, data loss and staleness that the ViewModel fixes by design; these are fixed in the rewrite (`TRIAGE.md`, T1/T2).
- **Defects in kept code** (host, reader, backend; `EXTERNAL-BUGS.md`):
  - Crashes (T0a) are fixed in legacy first, as the first chunk. Their scenarios assert the fixed behaviour on both lists and double as regression tests.
  - Other defects (T0b) are plumbed through as-is, with a JVM bridge-level check only. Exception: ML-HOST-018/019 and ML-ROW-039 are fixed in legacy first with the crashes, because they derail other scenarios (maintainer, 2026-12-11).
- **Defects in ported new-state code:** fixed in the port, never ported, and listed in `EXTERNAL-BUGS.md`. The new-state list is off everywhere, so they get no separate issue.
- **Reload behaviour:** fix only the debounce, plus the pull-to-refresh completion above.
- **Hotkeys and reader paging:** every hotkey and list interaction stays. Hotkeys are grouped in the `hotkeys` area.

## Inventory scope and process

- **Scope:** only what shipping builds run.
  - Out of scope: code behind `use_compose_for_message_list_items` and `enable_message_list_new_state`, which are off everywhere. The new-state list is described per row in `new_state_status` but isn't part of the spec.
  - In scope: the list's hosting of in-app notifications (`display_in_app_notifications`), which is on in daily and beta.
- **Process:** adapted from the gap inventory and judge steps of Anthropic's [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code): script sweep, then rows with evidence, then two skeptic reviewers, then rule-based triage (`prompts/`).
- **Triage scales by rule, not by row:** rules in `TRIAGE.md` assign triage. A maintainer sees only rows no rule decides, disputed rows and rule changes.

## Implementation chunks

Areas are extraction shards, not implementation chunks. Chunks are cut from the order and dependencies below and the rewrite plan's phases, then reviewed by a maintainer before issues are created.

Starting order: legacy crash fixes → bridge contract → views + rows rendering → refresh → sort domain → operations (as commands) → click + selection → swipe → menu + search → chrome + notifications → hotkeys → host scenarios. The bridge contract (ML-HOST-001..016 as an interface plus the shell) comes first with no behaviour assertions, and the host rows' scenarios run with the last chunk.

The cut in `../chunks/` departs from the starting order in two places (maintainer, 2026-12-10):

- Click and selection, then the ActionMode menu, come before operations, so every operation row has an e2e trigger in the chunk that owns it.
- The contract chunk owns the five unit-level contract rows (ML-HOST-004, 010, 011, 012 and 014). The other host rows go to the last chunk.

**Rule for the cut** (maintainer, 2026-12-10): every row must be testable in its own chunk, with no unsatisfied implementation dependencies, so implementers never have to judge it. Any order that meets the rule is acceptable. To meet it:

- rows moved to the chunk where everything they need exists, including local search before selection, and active message after selection; active message also owns ML-HOST-003 and 005;
- clauses that a later chunk's row already asserts were trimmed, with a pointer to that row;
- the rest became new rows in the right chunk (`Split from …` in `notes`);
- data-layer rows whose UI effects are asserted by later rows are tested at the data interface (`JVM (data)`).

### Area dependencies

Functional edges (an area needs another area's rows to work or to be tested). ↔ marks a cycle.

|     Area      |                                Depends on                                 |                                                                                                             Rows causing the edge                                                                                                             |
|---------------|---------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| rows          | views; selection ↔; click; host ↔; refresh ↔; notifications ↔; operations | ROW-005/006/009 on VIEW-010 and the loader; ROW-020/030 → SEL-004; ROW-030 → CLICK-001; ROW-015/037/028 → HOST-005/004 and the config relaunch; ROW-034 → REFRESH-008; ROW-033 → NOTIF-002/003/005; ROW-018 → the flag command (OP/SWIPE-015) |
| click         | rows; selection ↔; host ↔; search                                         | CLICK-001 → ROW-030, SEL-003, HOST-007/008; CLICK-003 → HOST-010 (search collapse); CLICK-004 → HOST-006                                                                                                                                      |
| selection     | rows; click ↔; operations ↔; host ↔; search                               | SEL-002 → ROW-019; SEL-003 → CLICK-001; SEL-007/018 → OP-001/005/007/010/012; SEL-004/012/013 → HOST-014/004/011; SEL-004 collapses the search view; SEL-020 → hotkeys                                                                        |
| swipe         | operations ↔; selection; refresh; rows                                    | SWIPE-010..013 → OP-001/003/005/006/007/010/011; SWIPE-008/017/020 → SEL-004; SWIPE-009 → REFRESH-002                                                                                                                                         |
| operations    | selection ↔; swipe ↔; host; views                                         | OP-002/009 → SEL-004 selection count/set; OP-003/006 → swipe reset; OP-018 → host composer; OP-013..016 → VIEW-001 single-folder mode; OP-019 → hotkeys                                                                                       |
| search        | menu ↔; refresh ↔; views; host ↔                                          | SEARCH-001/005 → MENU-003/004/005; SEARCH-005..007 → REFRESH-003/005/011/012; SEARCH-002/007 → VIEW-004/019; SEARCH-002/004/009 → HOST-013/010                                                                                                |
| sort          | menu ↔; host; views                                                       | SORT-003 → MENU-002/013; SORT-014..016 → HOST-005; SORT-012/013 → hotkeys; reload via VIEW-023                                                                                                                                                |
| refresh       | views ↔; rows ↔; search ↔; host; swipe                                    | REFRESH-002 → VIEW-018; REFRESH-008 → VIEW-017, ROW-034; REFRESH-003/011/012 → SEARCH-005..007; REFRESH-005/006 → HOST-009; REFRESH-002 → SWIPE-009                                                                                           |
| menu          | host ↔; operations; sort ↔; search ↔; selection; views; notifications     | MENU-001 → HOST-004; MENU-008/011 → OP-013..018/022; MENU-007 → SORT-004..006; MENU-004/005/012 → SEARCH-005/009; MENU-009 → SEL-004/005; MENU-014 → VIEW-002; MENU-010 → NOTIF-002                                                           |
| views         | host ↔; refresh ↔; sort                                                   | VIEW-006/008/024 → HOST-009/015/002; VIEW-017 → REFRESH-008; VIEW-013..015 → SORT-007/008/014                                                                                                                                                 |
| chrome        | host ↔; operations; views; rows; notifications; menu; refresh             | CHROME-002/011/012 → HOST-004/005; CHROME-001 → OP-018; CHROME-007/008 → VIEW-002/010/019; CHROME-008/011/012 → ROW-025/015/037; CHROME-003/007 → NOTIF-001/004; CHROME-015 → MENU-005, REFRESH-005                                           |
| hotkeys       | host ↔; operations; selection; sort; rows; views                          | all KEY rows → HOST-012 dispatch; KEY-001/006 → OP-001/007/008/010/019; KEY-001 → SEL-004; KEY-005 → SORT-012/013; KEY-009 → ROW-015/037, VIEW-011, SORT-014                                                                                  |
| host          | every area it wires (contract)                                            | HOST-003 → views data; HOST-004 → click/menu/chrome; HOST-005 → rows/sort/views; HOST-009 → views/refresh; HOST-010/013 → search; HOST-012 → hotkeys/operations/selection/sort; HOST-014 → selection                                          |
| notifications | rows ↔; chrome; views; selection                                          | NOTIF-002 → ROW-033 adapter item; NOTIF-001/004 → CHROME-007/003; VIEW-030 runs after each load; NOTIF-002 affects the SEL-005/MENU-010 guard                                                                                                 |

Cycles: host ↔ (rows, click, selection, menu, views, chrome, hotkeys); click ↔ selection ↔ operations ↔ swipe; search ↔ refresh ↔ menu ↔ sort; rows ↔ refresh; rows ↔ notifications; views ↔ refresh.
