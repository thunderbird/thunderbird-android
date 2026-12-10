# Decisions for the message list rewrite

Decisions a maintainer has made for the Compose rewrite of `LegacyMessageListFragment` ([RFC 0010](https://github.com/thunderbird/thunderbird-android/pull/12032)). Treat them as settled unless a maintainer reopens them; open questions live in the design docs.

## Architecture (2026-11-13/14)

- **Module:** a new KMP module, not a conversion of `feature:mail:message:list`. All new code lives outside `legacy:*`, including the Fragment shell.
- **Toolbar:** keep `MessageHomeActivity`'s View toolbar. Toolbar state is hoisted into the screen's ViewModel, and a Fragment shell renders it (menu, ActionMode, SearchView).
- **UI architecture:** a plain state/event/effect ViewModel (`BaseViewModel` in `core:ui:contract`), not a full state machine.
- **Data cut:** keep `MessageListRepository`; replace the loader, mapper and LiveData with a typed common interface bridged in `app-common`. The query type was revised on 2026-12-10, see below.
- **Commands:** one fire-and-forget interface for mutations and capability checks. Sync and remote-search progress are relayed by the shell for now. Revised on 2026-12-10 for pull-to-refresh completion, see below.
- **Parity:** plan for full parity; item animation feel is an accepted difference.
- **Rollout:** behind a new feature flag.
- **Reader paging** (`MessageViewContainerFragment` swiping through the list's data): assume it stays, behind a small interface. Whether it's worth the cost is a product question (RFC open question).
- **Dialogs:** revised on 2026-12-10, see below.
- **Other defaults:**
  - New common types for message references and sort, mapped at the bridge.
  - Of the reload behaviour, fix only the debounce.
  - Do the preparatory changes first: move `DefaultFolderProvider`, the drawer Koin include, and the changelog `:internal` import.
  - Assume a supported path exists for porting translated strings to Compose resources.
- **Benchmarks:** a separate plan.

The 2026-11 notes said to ignore the new-state list (`MessageListFragment`, flag `enable_message_list_new_state`) as a likely dead end. Since then, design doc 0004 has reopened this as Decision A (recommending reuse of its UI with the state machine replaced), so treat it as open.

## Behaviour inventory (2026-12-08, #12060)

- **Process:** follows the gap inventory (prompt 02) and judge (prompt 00b) of Anthropic's [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code), adapted to describe behaviour instead of language constructs. Steps: script sweep → rows with evidence → two skeptic reviewers → rule-based triage. See `README.md`.
- **Scope:** only what shipping builds run.
  - Out of scope: code behind `use_compose_for_message_list_items` and `enable_message_list_new_state`, which are off everywhere.
  - In scope: the list's hosting of in-app notifications (`display_in_app_notifications`), which is on in daily and beta and may make a comeback.
- **Bugs:** follow the kit's BUG rule. Replicate legacy defects (`bug-port`) and fix them after parity, tracking the count. The exceptions are crashes, leaks, data loss, and staleness that a UDF ViewModel fixes by design; these are fixed in the rewrite.
- **Animation:** tests assert only start and end states.
- **Open decisions:** rows that depend on an open design-doc decision are `blocked` until it's made.
- **Triage scales by rule, not by row:** rules in `TRIAGE.md` assign triage. A maintainer sees only rows no rule decides, disputed rows, rule changes, and a random sample per batch.
- **Artifacts:** the inventory and its scripts live under `docs/engineering/technical-designs/0004-composable-message-list/inventory/`.

## Wave 1 gate (2026-12-08)

- **Pagination tag (`B`):** applies only to rows about the loading strategy itself (currently ML-VIEW-016). An in-memory list and DB pagination both limit results, so footer, sort and selection rows are `keep`.
- **Crashes and leaks** found from code (ML-OP-020, ML-VIEW-025, ML-VIEW-029) are fixed without a device check; assume they wash out in the new implementation.
- **ML-SORT-011** (sort directions lost after restart) and **ML-ROW-038** (stale Contextual dates): `bug-port`.
- **ML-OP-021** split: Mark all as read in folder search results is `bug-port`; Empty Spam/Trash there (ML-OP-023) is `keep`, since the dialogs say they empty the whole folder.
- **Areas are extraction shards, not implementation chunks.** They come from the parity checklist headings in the 2026-11-14 working notes, split further where useful. Implementation chunks and their order are cut after the joint audit, from its area-dependency table and the rewrite plan's phases, and reviewed by a maintainer before issues are created.

## Wave 2 gate (2026-12-08)

- **Defects outside the list** (host, reader): keep the behaviour and plumb events through as-is; track the bugs separately in `EXTERNAL-BUGS.md` (rule T0). Applies to ML-HOST-017, ML-HOST-018, ML-KEY-013 and the reader hotkey crashes.
- **Hotkeys:** keep every hotkey and list interaction, grouped together in the `hotkeys` area; reader paging (the reader pages over the list's items and reports the active message back) stays too.
- **ML-SEL-021** (threaded selection drop) and **ML-CHROME-017** (New messages emptied by opening a thread): `bug-port`.

## Joint audit gate (2026-12-10)

- **Defects in kept code (T0)** are split:
  - **Crashes (T0a)** are fixed in legacy first, in a crash-fix chunk before any rewrite chunk. Their differential scenarios assert the fixed behaviour on both lists and double as regression tests.
  - **Other defects (T0b)** are plumbed through as-is. They get only a JVM bridge-level check that the new list makes the same bridge calls as legacy, not an e2e scenario.
  - **ML-SORT-011** (sort directions lost after restart) and **ML-VIEW-027** (Back with the search view expanded) are T0b. ML-SORT-011's cause is `K9.save`, and ML-VIEW-027's is the host's Back order.
- **Retired rows** get `triage` = `retired` and are excluded from counts.
- **Decision B and sort order:** whatever Decision B picks must reproduce the in-memory sort orders (ML-SORT-007, ML-SORT-014..017, ML-VIEW-014). Any DB schema change needed for that must be minimal and escalated to a maintainer.
- **Pull-to-refresh completion:** the ViewModel tracks completion of the refresh it triggered by passing per-request listeners to the sync calls (`checkMail`, `synchronizeFolder`) and wrapping them in a `callbackFlow`, as the drawer's `SyncAccount`/`SyncAllAccounts` do, but also reporting failures. Other sync and remote-search progress stays shell-relayed. ML-REFRESH-014/015 are `accepted-difference`.
- **Animation:** in-drag swipe visuals (ML-SWIPE-004, ML-SWIPE-021) are `accepted-difference` (T4) for MVP. Matching them is on `POST-PARITY.md`.
- **T2 sharpened:** it applies only when the stale value derives from list data or settings the new ViewModel observes. Stale selection, wall-clock time, connectivity and shell-relayed progress are T3.
- **Query type:**
  - The new list codes against its own `MessageListQuery` interface (scope + text query).
  - The bridge wraps the host's `LocalMessageSearch` in an adapter that classifies the shapes the host builds and throws for unsupported ones: one account + folder, unified folder, thread, and text search over a scope. The throw happens at the bridge, and the error message never contains query text.
  - The host still reads the original `LocalMessageSearch` back through the bridge.
  - The legacy SQL builder (`SearchConditionTreeNode` → `SqlWhereClause`) is not reused: the list uses typed queries per shape.
  - Removing the builder from its other users (widgets, message counts, `LocalStore`) is post-parity.
  - The detailed design is follow-up work.
- **ML-ROW-028:** landing on the default folder after a settings relaunch is a defect (ML-ROW-039, T0b).
- **ML-ROW-019:** the bare check icon for messages with no display address is a defect fixed in the rewrite (ML-ROW-040, `accepted-difference`).
- **Dialogs (replaces the 2026-11 decision):** every dialog the list shows moves to Compose, as design doc 0004 recommends:
  - the five confirmations, using `AlertDialog` from `components/ui/bolt`;
  - archive setup, ported from the new-state list's Compose dialogs;
  - the error notifications dialog.

  The folder picker (`ChooseFolderActivity`) is an Activity, not a dialog, so it stays.

- **Decision A** follows design doc 0004's recommended option 2, with these gaps filled:

  - The state machine is replaced by a UDF ViewModel with slices.
  - New-state UI and standalone use cases are ported ("start from that code"; the inventory row stays the spec).
  - Partial UI is ported and fixed in place unless rewriting is simpler.
  - Per-row rules A0–A4 are in `TRIAGE.md`.
- **Chunk order (starting point):** legacy crash fixes → bridge contract → views + rows rendering → refresh → sort domain → operations (as commands) → click + selection → swipe → menu + search → chrome + notifications → hotkeys → host scenarios. Chunks are still cut and reviewed by a maintainer before issues are created.

