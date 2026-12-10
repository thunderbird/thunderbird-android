# Triage rules

Every inventory row gets a `triage` value and the rule that produced it in `triaged_by`. Apply the first rule that matches. A row that no rule decides, or whose triage a reviewer disputes, gets `unknown` and goes to a maintainer. The maintainer either decides that row (`triaged_by` = `human`) or adds/changes a rule here.

Defects are always split into their own row, so the behaviour row and the defect row are triaged separately.

| Rule | Applies to | Triage |
|---|---|---|
| T0a | Crashes whose cause is in code the rewrite keeps (`MessageHomeActivity`, the message reader, `MessagingController` and other backend code) | `keep`. Fixed in legacy in the crash-fix chunk, before any rewrite chunk; the differential scenario asserts the fixed behaviour on both lists and doubles as a regression test |
| T0b | Other defects whose cause is in code the rewrite keeps | `keep`: plumb the same events through as-is. No e2e scenario; a JVM bridge-level check (`test_layer` = `JVM (bridge)`) asserts the new list makes the same bridge calls as legacy. List the bug in `EXTERNAL-BUGS.md` to fix separately |
| T1 | Crashes, leaks and data loss in list code, confirmed from code or on device | `accepted-difference` (fixed in the rewrite, never replicated) |
| T2 | A defect caused by stale derived state, where the stale value derives from list data or settings the new ViewModel observes (or from a sync the ViewModel itself triggered). Stale user state (e.g. selection), wall-clock time, connectivity and shell-relayed progress go to T3 | `accepted-difference` |
| T3 | Any other confirmed defect: wrong text or counts, controls that do nothing, state lost after a cancelled or failed action | `bug-port`: replicate, mark `BUG(port)` in code, assert the defect in the e2e test, fix after parity |
| T4 | Rows tagged `animation` that describe only in-motion behaviour (drag limits, timing, easing, intermediate frames) | `accepted-difference` |
| T5 | Rows tagged `animation` that also describe a start or end state | `keep`. Tests assert start and end states only |
| T6 | Rows tagged with an open decision from the design docs (currently `B`, pagination: only rows that describe the loading strategy itself, since an in-memory list and DB pagination both limit results) | `blocked`. Re-run the rules on these rows once the decision is made |
| T7 | Rows tagged `host` (behaviour owned by `MessageHomeActivity`) | `keep`. The new list must keep the bridge behaviour the host relies on |
| T8 | Rows tagged `flag:display_in_app_notifications` | `keep` |
| T9 | Everything else: behaviour with no confirmed defect | `keep` |

Retired rows (`Duplicate of …` / `Moved to …`, kept only for coverage) get `triage` = `retired` and `triaged_by` = the owning row's ID. They are excluded from counts and scenario generation.

## Decision A: `keep` vs `port`

Decision A (design doc 0004, option 2) decides only whether `keep` rows become `port`. `port` means starting from the new-state list's code; the inventory row stays the spec. Each row also gets `new_state_status` (`present`, `partial` or `missing`). Apply the first rule that matches, and send rows that no rule decides cleanly to a maintainer.

| Rule | Applies to | Triage |
|---|---|---|
| A4 | `host` rows, T0 rows, bridge-level rows | unchanged |
| A0 | Rows whose triage isn't `keep` | unchanged |
| A1 | Behaviour that lives in UI (a composable or dialog) the new-state list has | `port`. `partial` UI is fixed in place, unless rewriting it is simpler (maintainer call) |
| A1u | Logic that lives in a standalone new-state use case not tied to the state machine | `port` |
| A1m | Rows mixing UI and logic, where the row's UI piece exists in the new-state list | `port` |
| A2 | Logic in the new-state state machine, side effects or fragment | `keep` (rewritten as a ViewModel slice) |
| A3 | Not implemented in the new-state list | `keep` |

`port` reuses the new-state UI only: every part of the row, including its logic, is still implemented in the new ViewModel (each `port` row's notes say so). Rows moved to `port` get `triaged_by` = `A1` or `A1u`. Other rows keep their `triaged_by`, and the Decision A rule that applied is noted in `notes`.

Unverified defect candidates in `notes` (`UNKNOWN: ...`) don't change a row's triage. Once confirmed, they are split into their own row and triaged by T1–T3.
