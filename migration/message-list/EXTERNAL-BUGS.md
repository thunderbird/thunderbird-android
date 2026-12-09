# Bugs outside the list rewrite

Defects found while building the inventory whose cause is in code the rewrite keeps (`MessageHomeActivity`, the message reader). The new list plumbs the same events through unchanged (rule T0 in `TRIAGE.md`); these need their own issues. Line references are at `90c4acceb1`.

| Inventory row | Where | Bug |
|---|---|---|
| ML-HOST-017 | `MessageHomeActivity.kt:1127` | In split view, opening a Drafts message sets `displayMode` to `MESSAGE_LIST` until the activity is recreated. The next message tap or reader close crashes (`viewSwitcher!!`, 1404, 1375); hotkeys go to the list; volume paging stops; folding no longer switches to single pane |
| ML-HOST-018 | `MessageHomeActivity.kt:849`, `MessageHomeAccountSelector.kt:12-13` | After rotation (or Back from a thread display) in a unified folder, Back leaves the app instead of opening the Unified Inbox; it only works on a fresh launch because `account` is left over from the last single account |
| ML-KEY-013 | `MessageHomeActivity.kt:1051-1060` | With volume-key navigation on, volume key-up is swallowed in every mode, so the release beep/vibration is lost where the keys don't navigate |
| ML-KEY-006/007 | `MessageViewFragment.kt:754, 773` | Hotkeys 'm'/'y' in the reader on an account that can't move/copy (POP3) crash on `check(isMoveCapable/isCopyCapable)`; the menu hides these actions, the hotkeys skip that gate |
| ML-KEY-007 | `MessageViewFragment.kt:967` | 'g'/'z' in the reader for an Outbox message crash on `check(!isOutbox)` |
| ML-KEY-006/007/008 | `MessageViewFragment.kt:642, 721, 730, 952`; `MessageViewContainerFragment.kt:57` | 'd', 'a', 'f', 'z' pressed right after opening a message crash: on device, 'a' crashed earlier still with `NullPointerException: null cannot be cast to non-null type MessageViewFragment` in `findMessageViewFragment` (child not attached yet); later in loading, `checkNotNull(message)` |
| ML-KEY-006/007/008 | `MessageViewContainerFragment.kt:48` | Any reader hotkey before the reader is resumed crashes on `check(isResumed)` |
| ML-KEY-007 | `MessageViewFragment.kt:801` | 'v' in the reader does nothing, silently, when the account has no archive folder |
| ML-OP-024 | `MessagingController.deleteThreads` | Deleting a thread from the threaded list only deletes members in the clicked row's folder (e.g. the reply in Sent stays) |
| ML-SEARCH-012 | `MessagingController` remote search download, local fulltext search | Server-search messages that matched only on body text are downloaded (structure only, no fulltext entry) but never listed |
| ML-HOST-019 | `MessageHomeActivity.kt:1259, 1486-1490` | After Back from a thread display opened in the Unified Inbox, the drawer highlights a single account's Inbox while the title says Unified Inbox |
| ML-VIEW-027 | `MessageHomeActivity.kt:1301-1303, 847-848` | When a thread display empties while its search view is expanded, the list's `goBack()` is a generic Back press whose order collapses the search view first, leaving the user on an empty thread showing 'No messages' |

Device-confirmed (DEVICE-CHECKS.md): ML-HOST-017, ML-HOST-018, ML-OP-024, ML-SEARCH-012, the drawer bug (ML-HOST-019), and the reader crashes for POP3 'm', Outbox 'g'/'z' and 'a' right after opening. The rest are confirmed from code.
