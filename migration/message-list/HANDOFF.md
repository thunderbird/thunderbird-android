# Handoff: message list behaviour inventory (#12060)

State as of 2026-12-08, branch `issue-12060-message-list-behaviour-inventory`, code pinned at `90c4acceb1`. Nothing has been pushed.

## Where things stand

- **Coverage:** every in-scope site is covered by a row or a not-behaviour entry: `python3 coverage.py sites.tsv inventory.tsv not-behaviour.tsv` gives `covered 764/764 sites`.
- **Rows:** 258 in `inventory.tsv`, of which 9 are retired ("Duplicate of …" / "Moved to …", kept only for coverage). Of the 249 live rows:

  | keep | bug-port | accepted-difference | unknown | blocked |
  |---|---|---|---|---|
  | 212 | 24 | 11 | 1 | 1 |

- **Review:** every live row was extracted, reviewed by one Opus and one Sonnet skeptic, and revised once. All are `confirmed` except ML-REFRESH-015 (`proposed`, see below).
- **Device checks:** 33 open questions were run on emulators; results are in `DEVICE-CHECKS.md` and in each row's notes. 14 rows still carry an open `UNKNOWN` (mostly timing races or setups that can't be built by hand).
- **Joint audit:** `audit.md`. All 17 inventory-side fixes are applied. The 13 rule/decision items are below.
- **Bugs outside the list:** `EXTERNAL-BUGS.md` lists defects in code the rewrite keeps (rule T0). Several are confirmed on device. None have issues yet.
- **Cost:** `cost-log.tsv`, about 6.7M tokens in total.

## Decisions waiting for you

From the joint audit (`audit.md` section in brackets):

1. **ML-SORT-011 [1.1]:** you chose `bug-port`, but the cause is `K9.save` writing a single `sortAscending` (`K9.kt:167, 180`), which is kept code. T0 (`keep` plus an external bug), or does the new list take over global sort persistence?
2. **ML-VIEW-027 [1.2]:** set to T0 `keep` (the host's Back order collapses the search view before popping the thread). The alternative is for the new list to collapse its own search view before calling `goBack`, which would make it a list-side `bug-port`.
3. **What a test asserts for T0 rows [1.6]:** as written, ML-HOST-017 would produce a scenario that expects a crash. Proposal: T0 rows get only a bridge-level check that the list emits the same event, or their scenarios are tagged `external:<issue>` and excluded from the parity judge.
4. **Retired rows [2.1]:** they still carry triage, so a naive count reads them. Add a `retired` triage value?
5. **Decision B and sort semantics [4.1]:** design doc 0004 names "in-memory senders use resolved names, DB today cannot" as a tradeoff of its recommended pagination option. The B tag was removed from ML-SORT-007 (Sender sort), ML-SORT-014/015/016 (sort overrides) and ML-SORT-017 (thread aggregates) on the grounds that both options limit results; that doesn't cover sort order. Block them under B, or record that B must reproduce these orders?
6. **ML-REFRESH-014 and ML-REFRESH-015 [4.2]:** pull-spinner defects found on device and in code. 014: a reload mid-sync stops the spinner early; 015: the first account to finish, or any account's mail check, stops it. Both are T2-vs-T3 disputes. They also clash with "Sync and remote-search progress are relayed by the shell" and "of the reload behaviour, fix only the debounce". ML-REFRESH-015 is `unknown`.
7. **Swipe rows describing the in-motion state [4.3]:** ML-SWIPE-021 (mid-drag layout) and the in-drag half of ML-SWIPE-004. Tag them `animation` (T4), or leave them for the RFC swipe question?
8. **Sharpen T2 [4.4]:** staleness defects keep needing you. Proposal: T2 only when the stale value derives from list data or settings the new ViewModel observes; user state (selection), wall-clock time, connectivity and shell-relayed progress go to T3.
9. **0004 vs DECISIONS on the query type [4.5]:** 0004 still prescribes a new query type, while DECISIONS reuses `LocalMessageSearch`. Add a "superseded by DECISIONS.md" note to 0004?
10. **`new_state_status` [4.6]:** it is `unchecked` everywhere, so Decision A can't turn any row into `port`. This needs a pass over the new-state list before Decision A, or a statement that A applies per area.
11. **ML-ROW-028 relaunch [1.5]:** after a settings change the relaunch lands on the Unified Inbox or default folder, not the folder the user was in. Defect (T0) or intended?
12. **ML-ROW-019:** a message with no From header shows a bare check mark where the avatar goes. It is distinct from the selected state (filled blue circle) on device, but easy to confuse. Is that a defect?
13. **Chunk order [6.1-6.3]:** the audit found cycles (host ↔ most areas; click ↔ selection ↔ operations ↔ swipe; search ↔ refresh ↔ menu ↔ sort). Its proposed order: bridge contract → views + rows rendering → refresh → sort domain → operations (as commands) → click + selection → swipe → menu + search → chrome + notifications → hotkeys → host scenarios. This feeds the chunking step.

## Remaining work

1. **Settle the decisions above**, then re-run the triage rules on the affected rows.
2. **Draft issues for `EXTERNAL-BUGS.md`** (11 entries) for your review. Nothing is to be posted without your OK.
3. **`new_state_status` pass** if you choose that option for item 10.
4. **Implementation chunking:** cut chunks from the dependency table in `audit.md` and the rewrite plan's phases, and review them before creating issues (DECISIONS: areas are extraction shards, not chunks).
5. **Open device questions** that weren't settled (see `DEVICE-CHECKS.md`):
   - ML-KEY-004 and ML-CHROME-008 are timing races.
   - ML-VIEW-024 needs an account with no Outbox.
   - ML-NOTIF-004 and the push/polling part of ML-CHROME-015 are untested.
   - The search-expanded case of ML-VIEW-027 is confirmed from code only.

## Things worth knowing

- **Threading is per folder** (`ThreadMessageOperations.kt:67-90`): a reply in Sent never joins the Inbox thread. ML-OP-024 was first recorded as a defect, then reframed as behaviour after the cross-folder device check.
- **Debug menu items** (`DEBUG: Feature Flags` and similar) show in debug builds. Their sites are in `not-behaviour/menu.tsv`, not out-of-scope in `areas.tsv`; that is harmless.
- **Process slips by agents:**
  - Two extractors ran `merge.py` against instructions, and one ran `git checkout` of the merged files. Nothing was lost, and merges were rerun afterwards.
  - Device agents touched other agents' messages twice: one opened a message, which marked it read; one selected and then deselected a message. Nothing else was changed.
- **Emulator state:** the device agents left the API 37 pool emulators running with `tb-test*` accounts and a POP3 account for tb-test on them. All leases are released. Reused emulators may need `pm clear`.
- **Reproducing:** the steps are in `prompts/README.md`. Run `python3 sweep.py ../.. > sites.tsv`, then `python3 merge.py`, then `python3 coverage.py …`. The prompts are adapted from the code-migration kit at `cf91c9d`.
