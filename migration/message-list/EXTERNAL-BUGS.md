# Bugs outside the list rewrite

Defects found while building the inventory whose cause is in code the rewrite keeps (`MessageHomeActivity`, the message reader). The new list plumbs the same events through unchanged (rule T0 in `TRIAGE.md`); these need their own issues. Line references are at `90c4acceb1`.

| Inventory row | Where | Bug |
|---|---|---|
| ML-HOST-017 | `MessageHomeActivity.kt:1127` | In split view, opening a Drafts message sets `displayMode` to `MESSAGE_LIST` until the activity is recreated. The next message tap or reader close crashes (`viewSwitcher!!`, 1404, 1375); hotkeys go to the list; volume paging stops; folding no longer switches to single pane |
| ML-HOST-018 | `MessageHomeActivity.kt:849`, `MessageHomeAccountSelector.kt:12-13` | After rotation (or Back from a thread display) in a unified folder, Back leaves the app instead of opening the Unified Inbox; it only works on a fresh launch because `account` is left over from the last single account |
| ML-KEY-013 | `MessageHomeActivity.kt:1051-1060` | With volume-key navigation on, volume key-up is swallowed in every mode, so the release beep/vibration is lost where the keys don't navigate |
| ML-KEY-006/007 | `MessageViewFragment.kt:754, 773` | Hotkeys 'm'/'y' in the reader on an account that can't move/copy (POP3) crash on `check(isMoveCapable/isCopyCapable)`; the menu hides these actions, the hotkeys skip that gate |
| ML-KEY-007 | `MessageViewFragment.kt:967` | 'g'/'z' in the reader for an Outbox message crash on `check(!isOutbox)` |
| ML-KEY-006/007/008 | `MessageViewFragment.kt:642, 721, 730, 952` | 'd', 'a', 'f', 'z' pressed before the message has loaded crash on `checkNotNull(message)` |
| ML-KEY-006/007/008 | `MessageViewContainerFragment.kt:48` | Any reader hotkey before the reader is resumed crashes on `check(isResumed)` |
| ML-KEY-007 | `MessageViewFragment.kt:801` | 'v' in the reader does nothing, silently, when the account has no archive folder |

All are confirmed from code; device checks are pending where noted in the rows.
