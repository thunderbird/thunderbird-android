# Triage rules

Every inventory row gets a `triage` value and the rule that produced it in `triaged_by`. Apply the first rule that matches. A row that no rule decides, or whose triage a reviewer disputes, gets `unknown` and goes to a maintainer. The maintainer either decides that row (`triaged_by` = `human`) or adds/changes a rule here.

Defects are always split into their own row, so the behaviour row and the defect row are triaged separately.

| Rule | Applies to | Triage |
|---|---|---|
| T1 | Crashes, leaks and data loss, confirmed from code or on device | `accepted-difference` (fixed in the rewrite, never replicated) |
| T2 | A defect caused by stale derived state that a UDF ViewModel computes from current data by design | `accepted-difference` |
| T3 | Any other confirmed defect: wrong text or counts, controls that do nothing, state lost after a cancelled or failed action | `bug-port`: replicate, mark `BUG(port)` in code, assert the defect in the e2e test, fix after parity |
| T4 | Rows tagged `animation` that describe only in-motion behaviour (drag limits, timing, easing, intermediate frames) | `accepted-difference` |
| T5 | Rows tagged `animation` that also describe an end state | `keep`. Tests assert the end state only |
| T6 | Rows tagged `B` (depend on the pagination decision) | `keep`. Re-triage every `B` row when Decision B is made |
| T7 | Rows tagged `host` (behaviour owned by `MessageHomeActivity`) | `keep`. The new list must keep the bridge behaviour the host relies on |
| T8 | Rows tagged `flag:display_in_app_notifications` | `keep` |
| T9 | Everything else: behaviour with no confirmed defect | `keep` |

Unverified defect candidates in `notes` (`UNKNOWN: ...`) don't change a row's triage. Once confirmed, they are split into their own row and triaged by T1–T3.
