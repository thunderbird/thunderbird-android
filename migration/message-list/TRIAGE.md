# Triage rules

Every inventory row gets a `triage` value and the rule that produced it in `triaged_by`. Apply the first rule that matches. A row that no rule decides, or whose triage a reviewer disputes, gets `unknown` and goes to a maintainer. The maintainer either decides that row (`triaged_by` = `human`) or adds/changes a rule here.

Defects are always split into their own row, so the behaviour row and the defect row are triaged separately.

| Rule | Applies to | Triage |
|---|---|---|
| T0 | Defects whose cause is in code the rewrite keeps (`MessageHomeActivity`, the message reader, `MessagingController` and other backend code) | `keep`: plumb the same events through as-is; list the bug in `EXTERNAL-BUGS.md` to fix separately |
| T1 | Crashes, leaks and data loss in list code, confirmed from code or on device | `accepted-difference` (fixed in the rewrite, never replicated) |
| T2 | A defect caused by stale derived state that a UDF ViewModel computes from current data by design | `accepted-difference` |
| T3 | Any other confirmed defect: wrong text or counts, controls that do nothing, state lost after a cancelled or failed action | `bug-port`: replicate, mark `BUG(port)` in code, assert the defect in the e2e test, fix after parity |
| T4 | Rows tagged `animation` that describe only in-motion behaviour (drag limits, timing, easing, intermediate frames) | `accepted-difference` |
| T5 | Rows tagged `animation` that also describe a start or end state | `keep`. Tests assert start and end states only |
| T6 | Rows tagged with an open decision from the design docs (currently `B`, pagination: only rows that describe the loading strategy itself, since an in-memory list and DB pagination both limit results) | `blocked`. Re-run the rules on these rows once the decision is made |
| T7 | Rows tagged `host` (behaviour owned by `MessageHomeActivity`) | `keep`. The new list must keep the bridge behaviour the host relies on |
| T8 | Rows tagged `flag:display_in_app_notifications` | `keep` |
| T9 | Everything else: behaviour with no confirmed defect | `keep` |

Decision A (how much of the new-state list to reuse) doesn't block rows: it only decides whether `keep` rows become `port`.

Unverified defect candidates in `notes` (`UNKNOWN: ...`) don't change a row's triage. Once confirmed, they are split into their own row and triaged by T1–T3.
