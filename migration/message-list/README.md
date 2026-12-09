# Message list behaviour inventory

Behaviour inventory of `LegacyMessageListFragment` for the Compose rewrite ([RFC 0010](https://github.com/thunderbird/thunderbird-android/pull/12032), issue [#12060](https://github.com/thunderbird/thunderbird-android/issues/12060)).

All line references are pinned to commit `90c4acceb1`.

## Scope

The inventory covers only what shipping builds run. Code behind flags that default to `false` with no overrides in `config/featureflag/thunderbird_mobile_featureflag.catalog.json` is out of scope:

- `use_compose_for_message_list_items`: `ComposableMessageViewHolder`, `MessageItemContent` and the flag branches in `MessageListAdapter` and `MessageListLoader`.
- `enable_message_list_new_state`: `MessageListFragment` and `MessageListFragmentFactory` (the new-state rewrite). The `new_state_status` column records what that list does, but its code is not part of the spec.

Exception: `display_in_app_notifications` is off in release but on in Thunderbird debug, daily and beta builds. The list's hosting of in-app notifications (banners, snackbars, filtering, actions) is in scope, marked `flag:display_in_app_notifications` in `decision_sensitive`. The notification feature itself (`feature:notification`) is not.

## Files

| File | What |
|---|---|
| `sweep.py` | Lists every behaviour site (handlers, branches, strings, preference reads, timing, dimensions, bridge members, host hotkeys, legacy tests) |
| `sites.tsv` | Output of `python3 sweep.py <repo-root> > sites.tsv`. This list defines done |
| `inventory.tsv` | One row per user-observable behaviour |
| `DECISIONS.md` | Settled decisions for the rewrite and the inventory process |
| `TRIAGE.md` | Triage rules; rows no rule decides go to a maintainer |
| `not-behaviour.tsv` | Sites that are deliberately not behaviour, with a reason |
| `coverage.py` | `python3 coverage.py sites.tsv inventory.tsv not-behaviour.tsv` reports covered/total per file |

The inventory is complete when every site in `sites.tsv` is covered by an inventory row's evidence range or listed in `not-behaviour.tsv`.

## Columns

| Column | Meaning |
|---|---|
| `id` | Stable ID, `ML-<AREA>-<NNN>`. Never reused |
| `area` | swipe, click, selection, ... |
| `behaviour` | What the user can observe, specific enough for one e2e assertion (or one parameterised scenario) |
| `preconditions` | Settings, folder type or state the behaviour depends on |
| `evidence` | `File.kt:start-end` ranges separated by `; `. Also used for coverage |
| `observable_via` | How a test sees it: UI, DB state, bridge callback. Drives the e2e driver layer |
| `test_layer` | e2e, JVM UI or unit |
| `new_state_status` | What the new-state list does: present, partial, missing, or unchecked |
| `decision_sensitive` | Rows whose behaviour depends on an open decision: `B` (pagination), `host` (owned by `MessageHomeActivity`), `animation` |
| `proposed_triage` | The agent's suggestion |
| `triage` | `keep`, `port`, `bug-port`, `skip`, `accepted-difference`, `blocked`, `unknown`, assigned by rule (see `TRIAGE.md`) |
| `triaged_by` | The `TRIAGE.md` rule that produced `triage`, or `human` |
| `status` | `proposed`, `confirmed` (passed skeptic review), `unknown`, later `done` |
| `notes` | Open questions (`UNKNOWN: ...`), bug candidates, gotchas |

## Triage values

- `keep`: rewrite the behaviour.
- `port`: reuse the new-state list's implementation (depends on Decision A).
- `bug-port`: known-bad behaviour that we reproduce on purpose. Mark it `BUG(port)` in code, write the e2e test to assert the defect, and fix it after parity. Track the count.
- `skip`: drop the behaviour entirely.
- `accepted-difference`: the new list may differ, e.g. animation feel or a defect fixed by design.
- `blocked`: depends on an open design-doc decision (named in `decision_sensitive`); not implementable until it's made.
