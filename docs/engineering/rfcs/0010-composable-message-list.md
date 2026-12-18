# RFC 0010: Composable Message List

- Issue: [#11929](https://github.com/thunderbird/thunderbird-android/issues/11929)
- Related spike: [#11876](https://github.com/thunderbird/thunderbird-android/issues/11876)
- Technical designs:
  - [Composable Message List](../technical-designs/0004-composable-message-list.md)
  - [AI Rewrite Workflow](../technical-designs/0005-ai-rewrite-workflow.md)
- Status: **Proposed**

## Summary

With an AI-driven workflow, replace the `LegacyMessageListFragment` with a Jetpack Compose equivalent, reusing code where aligned with our desired UI and architecture.

## Motivation

The existing message list is [legacy code](../../architecture/legacy-module-integration.md), based on a deprecated [Loader](https://developer.android.com/guide/components/loaders), loads all emails into memory, and has XML-based views which are incompatible with our [design system](../../architecture/design-system.md) and [theme](../../architecture/theme-system.md), etc. Also, being a UI component, it can serve as a lower-stakes area for employing AI on ambitious refactors and/or rewrites (vs. higher-stakes areas like DB, networking, etc.)

Therefore, we should imagine a modern, more approachable, and more maintainable replacement and see how much we can automate to get there.

## Goals

* Maintain feature parity with the legacy MessageList.
* Maintain at least the same level of user-perceptible performance, so scrolling, loading, selection, etc.
* Reduction of legacy code burden.
* Provide measurements that demonstrate the benefits or drawbacks of employing AI in this fashion. To list some possibilities:
  * changes in code quality
  * code churn during and after the rewrite
  * proportion of bugs whose fixes landed in AI-generated code
  * increase in total number of lines
  * cost / token usage
  * project duration
  * agent wall time

## Non-Goals

* New functionality
* Re-designing or changing the message list UI/UX. At least on the first pass, using the existing legacy list for differential testing gives AI a high fidelity target for verification, and improving the design can be a quick follow-on.
* Improving code outside the message list itself; we should limit changes to those needed to fake data for tests or pass data across boundaries.

## Proposal Part One: Rewrite

Create a new KMP feature module, and back it with new behavioural tests to prevent regressions, and benchmark targets for dropped animation/scrolling frames and loading (informally referred to as jank). See the [Composable Message List technical design](../technical-designs/0004-composable-message-list.md) for more detail and open questions.

## Proposal Part Two: AI Assistance

A big goal of this initiative is to validate a workflow where large scale rewrites like this are conducted primarily by AI with human oversight. My proposal is to use Claude Code's workflows as a way to shift human judgment from the code level to the decision+verification level.

See the [AI Rewrite Workflow technical design](../technical-designs/0005-ai-rewrite-workflow.md) for how the workflow and its verification would be structured.

## Alternatives Considered

Writing the code by hand or with light AI assistance is, of course, possible. However, this rewrite is part of a backlog of legacy rewrites / modernization work that likely spans many developer-years.

Accelerating this and other rewrites frees up developer time for arguably more impactful and engaging human-led product work.

## Risks & Drawbacks

* Even with a human removed from the implementation loop, code review, verification and folding improvements back into the workflow will be a bottleneck.
* It seems likely we'll introduce CPU/battery usage regressions despite our best efforts, as my [earlier experiment to speed up the new-state message list](https://github.com/thunderbird/thunderbird-android/issues/11972) managed to reduce dropped frames, but CPU (and thus battery) usage remained 2x over legacy. The hot paths are now mainly in Compose itself, which we have no control over.
* AI might copy bugs or other undesirable behaviour from the existing implementation
* Our collective understanding of the new code will be low. However, one could argue it also frees us from the burden of understanding the old code at the same time, so this could be a wash or even a net benefit.
* It may not be possible to iterate our way to outputting large volumes of code at the level of quality we require (i.e. we might drown in slop).
* Agent swarms and workflows are considerably more expensive than a human-in-the-loop / single-agent workflow.

### Risk Mitigation

* Chunks will be reasonably scoped, and decomposed into a stack of individually reviewable PRs. [Java->Kotlin conversion](../../contributing/java-to-kotlin-conversion-guide.md) and other rote changes can get their own PR to expedite review and avoid noise. Within those PRs, commits will be organized to isolate critical changes.
* Performance regression tests will be established with a low baseline for acceptable jankiness.
* By using reviewed behavioural inventories of the legacy code, we can aim to catch non-features or undesirables.
* By collecting code metrics, progress % and token usage ($$), we can hopefully measure what kind of payback we're getting with the process as we go.
* Will use an Enterprise account with a capped budget, which can be conservatively raised if needed.
* If compose list performance simply cannot reach the bar we're aiming for, the list itself can be backed by a RecyclerView with composable list items, which works well enough

## Open Questions

Can we cut any functionality to simplify the rewrite? e.g.:
* Swiping left/right to take custom actions has a unique animation that we don't get out of the box with compose, can we alter it?
* Paging between emails draws data directly from the legacy message list despite being a separate screen, does anybody use this feature? It seems quite obscure.

## Outcome

**Proposed**: We know we're going to try this, but there are open questions in the technical design docs.
