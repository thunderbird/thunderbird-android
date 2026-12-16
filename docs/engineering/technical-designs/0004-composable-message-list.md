# Technical Design: Composable Message List

- Issue: [#11929](https://github.com/thunderbird/thunderbird-android/issues/11929)
- RFC: [RFC 0010: Composable Message List](../rfcs/0010-composable-message-list.md)
- Related design: [AI Rewrite Workflow](0005-ai-rewrite-workflow.md)
- Status: **Proposed**

## Summary

Replace the `LegacyMessageListFragment` with a Jetpack Compose equivalent in a new Kotlin Multiplatform (KMP) [feature module](../../architecture/feature-modules.md), matching the
legacy list's behaviour and performance.

## Current State

An earlier rewrite (in code called the **new-state** message list) exists behind a [feature flag](../../architecture/feature-flags.md#when-should-you-add-a-feature-flag). Its functional gaps versus the legacy
list are listed in [Appendix A](#appendix-a-functional-gaps-between-the-new-state-message-list-and-legacy).

## Proposed Design

* Identify architectural patterns that are a good fit for a UI rewrite (e.g. [Unidirectional Data Flow](../../architecture/ui-architecture.md#-unidirectional-data-flow) or UDF) and which might not be worth the toil (e.g. an explicit state machine).
* Create a new KMP feature module.
* Create new data access paths within repositories, aligned with [RFC 0007](../rfcs/0007-global-database.md).
* Make other modernizations, subject to decisions A and B below.

### Rewrite Boundaries and Changes

In order to have a clean architecture, we should explicitly dispense with some legacy implementation choices:

* Do not use `SearchConditionTreeNode` within the new list, and replace it with a specific query type comprised of a scope (unified, folder, account) + filters (text, thread, new). The full flexibility of this condition tree is never actually used anywhere.
* Remove `MessageListCache` and prune the loaded list to roughly what's on screen, as there is no need to have a global overlay of modified data if we only fetch visible data from the DB. This will require proper pagination (see Decision B below)
* There are several fragment-based dialogs triggered from the list today, and while not part of the list itself, replacing them is straightforward enough that we can do it at the same time.

### Decision A: How Much of the New-State Message List to Keep?

1. Keep everything: [explicit state machine](https://github.com/thunderbird/thunderbird-android/blob/main/core/common/src/commonMain/kotlin/net/thunderbird/core/common/state/StateMachine.kt) + [view model (VM)](../../architecture/ui-architecture.md#-viewmodel) + UI (least effort)
   * Port the new-state UI code to KMP (easy-ish, few Android-specific dependencies).
   * Add missing functionality, outlined in appendix A.
   * Has the benefit of inertia: the existing code gives AI a reference to copy from, but locks us into a fairly rigid architecture.
2. Remove state machine and replace with [UDF VM + slices](https://github.com/thunderbird/thunderbird-android/blob/main/core/ui/contract/src/commonMain/kotlin/net/thunderbird/core/ui/contract/udf/UnidirectionalSlice.kt) (mid effort; **recommended**)
   * Replace the existing state machine with a view model decomposed into slices (e.g. `SelectionSlice`, `SearchSlice`, ...) with use cases, similar to the funding screen.
   * Port the surviving UI to KMP (easy-ish, few Android-specific dependencies).
   * Add missing functionality, outlined in appendix A.
   * Has some inertia still but VM rewrite requires more oversight.
3. Re-use almost nothing (highest effort)
   * Re-use nothing except the fragment entrypoint from the new-state message list, rewriting the rest as a new module.
   * Requires a re-evaluation of architecture, UI breakdown, etc.
   * Using KMP.

### Decision B: In-memory list vs pagination

We have an opportunity now to use sensible pagination + DB-level sorting instead, with some tradeoffs:

1. Introduce pagination (**recommended**)
   * Until the [global database](../rfcs/0007-global-database.md) arrives, this would require sophisticated merging of cursors and results across account databases, but is feasible
   * Inconsistency may arise where in-memory and DB sorting disagree (e.g. in-memory senders use resolved names, DB today cannot)
   * Resolves an entire class of old issues (e.g. [#3472](https://github.com/thunderbird/thunderbird-android/issues/3472)) related to excessive memory usage.
   * Just need to choose an approach to pagination:
     * Option 1a: Use Paging3 (**recommended**)
       * Use the latest KMP-compatible version (3.4+)
       * Plug in a custom `PagingSource`
     * Option 1b: Custom pagination
       * Proposed option if Paging3 cannot be sensibly configured to work across databases or if the benefits aren't worth the amount of customization we have to do.
2. Keep the in-memory list
   * Simplest solution as some of the existing load path can be kept
   * Will need to be revisited after global database lands

## Alternatives Considered

* Rewriting the entire UI, so everything on that screen (i.e. within `MessageHomeActivity`). However, `LegacyMessageListFragment` gives us a cleaner boundary and smaller scope for the rewrite, so I consider UI in the activity but outside the fragment as out of scope. Plus, the earlier rewrite created `MessageListFragmentBridgeContract.kt`, which defines an interface between the two, passing through toolbar action mode changes, searches, etc.
* Doing the differential tests based on lightweight KMP UI JVM tests. While this might work for the newly rewritten code, we will still need [heavyweight end-to-end (e2e) tests](../../contributing/testing-guide.md#-test-types-we-dont-currently-have), which we currently lack, that agents can use to compare legacy vs rewrite behaviour.

## Migration and Rollout

No migration should be needed as the changes all work on existing data. For rollout, it only makes sense for the code to go live all at once, regardless if we gate work in progress behind a feature flag.

### Decision C: Where does rewrite work land?

1. Behind a feature flag on `main`, using stacked PRs to unblock serial work (**recommended**).
2. A long-lived feature branch, if we're concerned about issues surfacing into non-rewrite code, or want to relax our review process on `main`.

## Testing and Verification

Primarily covered in [AI Rewrite Workflow](0005-ai-rewrite-workflow.md#testing-and-verification), but we would do human-driven QA as for any new code.

## Open Technical Questions

As above:

- How much of the new-state message list to keep?
- How much of the list to keep in memory?
- Where does work in progress land, branch vs main?

# Appendix

## Appendix A: functional gaps between the new-state message list and legacy

AI generated sweep of missing functionality. Doesn't include UI differences, but we would close that gap as well.

|         Area           |                          New-state status                          |                                                                           Gap vs legacy                                                                            |
|------------------------|--------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Swipe actions          | Present (`MessageListSwipeableItem`, `MessageItemSwipeBackground`) | Unverified against the spring-back, drag clamp, no-fling and hold-off-screen behaviour. Background colours are hardcoded, with a TODO to move to the design system |
| Multi-select           | Present (state machine, selecting state)                           | No ActionMode, since the shell is not built; the TODO for select-all and restore is unresolved                                                                     |
| Sort                   | Present (sort criteria, per-account persistence)                   | Only the domain side is ported; the toast and hotkey paths are not                                                                                                 |
| Search                 | Partial (`MessageListSearchEvent`, search state)                   | Toolbar SearchView, hardware search key and back-to-collapse are host-side and not wired                                                                           |
| Pull-to-refresh        | Minimal (2 hits)                                                   | Enable rules and remote-search trigger not evident                                                                                                                 |
| Footer / load more     | Present (`MessageListFooter`, `PaginationUi`)                      | Footer status texts for remote search are not checked                                                                                                              |
| Dialogs                | Archive setup only (4 dialogs)                                     | Missing: confirm delete, confirm spam, mark-all-read, empty spam, empty trash; move/copy folder picker not confirmed                                               |
| Hotkeys                | Missing (one TODO at `MessageList.kt:74`)                          | Per-row keyboard actions and the Activity hotkey dispatch are not ported                                                                                           |
| Icons and indicators   | Partial (attachment, star, avatar, badge)                          | Answered and forwarded icons not found                                                                                                                             |
| Accessibility          | Partial (`MessageListScreenAccessibilityState`)                    | Custom swipe actions and TalkBack parity unchecked                                                                                                                 |
| Floating action button | Missing (0 hits)                                                   | Compose button and hide-on-scroll absent                                                                                                                           |
| Scrollbar              | Missing (0 hits)                                                   | Not implemented, as expected for Compose                                                                                                                           |
| Snackbars and banners  | Partial (4 hits)                                                   | Recent-changes snackbar not ported                                                                                                                                 |
| Item animation         | Minimal (1 `animateItem`)                                          | Legacy add/remove/move animations only partly matched                                                                                                              |
| Date text              | Gap                                                                | Mapper emits `"undefined"`; only the legacy adapter formats dates                                                                                                  |
| Selection restore      | Gap                                                                | TODO in `MessageListFragment`                                                                                                                                      |
| Top anchoring          | Gap                                                                | No explicit scroll-to-top when new mail arrives while at top                                                                                                       |
| Reader paging          | Not checked                                                        | Depends on the snapshot interface, which the new-state message list doesn't expose                                                                                 |

