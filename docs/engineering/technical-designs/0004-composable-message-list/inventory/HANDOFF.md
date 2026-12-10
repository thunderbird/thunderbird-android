# Handoff: message list behaviour inventory (#12060)

State as of 2026-12-10, branch `issue-12060-message-list-behaviour-inventory`, code pinned at `90c4acceb1`. Nothing has been pushed.

## Where things stand

- **Coverage:** every in-scope site is covered by a row or a not-behaviour entry: `python3 coverage.py sites.tsv inventory.tsv not-behaviour.tsv` gives `covered 764/764 sites`.
- **Rows:** 260 in `inventory.tsv`, of which 9 are `retired` (duplicates or moved rows, kept only for coverage). Of the 251 live rows:

  | keep | port | bug-port | accepted-difference | blocked |
  |------|------|----------|---------------------|---------|
  | 177  | 35   | 23       | 15                  | 1       |

- **Decision A:** every live row has a `new_state_status` (127 present, 78 partial, 46 missing). Of the present/partial rows, 111 have evidence only in the new-state fragment, a legacy fork that isn't reused. `port` rows are mostly the row UI (`MessageItem`), the swipe component, notifications hosting and two use cases. Swipe actions, pull-to-refresh and selection reconciliation are UI-only or missing in the new-state list.

- **Review:** every live row was extracted, reviewed by one Opus and one Sonnet skeptic, and revised once. All are `confirmed`.

- **Device checks:** 33 open questions were run on emulators; results are in `DEVICE-CHECKS.md` and in each row's notes. 14 rows still carry an open `UNKNOWN` (mostly timing races or setups that can't be built by hand).

- **Joint audit:** `audit.md`. All 17 inventory-side fixes are applied, and all 13 rule/decision items were settled on 2026-12-10 (DECISIONS.md, "Joint audit gate").

- **Bugs outside the list:** `EXTERNAL-BUGS.md` lists defects in code the rewrite keeps, split into crashes fixed in legacy first (T0a) and defects plumbed through as-is (T0b). Several are confirmed on device. None have issues yet.

- **Cost:** `cost-log.tsv`, about 6.7M tokens in total.

## Decisions waiting for you

None.

## Remaining work

1. **Draft issues for `EXTERNAL-BUGS.md`** for maintainer review. Crash (T0a) issues come first, since they form the first chunk. Nothing is to be posted without the maintainer's OK.
2. **Query type design:** `MessageListQuery` plus the `LocalMessageSearch` adapter and typed queries (DECISIONS 2026-12-10). This includes where the typed storage queries live, since `MessageListRepository` is in `legacy:*`.
3. **Implementation chunking:** cut chunks from the starting order in DECISIONS, the dependency table in `audit.md` and the rewrite plan's phases, and review them before creating issues.
4. **Open device questions** that weren't settled (see `DEVICE-CHECKS.md`):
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
- **Reproducing:** the steps are in `prompts/README.md`. Run `python3 sweep.py <checkout of 90c4acceb1> > sites.tsv` (against the current tree it drifts: list and host code changed upstream since the pin), then `python3 merge.py`, then `python3 coverage.py …`. The prompts are adapted from the code-migration kit at `cf91c9d`.

