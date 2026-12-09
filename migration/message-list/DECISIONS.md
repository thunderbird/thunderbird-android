# Decisions for the message list rewrite

Decisions a maintainer has made for the Compose rewrite of `LegacyMessageListFragment` ([RFC 0010](https://github.com/thunderbird/thunderbird-android/pull/12032)). Treat them as settled unless a maintainer reopens them; open questions live in the design docs.

## Architecture (2026-11-13/14)

- **Module:** a new KMP module, not a conversion of `feature:mail:message:list`. All new code lives outside `legacy:*`, including the Fragment shell.
- **Toolbar:** keep `MessageHomeActivity`'s View toolbar. Toolbar state is hoisted into the screen's ViewModel, and a Fragment shell renders it (menu, ActionMode, SearchView).
- **UI architecture:** a plain state/event/effect ViewModel (`BaseViewModel` in `core:ui:contract`), not a full state machine.
- **Data cut:** keep `MessageListRepository`; replace the loader, mapper and LiveData with a typed common interface bridged in `app-common`. Reuse `LocalMessageSearch` as the query type.
- **Commands:** one fire-and-forget interface for mutations and capability checks. Sync and remote-search progress are relayed by the shell for now.
- **Parity:** plan for full parity; item animation feel is an accepted difference.
- **Rollout:** behind a new feature flag.
- **Reader paging** (`MessageViewContainerFragment` swiping through the list's data): assume it stays, behind a small interface. Whether it's worth the cost is a product question (RFC open question).
- **Dialogs:** the five confirmations move to Compose (`AlertDialog` from `components/ui/bolt`). Archive setup, error notifications and the folder picker stay Android-side.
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
- **Artifacts:** the inventory and its scripts live on the issue branch under `migration/message-list/`.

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

