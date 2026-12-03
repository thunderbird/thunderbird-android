# RFC 0010: Modernizing the Message List

- Issue: [#11929](https://github.com/thunderbird/thunderbird-android/issues/11929)
- Related spike: [#11876](https://github.com/thunderbird/thunderbird-android/issues/11876)
- Technical designs:
  - [Composable Message List](../technical-designs/0004-composable-message-list.md)
  - [AI Rewrite Workflow](../technical-designs/0005-ai-rewrite-workflow.md)
- Status: **Proposed**

## Summary

With an AI-driven workflow, replace the `LegacyMessageListFragment` with a Jetpack Compose equivalent.

## Motivation

The existing message list is based on an outdated architecture of Android `Loader`s, has no pagination, is incompatible with the compose-based design system and theme, etc. Also, being a UI component, it can serve as a lower-stakes area for employing AI on ambitious refactors and/or rewrites (vs. higher-stakes areas like DB, networking, etc.)

Therefore, we should imagine a modern, more approachable, and more maintainable replacement and see how much we can automate to get there.

## Goals

* Maintain performance and feature parity with the legacy MessageList.
* Reduction of legacy code burden.
* Provide measurements that demonstrate the benefits or drawbacks of employing AI in this fashion (e.g. increased code quality, increase in total number of lines, cost, etc.)

## Non-Goals

* New functionality
* Re-designing or changing the message list UI/UX. At least on the first pass, using the existing legacy list for differential testing gives AI a high fidelity target for verification, and improving the design can be a quick follow-on.
* Altering code outside the message list itself, outside of tweaks needed to fake data.

## Proposal Part One: Structuring the Rewrite

* Identify architectural patterns that are a good fit for a UI rewrite (e.g. UDF) and which might not be worth the toil (e.g. explicit state machine).
* Create a new KMP feature module.
* Add behavioural tests (e2e) and performance tests/benchmarks (gfxinfo/profiler) covering the message list to prevent regressions.

See the [Composable Message List technical design](../technical-designs/0004-composable-message-list.md) for elaboration on each decision below.

### Rewrite Boundaries and Changes

In order to have a clean architecture, we should explicitly dispense with some legacy implementation choices:

* Do not use `SearchConditionTreeNode` within the new list, and replace it with a specific query type.
* Remove `MessageListCache` and prune the loaded list to roughly what's on screen.
* Replace the fragment-based dialogs triggered from the list at the same time.

Inside the boundary, we have some decisions to make:

#### Decision A: How Much of the Existing Rewrite to Keep?

1. Keep everything: state machine + VM + UI (least effort)
2. Remove state machine and replace with UDF VM + slices (mid effort; **recommended**)
3. Option C (highest effort): re-use nothing, rewrite as a new module

#### Decision B: In-memory list vs pagination

1. Paginated queries
2. Keep the in-memory list

#### Decision(s) C: What can we cut?

Can we cut any functionality to simplify the rewrite?

* Swiping left/right to take custom actions has a unique animation that we don't get out of the box with compose, can we alter it?
* Paging between emails draws data directly from the legacy message list despite being a separate screen, does anybody use this feature? It seems quite obscure.

## Proposal Part Two: AI Assistance

A big goal of this initiative is to validate a workflow where large scale rewrites like this are conducted primarily by AI with human oversight.

I would propose to do this, using Claude Code, guided by two approaches recommended from Anthropic:
1. **differential testing**: the old system/behaviour essentially is the spec, and the goal is to match the old system exactly
2. **structured workflows**: for large scale migration, we divide up the work, and each work item moves through phases until requiring human judgment.
    - **note:** The message list isn't quite big enough to justify this, my ambition is to re-use the workflow across more legacy code if successful, so investing more up front makes sense

See the [AI Rewrite Workflow technical design](../technical-designs/0005-ai-rewrite-workflow.md) for how the workflow and its verification are structured.

#### Decision D: Where does rewrite work land?

1. Behind a feature flag on `main`, relaxing the strictness of our review until we approach time to QA + release
2. A long-lived feature branch, if we're concerned about issues surfacing into non-rewrite code

## Alternatives Considered

* The toolbar above the message list is part of the UI, but sits outside the `LegacyMessageListFragment`. To simplify the rewrite and give us a cleaner boundary, this toolbar and anything else inside `MessageHomeActivity` should be kept as-is as much as possible.
* Considered driving a KMP-based UI directly for verification, but we will still need proper e2e tests that agents can use to compare legacy vs rewrite behaviour.

## Risks & Drawbacks

* Even with a human removed from the loop, code review, verification and workflow iteration will be a bottleneck.
* It seems likely we'll introduce CPU/battery usage regressions despite our best efforts, as my [earlier experiment to speed up the existing compose-based message list](https://github.com/thunderbird/thunderbird-android/issues/11972) managed to reduce dropped frames, but CPU (and thus battery) usage remained 2x over legacy. The hot paths mainly in compose's own library code, which we have no control over.
* AI might copy bugs or other undesireable behaviour from the existing implementation
* Our collective understanding of the new code will be low. However, one could argue it also frees us from the bunden of understanding the old code at the same time, so this could be a wash or even a net benefit.
* It may not be possible to iterate our way to outputting large volumes of code at the level of quality we require (i.e. we might drown in slop).
* Agent swarms and workflows are considerably more expensive than a human-in-the-loop / single-agent workflow.

### Risk Mitigation

* Chunks will be small enough that PRs are still reviewable (ish), and within those PRs, commits will be organized to ease surfacing of critical changes vs. mechanical things like Java->Kotlin conversion.
* Performance regression tests will be established with a low baseline for acceptable jankiness.
* By using reviewed behavioural inventories of the legacy code, we can aim to catch non-features or undesirables.
* By collecting code metrics, progress % and token usage, we can hopefully measure what kind of payback we're getting with the process early on.
* A capped Claude API budget (see Decision E).
* If compose list performance simply cannot reach the floor we're aiming for, we know RecyclerView + composable list items is a fallback

## Outcome

TBD
