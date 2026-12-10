# Joint audit: inventory vs rules and decisions (scope: all)

All inventory-side fixes are applied. The rule/decision items were settled on 2026-12-10 (DECISIONS.md, "Joint audit gate"), and 4.6 by the Decision A pass (TRIAGE.md, "Decision A").

Inputs: `inventory.tsv` (252 rows), `TRIAGE.md`, `DECISIONS.md`, `EXTERNAL-BUGS.md`, `DEVICE-CHECKS.md`, RFC 0010 and technical designs 0004/0005 (PR #12032 head `9ec2062`). Code references are at `90c4acceb1`. Abbreviations: LMLF = `LegacyMessageListFragment.kt`, MHA = `MessageHomeActivity.kt`.

Fix sides: **[inv]** = inventory-side (orchestrator applies after confirming); **[rule]** = rule/decision-side (queued for a maintainer).

## 1. T0 applicability of `bug-port` rows

Every `bug-port` row checked for where its cause lives. 23 of 27 are caused by list code, so `bug-port` stands. Two have their cause in kept code (1.1, 1.2), and two are retired duplicates (see 2.1).

|            Row             |                                                                                                                                                         Cause                                                                                                                                                          |              Where               |
|----------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------|
| ML-ROW-038                 | `refreshFormattedDates` only on format change (MessageListAdapter.kt:174-176, LMLF:351-355)                                                                                                                                                                                                                            | list                             |
| ML-SEL-016                 | `mode.finish()` before the action can be cancelled (LMLF:2746-2747)                                                                                                                                                                                                                                                    | list                             |
| ML-SEL-017                 | multi-account ActionMode visibility (LMLF:2613-2626)                                                                                                                                                                                                                                                                   | list                             |
| ML-SEL-021                 | row key is the representative message id, `createUniqueId(account, message.id)` (MessageListItemMapper.kt:27, 69-71), although `threadRoot` is available. Storage picks the representative (RetrieveMessageListOperations.kt:124-127), but the mapper chooses the key and the mapper is replaced (DECISIONS, Data cut) | list                             |
| ML-SWIPE-017/018/019       | LMLF:2289-2292; LMLF:1717-1747 silent refusal after the row animated out; LMLF:2326-2332 passes `threadCount` (0 by design in storage) as the dialog count                                                                                                                                                             | list                             |
| ML-SEARCH-011              | abort in `onStop` (LMLF:1890-1915)                                                                                                                                                                                                                                                                                     | list                             |
| **ML-SORT-011**            | `K9.save` writes one `sortAscending` (K9.kt:180); `loadPrefs` restores one (K9.kt:167)                                                                                                                                                                                                                                 | **kept (K9 global prefs)** → 1.1 |
| ML-REFRESH-012/013         | LMLF:2074-2078, 1439-1442; footer tappable while loading (LMLF:810-816)                                                                                                                                                                                                                                                | list                             |
| ML-OP-009/021/022          | LMLF:1678-1686; folder-wide mark-all-read from search (LMLF:2238-2253); `currentFolder` null (LMLF:2006-2025)                                                                                                                                                                                                          | list                             |
| ML-MENU-006/010/014        | LMLF:928-929; `viewItems` guard (LMLF:1469-1470); LMLF:1062-1066                                                                                                                                                                                                                                                       | list                             |
| ML-VIEW-021                | MessageListLoader.kt:41-55 (loader replaced)                                                                                                                                                                                                                                                                           | list                             |
| **ML-VIEW-027**            | the list only calls `goBack()` (LMLF:2049-2050); the host implements it as a generic Back (MHA:1301-1303), whose order collapses the search view first (MHA:847-848)                                                                                                                                                   | **kept (host)** → 1.2            |
| ML-CHROME-009/017          | LMLF:344-349; new flags cleared in `onDestroyView` (LMLF:873-875)                                                                                                                                                                                                                                                      | list                             |
| ML-KEY-003                 | `onDelete` passes `selectedMessagesCount` (LMLF:1946-1950)                                                                                                                                                                                                                                                             | list                             |
| ML-KEY-012                 | list `onArchive` gives no feedback (LMLF:1674-1686); ArchiveOperations.kt:51-56 only logs. Mixed, but the feedback choice is the list's                                                                                                                                                                                | list                             |
| ML-NOTIF-006/007           | `onActionClick = { }` (LMLF:615-616); TODO handler (LMLF:657-663)                                                                                                                                                                                                                                                      | list                             |
| ML-MENU-015, ML-CHROME-014 | retired duplicates of ML-SEARCH-011                                                                                                                                                                                                                                                                                    | see 2.1                          |

The five T0 `keep` rows (ML-OP-024, ML-SEARCH-012, ML-HOST-017, ML-HOST-018, ML-KEY-013) are correctly placed: their causes are at MessagingController.kt:2094-2098/2109-2110, MessagingController download/fulltext, MHA:1127, MHA:849 with MessageHomeAccountSelector.kt:12-13, and MHA:1051-1060.

### 1.1 ML-SORT-011's cause is in kept code (row vs rule) [rule]

- **Rows / rule:** ML-SORT-011 (`bug-port`, `human`) vs T0.
- **What goes wrong:** the implementer writes a `BUG(port)` in the new list to "replicate" a defect that the list doesn't cause. The defect comes from `K9.save` (K9.kt:180), which the new list will still call through `K9.setSortAscending` and `K9.saveSettingsAsync` (LMLF:1013-1025). The bug-port count then includes a defect that the "fix after parity" pass can't fix inside the list, and EXTERNAL-BUGS.md doesn't track it.
- **Fix:** the maintainer decided `bug-port` on 2026-12-08, before T0 existed. Ask the maintainer to re-triage it as `keep`/T0 and add it to EXTERNAL-BUGS.md (`K9.kt:167, 180`). If the new list will own global sort persistence (DECISIONS: "new common types for ... sort, mapped at the bridge"), the maintainer should say so, and `bug-port` stays.

### 1.2 ML-VIEW-027's cause is the host's Back order (row vs rule) [inv]

- **Rows / rule:** ML-VIEW-027 (`bug-port`/T3, `host`) vs T0. ML-HOST-015 (`keep`/T7) says the list's go-back request "is an ordinary Back press handled by the host in its usual order".
- **What goes wrong:** the new list must keep the `goBack` bridge behaviour (T7), so the defect reproduces without any list code causing it. A `BUG(port)` marker in the new list would point at nothing, and the post-parity fix would have to change MHA anyway.
- **Fix:** set `keep`/T0 and add `MHA:1301-1303, 847-848` to EXTERNAL-BUGS.md. Alternative for the maintainer: the new list could collapse its own search view before calling `goBack`. That would be a behaviour change in list code, which keeps it `bug-port`.

### 1.3 Same cross-folder defect likely in archive/move/copy of threads (row vs rule) [inv]

- **Rows:** ML-OP-007, ML-OP-011, ML-SWIPE-012/013, ML-KEY-001 ('m', 'v', 'y') vs ML-OP-024.
- **Evidence:** `archiveThreads` collects thread members across folders (ArchiveOperations.kt:75) but moves them with the clicked row's folder as source (ArchiveOperations.kt:47, 72-76). `moveMessagesInThread` and `copyMessagesInThread` do the same (MessagingController.kt:1841-1845, 1889). This is the mechanism confirmed for delete in ML-OP-024. ML-OP-007's note marks the cross-folder question as "Was UNKNOWN", but the device check recorded there only answered the multi-account question.
- **What goes wrong:** ML-OP-007 and ML-OP-011 say "whole thread"/"whole threads". An e2e test with a thread spanning Inbox and Sent would assert that the Sent member moves, and it would fail on legacy.
- **Fix:** restore the UNKNOWN in ML-OP-007 and add it to ML-OP-011, then run a device check with a cross-folder thread. If confirmed, split defect rows (`keep`/T0) and add them to EXTERNAL-BUGS.md.

### 1.4 T0 defects with no row of their own (row vs rule) [inv]

- **Rows / rule:** ML-HOST-002 and ML-KEY-006/007/008 vs "Defects are always split into their own row" (TRIAGE.md) and T0.
- **What goes wrong:**
  - ML-HOST-002 still says the drawer follows the list's search after "any back stack change (e.g. Back from a thread display)". The device check found the opposite: after Back from a thread opened in the Unified Inbox, the drawer highlights tb-test2/Inbox. A test written from the row fails on legacy.
  - The KEY-007 scenario, if parameterised over account types, crashes on POP3 'm' (MessageViewFragment.kt:754) with no row saying so.
- **Fix:**
  - Add ML-HOST-019 (`keep`/T0, `host`) for the stale drawer after popping a thread display, and narrow ML-HOST-002's drawer sentence to fresh opens and rotation.
  - Add "excluding the crashes in EXTERNAL-BUGS.md (POP3 'm'/'y', Outbox 'g'/'z', keys before load)" to the preconditions of ML-KEY-006/007/008, or split one T0 row for the reader crashes.

### 1.5 Defect candidate in kept code left in a note (row vs rule) [rule]

- **Row:** ML-ROW-028 note: "The relaunch carries no extras, so the user lands on the unified inbox ... not the folder they were in" (MHA:1741-1745).
- **What goes wrong:** this is either a T0 defect or intended. As it stands, nobody tracks it, and the e2e test for ML-ROW-028 has no defined end screen.
- **Fix:** the maintainer decides whether it's a defect. If yes, add a T0 row and an EXTERNAL-BUGS.md entry.

### 1.6 T0 doesn't say what the test asserts (rule vs nothing) [rule]

- **Rows / rule:** ML-HOST-017 (crash), ML-HOST-018, ML-OP-024, ML-SEARCH-012, ML-KEY-013 (all `keep`/T0, behaviour text starts with "Defect") vs T0, which says only "plumb the same events through as-is".
- **What goes wrong:**
  - `keep` means "rewrite the behaviour", so a test generator writes a differential scenario that asserts the defect, including a scenario that expects an NPE crash (ML-HOST-017).
  - When the external issue is fixed, both legacy and new fail that scenario together, and the judge's "re-run on legacy" step can't tell a regression from the fix.
- **Fix:** extend T0. Either T0 rows get no differential scenario (only a bridge-level check that the list emits the same event), or their scenario is tagged `external:<issue>` and excluded from the judge.

## 2. Retired and proposed rows

### 2.1 Retired rows still carry live triage (row vs rule) [rule]

- **Rows:** ML-MENU-015 and ML-CHROME-014 (`bug-port`/T3, both "Duplicate of ML-SEARCH-011"); ML-CHROME-010 and ML-CHROME-013 (`keep`/T9).
- **Owning rows cover them:**
  - ML-SEARCH-011 covers the hidden server-search icon, inert pull and missing footer after a stop, and cites LMLF:368, 1205, 2036-2040, 2055-2058 and 2262-2266.
  - ML-SEARCH-003 covers the search field's state restore.
  - ML-SEARCH-010 covers the abort on leaving.
  - Their notes say "Absorbs ...".
- **What goes wrong:** the `bug-port` count (the number README says to track) is 27, but there are 25 distinct defects. A generator iterating over `triage=bug-port` emits three `BUG(port)` scenarios for one defect.
- **Fix:** define a triage value for retired rows (e.g. `retired`, `triaged_by` = the owning row ID) and exclude them from counts. Until then, the orchestrator can blank the triage of the four rows.

### 2.2 ML-CLICK-002 (proposed) overlaps ML-ROW-018 (row vs row) [inv]

- **Rows:** ML-CLICK-002 vs ML-ROW-018 (star tap, thread-wide in the threaded list, 48dp target overlapping the date) and ML-ROW-017 (star hidden when stars are off or in a single account's Outbox).
- **What goes wrong:**
  - Two scenarios exist for one tap.
  - ML-CLICK-002 says "Hidden in Outbox" without qualification. ML-ROW-017 says the check uses the list's single account, so Outbox messages in unified lists still show stars (LMLF:1988-1989). A test written from ML-CLICK-002 for Unified Outbox would expect no star and fail on legacy.
  - The only new fact in ML-CLICK-002 is that the star bypasses the isActive and 200 ms guards. ML-CLICK-001's note also says this.
- **Fix:**
  - Retire ML-CLICK-002 as "Duplicate of ML-ROW-018; see that row" and keep its evidence for coverage (it uniquely cites LMLF:1553-1555 and :904).
  - Append to ML-ROW-018: "Not subject to the isActive or 200 ms open guards (ML-CLICK-001)."
  - Set ML-CLICK-002's status to `confirmed` so the file has no `proposed` rows left.

## 3. Row text that contradicts the device results

### 3.1 "Whole thread" claims vs ML-OP-024 (row vs row) [inv]

- **Rows:** ML-OP-001 ("In the threaded list each row's whole thread is deleted"), ML-SWIPE-010, ML-KEY-001 ('d' "whole thread") vs ML-OP-024. Device check: only the members in the clicked row's folder are deleted.
- **What goes wrong:** the ML-OP-001 scenario with a cross-folder thread fails on legacy. The behaviour row still holds the defect.
- **Fix:** qualify each claim as "the thread's messages in the row's folder (members elsewhere: ML-OP-024)".

### 3.2 ML-REFRESH-004 still lists the split-out defect (row vs rule) [inv]

- **Rows:** ML-REFRESH-004 (`keep`/T9) lists "any list reload" as a stop condition for the pull spinner. ML-REFRESH-014 (`accepted-difference`/T2) is that same behaviour, split out after the device check.
- **What goes wrong:** the ML-REFRESH-004 test asserts that a reload stops the spinner, which the new list is allowed not to do. The keep row and the accepted-difference row contradict each other. "The first account to finish stops it" and "any mail check finishing, for any account (unfiltered)" are defect-shaped too, but they aren't split.
- **Fix:** remove "any list reload" from ML-REFRESH-004 and point to ML-REFRESH-014. Split the multi-account early stop into a defect row for triage, or state in the row that it's intended.

### 3.3 ML-CHROME-009 includes thread display (row vs row) [inv]

- **Rows:** ML-CHROME-009 lists "thread display" among the lists that switch to threaded vs ML-VIEW-010. Device check: a threading change while a thread display is open changes nothing visible.
- **What goes wrong:** a test generated for the thread-display case asserts a visible flip that never happens on legacy.
- **Fix:** drop thread display from the behaviour and preconditions, and cite ML-VIEW-010's refutation in the note.

### 3.4 ML-SEARCH-008 says an aborted search shows no toast (row vs row) [inv]

- **Rows:** ML-SEARCH-008 ("A search aborted by interrupting its thread shows no toast") vs ML-SEARCH-010 and ML-SEARCH-011. The device logcat shows that the abort arrives as `InterruptedException` with the interrupt flag cleared. So the controller takes the failure branch (MessagingController.kt:441-442) and calls `remoteSearchFailed`, which posts the toast whenever the list still has an activity (LMLF:2410-2416).
- **What goes wrong:** the rewrite treats "abort → no failure callback" as the contract. The legacy list after Home (activity still attached) does get the failure callback, so the two lists diverge.
- **Fix:** reword to "An abort is reported as a failure by the controller (interrupt lost in `runBlocking`); the toast is posted only if the list is still attached to an activity, and was not seen on device." Keep the toast UNKNOWN.

### 3.5 Text left behind by refuted checks (row vs row) [inv]

- **ML-SEARCH-003:** its last sentence (inactive list after recreation loses the query on a second rotation) describes a case the device check found unreachable. A test author would try to build it. Delete the sentence or mark it unreachable.
- **ML-VIEW-027:** the precondition still reads "search view expanded or reader shown". The reader case was refuted. Make it "search view expanded".
- **ML-KEY-001:** the note says "'s' in phone message view is a no-op (derived from framework behaviour, not device-checked)", but ML-SEL-020's device check confirmed it. Update the note.
- **ML-HOST-017:** the note still says the row is "this T1 row". **ML-KEY-013:** the note says "Dropped ... not part of the rewrite" before the T0 re-triage. Trim both stale notes.

## 4. Rules and decisions

### 4.1 Sort rows that depend on Decision B (row vs decision) [rule]

- **Rows:** ML-SORT-007 (Sender sorts by the resolved display name; final order from the in-memory comparator), ML-VIEW-014, ML-SORT-014/015/016 (per-message sort overrides), ML-SORT-017 (thread aggregates sorted in memory). All are `keep`, with the B tag removed because "an in-memory list and DB pagination both limit results".
- **Decision:** 0004 Decision B option 1 (recommended) names exactly this tradeoff: "in-memory and DB sorting disagree (e.g. in-memory senders use resolved names, DB today cannot)". The maintainer's rationale covers result limits, not sort semantics.
- **What goes wrong:** if B picks DB pagination, the implementer either builds Paging3 with DB sort, which fails the Sender-sort and override scenarios, or keeps in-memory sorting, which contradicts B.
- **Fix:** ask the maintainer whether the B tag applies to the sort-semantics rows (ML-SORT-007 Sender part, ML-SORT-014/015/016, ML-SORT-017). If it does, they become `blocked` under T6. If not, record that B must reproduce these orders.

### 4.2 T2 fixes for reload behaviour vs DECISIONS (row vs decision) [rule]

- **Rows:** ML-REFRESH-014 (T2; its note still says "T2 vs T3 for maintainer review") and ML-VIEW-028 (T2, maintainer-confirmed).
- **Decisions:**
  - "Of the reload behaviour, fix only the debounce."
  - "Sync and remote-search progress are relayed by the shell for now."
  - T2's premise for ML-REFRESH-014 ("a UDF state derived from sync status fixes it") assumes the ViewModel owns sync state, which the Commands decision defers.
  - TRIAGE.md says a disputed row gets `unknown`.
- **What goes wrong:** the implementer drops the reload-driven spinner stop, but the shell-relayed events give the ViewModel nothing to derive a spinner from. The result is either a spinner that never stops or ad-hoc sync tracking outside the decided architecture.
- **Fix:** set ML-REFRESH-014 to `unknown` for the maintainer. Ask whether "fix only the debounce" should now read "fix the debounce and load ordering" (ML-VIEW-028).

### 4.3 Swipe rows that describe the in-motion state (row vs decision) [rule]

- **Rows:** ML-SWIPE-021 (mid-drag icon/label layout: 24dp, 12dp, 16dp, two-line ellipsis, no RTL mirroring) and ML-SWIPE-004 (colours swap past the threshold while dragging). Both are `keep`/T9 with no `animation` tag, while ML-SWIPE-006 (drag clamp) is `animation` → T4.
- **Decision / open question:** RFC 0010 asks whether the swipe animation can be altered. DECISIONS treats item animation feel as an accepted difference.
- **What goes wrong:** a Compose swipe component has to match a pixel layout that exists only during the gesture. A screenshot e2e test fails on any standard component, and if the RFC question is answered "alter it", the work is thrown away.
- **Fix:** the maintainer decides whether ML-SWIPE-021 and the in-drag half of ML-SWIPE-004 get the `animation` tag (T4), or whether T6 should name the RFC swipe question.

### 4.4 T2 boundary keeps needing a human (rule vs nothing) [rule]

- **Rows:**
  - ML-ROW-038, ML-SEL-021, ML-SORT-011 and ML-CHROME-017: T3 vs T2 (or T1) disputed, decided by hand.
  - ML-MENU-006: reviewers argued "connectivity isn't derived list data".
  - ML-REFRESH-014: still open.
- **What goes wrong:** every new staleness defect becomes a maintainer decision. Rule-based triage, which DECISIONS requires, doesn't scale.
- **Fix:** sharpen T2. It applies only when the stale value is derived from list data or settings that the new ViewModel observes under the data cut. User-created state (selection), wall-clock time, connectivity and shell-relayed progress go to T3.

### 4.5 0004 still prescribes a different query type (row vs decision) [rule]

- **Rows:** ML-HOST-001 and ML-HOST-002 ("The new list must expose the search it shows", `LocalMessageSearch`) vs 0004 "Rewrite Boundaries": don't use `SearchConditionTreeNode`, use scope + filters, remove `MessageListCache`, Paging3. DECISIONS says to reuse `LocalMessageSearch`.
- **What goes wrong:** 0005 says the implementer reads 0004. An implementer following it builds a new query type that the host's `search` getter (ML-HOST-002, ML-HOST-016) can't consume.
- **Fix:** update 0004 to point at DECISIONS, or add a "superseded by DECISIONS.md" note to it.

### 4.6 `new_state_status` is `unchecked` in every row (rule vs nothing) [rule]

- **Rows / decision:** all 252 rows vs Decision A, which "only decides whether `keep` rows become `port`".
- **What goes wrong:** once Decision A is made, no row can move to `port`, because nothing records what the new-state list already does. 0004 Appendix A has only area-level gaps.
- **Fix:** add a step, owned by the orchestrator and run before Decision A, that fills `new_state_status`. Or state that Decision A applies per area.

### 4.7 Hotkey rows outside the hotkeys area (row vs decision) [inv]

- **Rows:** ML-SEL-020 ('s'), ML-SORT-012 ('o'), ML-SORT-013 ('i'), ML-OP-019 ('d', 'g', 'z', 'm', 'y', 'v') vs the wave 2 decision "keep every hotkey ... grouped together in the `hotkeys` area".
- **What goes wrong:** the selection, sort and operations chunks would each have to build host key dispatch and the focused-row model before the hotkeys chunk exists (see 6.4).
- **Fix:** move these four rows to the `hotkeys` area (IDs stay). ML-OP-019 then merges with ML-KEY-001 (5.3).

## 5. Row vs row

### 5.1 Overlapping tap-handling rows [inv]

- **Rows:** ML-ROW-030 (tap/long-press dispatch, guards, open), ML-CLICK-001 (open, guards), ML-SEL-001 (long-press), ML-SEL-003 (tap while selecting), ML-SEL-002 vs ML-ROW-019/020 (contact picture badge and tap).
- **What goes wrong:** the rows and click chunks each implement the same tap handler, and each produces scenarios for it. Any later wording change has to be made in three places.
- **Fix:** narrow ML-ROW-030 to adapter mechanics (lookup by unique ID at tap time; long-press consumed), as was done for ML-ROW-034. Retire ML-SEL-002 as a duplicate of ML-ROW-019/020.

### 5.2 Contract rows that restate behaviour rows [inv]

- **Pairs:** ML-SEARCH-004 / ML-HOST-010; ML-HOST-011 / ML-SEL-013; ML-HOST-014 / ML-SEL-004; ML-HOST-004 / ML-CHROME-002 (FAB); ML-HOST-006 / ML-CLICK-004; ML-NOTIF-002 / ML-ROW-033.
- **Differences:** ML-SEARCH-004 and ML-HOST-010 cite different AOSP tags and lines for the Search key (`android-16.0.0_r4` PhoneWindow.java:2226-2242 vs `android-16.0.0_r1` :2230-2246).
- **What goes wrong:** duplicated e2e scenarios, and divergent citations whenever one row of a pair is edited.
- **Fix:**
  - Retire ML-HOST-010 into ML-SEARCH-004, or the reverse.
  - Make the `host` contract rows bridge-level: `observable_via` = bridge call, `test_layer` = JVM/unit, effects deferred to the cited rows.
  - Retire ML-NOTIF-002 or ML-ROW-033.

### 5.3 "Delete key" wording and the four hotkey rows [inv]

- **Rows:** ML-OP-001 ("the Delete/Backspace key"), ML-OP-019, ML-HOST-012 ("Delete ('d', Delete/Backspace)") and ML-HOST-017 ("'d', Delete") vs ML-KEY-006: only `KEYCODE_DEL` (Backspace) is a hotkey; Forward-Delete, labelled Delete on PC keyboards, is not (MHA:911).
- **What goes wrong:** a test sending `KEYCODE_FORWARD_DEL` expects a delete and fails on legacy.
- **Fix:** write "Backspace (KEYCODE_DEL)" everywhere. Make ML-KEY-001 the single owner of the key mapping, and trim ML-OP-019 and ML-HOST-012 to cross-references.

### 5.4 ML-SEL-005's note vs the overflow Select all [inv]

- **Rows:** the ML-SEL-005 note says "select all is only reachable from the ActionMode ... so the guard can't fire". ML-MENU-002 and ML-MENU-009 put Select all in the overflow menu of every list, and ML-MENU-010 is a defect caused by exactly that guard.
- **What goes wrong:** an implementer drops the empty-list guard as dead code. Select all on an empty list then starts a "0 selected" ActionMode even without a banner or footer.
- **Fix:** correct the note to say the guard is reachable from the overflow menu (ML-MENU-009/010).

### 5.5 Account chip: "unified inbox" vs any unified folder [inv]

- **Rows:** ML-ROW-016 ("only in the unified inbox or when the list is not single-account") vs ML-CLICK-004 and ML-HOST-006 ("unified folders"). The code is `isUnifiedFoldersView || !isSingleAccountMode` (LMLF:309).
- **What goes wrong:** a one-account Unified Sent test written from ML-ROW-016 expects no chip and fails on legacy.
- **Fix:** change ML-ROW-016 to say "in any unified folder".

### 5.6 Leftovers from the ML-OP-021/023 split [inv]

- **Leftovers:**
  - ML-OP-021's preconditions still say "(Spam/Trash for the empty actions)", its observable says "marked read / deleted", and its evidence includes the empty-folder code (LMLF:1074-1090).
  - ML-OP-023's observable says "marked read".
  - ML-OP-014 and ML-OP-015 still point to "Search-scope defect: ML-OP-021".
- **What goes wrong:** the ML-OP-021 `BUG(port)` scenario is parameterised over Empty Spam/Trash, which the maintainer ruled not a defect, so it asserts a defect that has been ruled out.
- **Fix:**
  - Strip the Spam/Trash wording from ML-OP-021.
  - Set ML-OP-023's observable to "DB/server: whole folder emptied".
  - Repoint ML-OP-014/015 to ML-OP-023.

## 6. Area vs area

### 6.1 `host` depends on almost every area, and almost every area depends on `host` [rule]

- **Rows:**
  - ML-ROW-015/037 need HOST-005.
  - ML-SEL-004 needs HOST-014.
  - ML-MENU-001 needs HOST-004.
  - ML-CLICK-001 needs HOST-007.
  - ML-VIEW-006/008 need HOST-009/015.
  - ML-HOST-003/004/005/009/012 depend in turn on views, rows, sort, menu, chrome and hotkeys.
- **What goes wrong:** a host chunk can't come first or last, and its e2e scenarios fail until every other area exists.
- **Fix:** when cutting chunks, put the bridge contract (HOST-001..016 as an interface plus the shell) in a first chunk with no behaviour assertions, and run the host rows' scenarios with the last chunk.

### 6.2 Cycle: click ↔ selection ↔ operations ↔ swipe [rule]

- **Edges:**
  - ML-CLICK-001 (precondition "no selection") ↔ ML-SEL-003 (uses ML-CLICK-001's guards).
  - ML-SEL-007/018 trigger ML-OP-001/005/007/010, while ML-OP-002's count comes from the selection (ML-SEL-004).
  - ML-SWIPE-010..013 call the operations, while ML-OP-003 and ML-OP-006 reset the swiped row on cancel.
- **What goes wrong:** whichever area comes first needs code from the others.
- **Fix:** operations first, as commands taking an explicit message list and count, with a "restore swiped row" event. Then click and selection as one chunk, then swipe.

### 6.3 Cycle: search ↔ refresh ↔ menu ↔ sort [rule]

- **Edges:**
  - ML-SEARCH-005..007 use ML-REFRESH-003/005/011/012, while ML-REFRESH-003 starts a server search.
  - ML-MENU-004/005/012 drive ML-SEARCH-005/009, while ML-SEARCH-001 needs ML-MENU-003.
  - ML-SORT-003 is a menu row, while ML-MENU-007 needs ML-SORT-004..006.
- **What goes wrong:** the same as 6.2.
- **Fix:** sort's domain logic first, then refresh (folder footer, progress), then menu and search together as one chunk.

### 6.4 Rows that need a later area to exist [inv]

- **Rows:**
  - ML-ROW-020 (picture tap → selection/ActionMode).
  - ML-ROW-030 (click/selection).
  - ML-ROW-018 (flag command, shared with ML-SWIPE-015 and 'g').
  - ML-ROW-033 (notifications).
  - ML-ROW-015/037 (host active message).
  - ML-ROW-034 (refresh footer text).
  - ML-VIEW-008 (host `goBack`).
  - ML-SEL-020, ML-SORT-012/013, ML-OP-019 (host key dispatch and the focused row; see 4.7).
- **What goes wrong:** a "rows" chunk implemented first can't pass these scenarios.
- **Fix:** move the hotkey rows (4.7). Tag the others with the area that must exist first (e.g. a `needs` note) so the chunk cutter can defer their scenarios.

## Area dependency table

Functional edges (an area needs another area's rows to work or to be tested). ↔ marks a cycle.

|     Area      |                                Depends on                                 |                                                                                                             Rows causing the edge                                                                                                             |
|---------------|---------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| rows          | views; selection ↔; click; host ↔; refresh ↔; notifications ↔; operations | ROW-005/006/009 on VIEW-010 and the loader; ROW-020/030 → SEL-004; ROW-030 → CLICK-001; ROW-015/037/028 → HOST-005/004 and the config relaunch; ROW-034 → REFRESH-008; ROW-033 → NOTIF-002/003/005; ROW-018 → the flag command (OP/SWIPE-015) |
| click         | rows; selection ↔; host ↔; search                                         | CLICK-001 → ROW-030, SEL-003, HOST-007/008; CLICK-003 → HOST-010 (search collapse); CLICK-004 → HOST-006                                                                                                                                      |
| selection     | rows; click ↔; operations ↔; host ↔; search                               | SEL-002 → ROW-019; SEL-003 → CLICK-001; SEL-007/018 → OP-001/005/007/010/012; SEL-004/012/013 → HOST-014/004/011; SEL-004 collapses the search view; SEL-020 → hotkeys (move, 4.7)                                                            |
| swipe         | operations ↔; selection; refresh; rows                                    | SWIPE-010..013 → OP-001/003/005/006/007/010/011; SWIPE-008/017/020 → SEL-004; SWIPE-009 → REFRESH-002                                                                                                                                         |
| operations    | selection ↔; swipe ↔; host; views                                         | OP-002/009 → SEL-004 selection count/set; OP-003/006 → swipe reset; OP-018 → host composer; OP-013..016 → VIEW-001 single-folder mode; OP-019 → hotkeys (move, 4.7)                                                                           |
| search        | menu ↔; refresh ↔; views; host ↔                                          | SEARCH-001/005 → MENU-003/004/005; SEARCH-005..007 → REFRESH-003/005/011/012; SEARCH-002/007 → VIEW-004/019; SEARCH-002/004/009 → HOST-013/010                                                                                                |
| sort          | menu ↔; host; views                                                       | SORT-003 → MENU-002/013; SORT-014..016 → HOST-005; SORT-012/013 → hotkeys (move, 4.7); reload via VIEW-023                                                                                                                                    |
| refresh       | views ↔; rows ↔; search ↔; host; swipe                                    | REFRESH-002 → VIEW-018; REFRESH-008 → VIEW-017, ROW-034; REFRESH-003/011/012 → SEARCH-005..007; REFRESH-005/006 → HOST-009; REFRESH-002 → SWIPE-009                                                                                           |
| menu          | host ↔; operations; sort ↔; search ↔; selection; views; notifications     | MENU-001 → HOST-004; MENU-008/011 → OP-013..018/022; MENU-007 → SORT-004..006; MENU-004/005/012 → SEARCH-005/009; MENU-009 → SEL-004/005; MENU-014 → VIEW-002; MENU-010 → NOTIF-002                                                           |
| views         | host ↔; refresh ↔; sort                                                   | VIEW-006/008/024 → HOST-009/015/002; VIEW-017 → REFRESH-008; VIEW-013..015 → SORT-007/008/014                                                                                                                                                 |
| chrome        | host ↔; operations; views; rows; notifications; menu; refresh             | CHROME-002/011/012 → HOST-004/005; CHROME-001 → OP-018; CHROME-007/008 → VIEW-002/010/019; CHROME-008/011/012 → ROW-025/015/037; CHROME-003/007 → NOTIF-001/004; CHROME-015 → MENU-005, REFRESH-005                                           |
| hotkeys       | host ↔; operations; selection; sort; rows; views                          | all KEY rows → HOST-012 dispatch; KEY-001/006 → OP-001/007/008/010/019; KEY-001 → SEL-004; KEY-005 → SORT-012/013; KEY-009 → ROW-015/037, VIEW-011, SORT-014                                                                                  |
| host          | every area it wires (contract)                                            | HOST-003 → views data; HOST-004 → click/menu/chrome; HOST-005 → rows/sort/views; HOST-009 → views/refresh; HOST-010/013 → search; HOST-012 → hotkeys/operations/selection/sort; HOST-014 → selection                                          |
| notifications | rows ↔; chrome; views; selection                                          | NOTIF-002 → ROW-033 adapter item; NOTIF-001/004 → CHROME-007/003; VIEW-030 runs after each load; NOTIF-002 affects the SEL-005/MENU-010 guard                                                                                                 |

Cycles: host ↔ (rows, click, selection, menu, views, chrome, hotkeys); click ↔ selection ↔ operations ↔ swipe; search ↔ refresh ↔ menu ↔ sort; rows ↔ refresh; rows ↔ notifications; views ↔ refresh. Proposed break order: bridge contract → views + rows rendering → refresh → sort domain → operations (commands) → click + selection → swipe → menu + search → chrome + notifications → hotkeys → host scenarios (6.1-6.3).

## Counts

Conflicts by kind (30):

|      Kind       | Count |             Sections              |
|-----------------|-------|-----------------------------------|
| Row vs rule     | 7     | 1.1, 1.2, 1.3, 1.4, 1.5, 2.1, 3.2 |
| Rule vs nothing | 3     | 1.6, 4.4, 4.6                     |
| Row vs decision | 5     | 4.1, 4.2, 4.3, 4.5, 4.7           |
| Row vs row      | 11    | 2.2, 3.1, 3.3, 3.4, 3.5, 5.1-5.6  |
| Area vs area    | 4     | 6.1-6.4                           |

Fixes by side:

|           Side            | Count |                            Sections                             |
|---------------------------|-------|-----------------------------------------------------------------|
| Inventory-side [inv]      | 17    | 1.2, 1.3, 1.4, 2.2, 3.1, 3.2, 3.3, 3.4, 3.5, 4.7, 5.1-5.6, 6.4  |
| Rule/decision-side [rule] | 13    | 1.1, 1.5, 1.6, 2.1, 4.1, 4.2, 4.3, 4.4, 4.5, 4.6, 6.1, 6.2, 6.3 |

