# Device checks

## 2026-12-08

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

Not checked then: ML-KEY-004 and ML-CHROME-008 (timing races not reproducible by hand), ML-VIEW-024 (needs an account with no Outbox), ML-NOTIF-004. All but ML-VIEW-024 were checked on 2026-12-10.

## 2026-12-10

Same build, API 37, `android-tester` agents. Each row's `notes` carries the result under "Device check 2026-12-10". The recordings and crash logs worth keeping are in the maintainer's notes, not in the repo.

|            Row            |      Result      |                                                                     Observation                                                                     |
|---------------------------|------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------|
| ML-SEL-022                | settled          | Reached when the activity is recreated behind the phone reader with a selection; Back restarts the ActionMode (ML-SEL-012's clearing needs resumed) |
| ML-KEY-004, ML-KEY-015    | not reproduced   | About 420 hotkeys during intent re-delivery and rotation; the fragment swap is synchronous, so treated as unreachable                               |
| ML-VIEW-027               | refuted          | Search-expanded case: the search collapses, then the thread closes to the folder list; no empty thread                                              |
| ML-ROW-019                | partly           | No stale picture once scrolling stops; during a fling needs a human                                                                                 |
| ML-SEARCH-008, 010, 011   | settled          | Abort only on stop; toast shows 0.1-4 s later; a query-phase abort restores 'Load up to N more'; the bar is never visibly on                        |
| ML-CHROME-015             | partly           | Push sync fully while paused leaves no bar; started-resumed, ended-paused needs a human                                                             |
| ML-REFRESH-004            | confirmed        | Starting a row swipe hides the pull spinner at once while the sync continues                                                                        |
| ML-REFRESH-005            | settled          | Bar appearance recorded in the row                                                                                                                  |
| ML-CHROME-008, 009        | settled / partly | No settings reload on a launcher cold start; every new activity loads twice (sort initialisation); widget cold start needs a human                  |
| ML-CHROME-003             | confirmed        | After the phone reader closes, a scroll-hidden FAB stays off-screen until the next scroll up                                                        |
| ML-NOTIF-004              | unreachable      | No production in-app notification uses the snackbar style                                                                                           |
| ML-SWIPE-008              | needs a human    | The ActionMode finishes and restarts with a cross-fade                                                                                              |
| ML-SWIPE-018              | settled          | Slot shows only the swipe background and label; the footer stays below it                                                                           |
| ML-OP-020                 | inconclusive     | Couldn't reach the error state with the dialog open                                                                                                 |
| ML-KEY-006, 007, 008, 013 | confirmed        | Reader hotkey crashes ('y' on POP3; 'd', 'f', 'z', 'g', 'r' right after opening); 'v' no-op; key-up swallowed (logs)                                |
| ML-SORT-011, ML-ROW-039   | confirmed        | Other types' global sort directions lost on restart; display-setting relaunch lands on the Unified Inbox                                            |

## 2026-12-11

Same build, API 37 emulator, maintainer by hand. Each row's `notes` carries the result under "Device check 2026-12-11".

|      Row      | Result  |                                                                                          Observation                                                                                          |
|---------------|---------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ML-SWIPE-008  | settled | With one row selected, the toolbar swaps from the ActionMode to the normal toolbar and back as the drag crosses the threshold; accepted difference: hide the whole selection during the swipe |
| ML-ROW-019    | refuted | Repeated flings in a folder mixing no-From and normal rows: no no-From row showed another row's picture, even in motion                                                                       |
| ML-CHROME-015 | refuted | GSM-throttled drawer Sync account started with the list showing and ended while Settings was open: no progress bar on return                                                                  |
| ML-KEY-013    | settled | Pixel 3 (Android 12): volume keys give no feedback with the setting on or off; since Android 9 they adjust media volume, which never ticks. Won't file                                        |
| ML-CHROME-009 | refuted | Push off, process dead, widget header tap: cold start into the unthreaded Unified Inbox; the test thread stayed as 3 rows, no visible second load                                             |

| ML-OP-020, ML-REFRESH-004, ML-VIEW-024 | skipped | No plan impact: ML-OP-020 is fixed in the rewrite either way, the short spinner flash is animation, and an account without an Outbox can't be created through the UI |

## Needs a human

None left. The 2026-12-10 list was settled or skipped by the maintainer on 2026-12-11 (table above).
