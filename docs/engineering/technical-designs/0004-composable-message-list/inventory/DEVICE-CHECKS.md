# Device checks (2026-12-08)

Open questions from the inventory, run on API 37 emulators by `android-tester` agents. Build: Thunderbird foss debug at `90c4acceb1`. Accounts: `tb-test*@cyberdeck.dev` (IMAP; one POP3 account for the same address). Each row's `notes` carries the result under "Device check 2026-12-08". Screenshots and logs were kept in the agents' `/tmp/tb-<lease>/` folders and are not in the repo.

|          Row          |       Result        |                                                                      Observation                                                                       |
|-----------------------|---------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------|
| ML-OP-021             | confirmed           | Mark all as read from a 3-result folder search marked all 7 folder messages read                                                                       |
| ML-OP-022             | confirmed           | Expunge shown in the Unified Inbox (policy manually) does nothing; Expunge from the folder works                                                       |
| ML-SEARCH-012         | confirmed           | Body-only server match is downloaded but never listed in the server results                                                                            |
| ML-SEARCH-011         | confirmed           | Home or rotation mid server search: partial results, icon hidden, pull inert, no footer; failure toast not seen                                        |
| ML-SEARCH-010         | confirmed           | Back mid-download aborts it; the interrupt surfaces as `InterruptedException` -> "Remote search failed" in logcat; downloads stop; no toast            |
| ML-ROW-034            | refuted             | Footer updates in place on reload; no out/in animation seen                                                                                            |
| ML-ROW-035            | settled             | New mail while scrolled to the top appears in view                                                                                                     |
| ML-MENU-013           | confirmed           | Empty Spam stays on the old Spam folder after changing it in settings (new row ML-MENU-016)                                                            |
| ML-REFRESH-004        | confirmed           | A reload mid-sync stops the pull spinner early (new row ML-REFRESH-014)                                                                                |
| ML-SWIPE-021          | settled             | POP3 (ArchiveDisabled): no icon, label 'Change Swipe Gestures' starts ~12dp from the edge                                                              |
| ML-HOST-018           | confirmed           | Back exits the app after rotation, or after closing a thread display, in Unified Sent                                                                  |
| ML-HOST-002           | refuted             | Drawer correct after rotation; separate stale-drawer bug found (EXTERNAL-BUGS.md)                                                                      |
| ML-OP-007             | settled             | Multi-account archive skips messages of accounts without an archive folder, silently                                                                   |
| ML-OP-001             | settled             | Thread delete only acts on the thread's messages in the row's folder; threads are per folder, so this is the threading model, not a defect (ML-OP-024) |
| ML-OP-007, ML-OP-011  | settled             | Archive, move and copy of a threaded row act only on that folder's members; the Sent reply is untouched                                                |
| ML-SWIPE-002          | inconclusive        | Not reachable through the UI (add-account lands on the new account); no crash                                                                          |
| ML-CHROME-009         | confirmed / refuted | Date-format change flips search results to threaded; an all-accounts sort change doesn't                                                               |
| ML-VIEW-010           | refuted             | Threading toggle during a thread display changes nothing visible                                                                                       |
| ML-CHROME-015         | partly              | Drawer-started sync: progress bar cleared on return; push/polling not tested                                                                           |
| ML-SEL-020            | settled             | Touch clears row focus so 's' does nothing; 's' in the reader does nothing                                                                             |
| ML-OP-019             | confirmed           | m/y/v on an Outbox row show "Cannot copy or move a message that is not synchronized with the server"                                                   |
| ML-HOST-017           | confirmed           | Crash `NullPointerException at MessageHomeActivity.showMessageView(1404)`                                                                              |
| ML-HOST-005           | settled             | Position-0 message is highlighted in split view                                                                                                        |
| ML-HOST-008           | settled             | Scroll position kept after popping a thread display                                                                                                    |
| ML-CHROME-012         | confirmed           | Hidden list follows reader paging; Back shows the last viewed message                                                                                  |
| ML-VIEW-027           | partly refuted      | Reader case ends on the folder list; search-expanded case still code-only                                                                              |
| ML-OP-004             | confirmed           | Delete confirmation survives rotation and activity recreation; real process death not reproduced                                                       |
| ML-SEARCH-003         | settled             | Query survives two rotations; inactive-list case unreachable (opening a message clears the search)                                                     |
| ML-SORT-009           | settled             | No race seen with sort changes ~0.5 s apart                                                                                                            |
| ML-ROW-019            | settled             | No-From message: bare dark check vs. the real selected state's filled blue circle; easy to confuse (maintainer call)                                   |
| EXTERNAL-BUGS 4, 5, 6 | confirmed           | Reader hotkey crashes reproduced (POP3 'm'; Outbox 'g'/'z'; 'a' right after opening)                                                                   |

Not checked: ML-KEY-004 and ML-CHROME-008 (timing races not reproducible by hand), ML-VIEW-024 (needs an account with no Outbox), ML-NOTIF-004.
