# Message list behaviour inventory

Behaviour inventory of `LegacyMessageListFragment` for the Compose rewrite ([RFC 0010](https://github.com/thunderbird/thunderbird-android/pull/12032), issue [#12060](https://github.com/thunderbird/thunderbird-android/issues/12060)).

All line references are pinned to commit `90c4acceb1`.

## Scope

The inventory covers only what shipping builds run. Code behind flags that default to `false` with no overrides in `config/featureflag/thunderbird_mobile_featureflag.catalog.json` is out of scope:

- `use_compose_for_message_list_items`: `ComposableMessageViewHolder`, `MessageItemContent` and the flag branches in `MessageListAdapter` and `MessageListLoader`.
- `enable_message_list_new_state`: `MessageListFragment` and `MessageListFragmentFactory` (the new-state rewrite). The `new_state_status` column records what that list does, but its code is not part of the spec.

Exception: `display_in_app_notifications` is off in release but on in Thunderbird debug, daily and beta builds. The list's hosting of in-app notifications (banners, snackbars, filtering, actions) is in scope, marked `flag:display_in_app_notifications` in `decision_sensitive`. The notification feature itself (`feature:notification`) is not.

## Files

|        File         |                                                                                               What                                                                                                |
|---------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `inventory.tsv`     | The inventory: one row per user-observable behaviour. Edit it directly                                                                                                                            |
| `DECISIONS.md`      | Settled decisions for the rewrite, the inventory process and implementation chunks                                                                                                                |
| `TRIAGE.md`         | Triage rules, including Decision A (`keep` vs `port`); rows no rule decides go to a maintainer                                                                                                    |
| `EXTERNAL-BUGS.md`  | Defects in code the rewrite keeps (host, reader), tracked for separate issues (rules T0a/T0b)                                                                                                     |
| `POST-PARITY.md`    | Work deliberately deferred until the new list reaches parity                                                                                                                                      |
| `DEVICE-CHECKS.md`  | Results of the emulator checks that settled open questions                                                                                                                                        |
| `sweep.py`          | Lists every behaviour site: handlers, branches, strings, preference reads, timing, dimensions, bridge members, host hotkeys, legacy tests, menu/layout XML ids, and every function as a catch-all |
| `areas.tsv`         | Assigns each site an area (first matching file + enclosing-function rule). `out-of-scope` sites don't count                                                                                       |
| `sites.tsv`         | Output of `python3 sweep.py <repo-root> > sites.tsv` at the pinned commit. This list defines done                                                                                                 |
| `not-behaviour.tsv` | Sites that are deliberately not behaviour, with a reason                                                                                                                                          |
| `coverage.py`       | `python3 coverage.py sites.tsv inventory.tsv not-behaviour.tsv` reports covered/total per file                                                                                                    |
| `prompts/`          | Extractor, skeptic, revise and joint-audit prompts, and the run order used to build the inventory                                                                                                 |
| `cost-log.tsv`      | Tokens and time per step of the build                                                                                                                                                             |

The inventory is complete when every in-scope site in `sites.tsv` is covered by an inventory row's evidence range or listed in `not-behaviour.tsv`. Debug-build-only code (`AuthDebugActions`, the debug menu) is out of scope.

## Columns

|        Column        |                                                                           Meaning                                                                            |
|----------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `id`                 | Stable ID, `ML-<AREA>-<NNN>`. Never reused                                                                                                                   |
| `area`               | swipe, click, selection, ...                                                                                                                                 |
| `behaviour`          | What the user can observe, specific enough for one e2e assertion (or one parameterised scenario)                                                             |
| `preconditions`      | Settings, folder type or state the behaviour depends on                                                                                                      |
| `evidence`           | `File.kt:start-end` ranges separated by `; `. Also used for coverage                                                                                         |
| `observable_via`     | How a test sees it: UI, DB state, bridge callback. Drives the e2e driver layer                                                                               |
| `test_layer`         | e2e, JVM UI or unit                                                                                                                                          |
| `new_state_status`   | What the new-state list does: present, partial or missing. Notes flag rows whose evidence is only in the new-state fragment, a legacy fork that isn't reused |
| `decision_sensitive` | Rows whose behaviour depends on a design decision: `B` (pagination, settled), `host` (owned by `MessageHomeActivity`), `animation`                           |
| `triage`             | `keep`, `port`, `bug-port`, `skip`, `accepted-difference`, `blocked`, `retired`, `unknown`, assigned by rule (see `TRIAGE.md`)                               |
| `triaged_by`         | The `TRIAGE.md` rule that produced `triage`, `human`, or for `retired` rows the owning row's ID                                                              |
| `notes`              | Open questions (`UNKNOWN: ...`), bug candidates, gotchas                                                                                                     |
| `chunk`              | Implementation chunk that owns the row (`../chunks/manifest.tsv`); `-` for retired rows                                                                      |

## Triage values

- `keep`: rewrite the behaviour.
- `port`: start from the new-state list's UI code (Decision A, rules in `TRIAGE.md`). The row stays the spec: all of its logic is still implemented in the new ViewModel.
- `bug-port`: known-bad behaviour that we reproduce on purpose. Mark it `BUG(port)` in code, write the e2e test to assert the defect, and fix it after parity. Track the count.
- `skip`: drop the behaviour entirely.
- `accepted-difference`: the new list may differ, e.g. animation feel or a defect fixed by design.
- `blocked`: depends on an open design-doc decision (named in `decision_sensitive`); not implementable until it's made.
- `retired`: a duplicate or moved row kept only for coverage; excluded from counts and scenario generation.

## Status

- **Coverage:** all 764 in-scope sites are covered by a row or a not-behaviour entry.
- **Rows:** 267, of which 9 are `retired`. Of the 258 live rows: 182 `keep`, 36 `port`, 24 `bug-port`, 16 `accepted-difference`. Seven rows were split out during chunking so each row is testable in its own chunk (notes: `Split from …`).
- **Review:** every live row was extracted, reviewed by one Opus and one Sonnet skeptic, revised once, and checked in a joint audit. Open questions are marked `UNKNOWN:` in `notes`.
- **Pin:** line references are at `90c4acceb1`. List and host code has changed upstream since, so `sweep.py` against a newer tree drifts. To reproduce, sweep a checkout of the pin.

## Remaining work

1. **Issues for `EXTERNAL-BUGS.md`,** crash (T0a) issues first, since they form the first chunk.
2. **Data-layer design:** `MessageListQuery`, the `LocalMessageSearch` adapter and typed queries (`DECISIONS.md`), including where the typed storage queries live, since `MessageListRepository` is in `legacy:*`; and the Paging3 source across account databases that reproduces the legacy sort orders (chunks 04 and 05).
3. **Implementation chunking:** cut in `../chunks/` (#12063). Waiting for maintainer review before issues are created.
4. **Open device questions** (`DEVICE-CHECKS.md`):
   - ML-KEY-004 and ML-CHROME-008 are timing races.
   - ML-VIEW-024 needs an account with no Outbox.
   - ML-NOTIF-004 and the push/polling part of ML-CHROME-015 are untested.
   - The search-expanded case of ML-VIEW-027 is confirmed from code only.

## Things worth knowing

- **Threading is per folder** (`ThreadMessageOperations.kt:67-90`): a reply in Sent never joins the Inbox thread, and thread operations act on the members in the row's folder (ML-OP-024).
- **Debug menu items** (`DEBUG: Feature Flags` and similar) show in debug builds. Their sites are listed in `not-behaviour.tsv`.
- **`new_state_status`** describes the new-state list. Many `present` rows have evidence only in its fragment, a fork of the legacy fragment that isn't reused; their notes say so.

