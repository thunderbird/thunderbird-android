# Technical Design: AI Rewrite Workflow

- Issue: [#11929](https://github.com/thunderbird/thunderbird-android/issues/11929)
- RFC: [RFC 0010: Composable Message List](../rfcs/0010-composable-message-list.md)
- Related design: [Composable Message List](0004-composable-message-list.md)
- Status: **Proposed**

## Summary

Create and validate an agent workflow where large scale work like the message list rewrite is conducted primarily by AI with human oversight.

## Current State

Why we can't just say, _"claude, rewrite the message list"_, because any of us could just do that today.

For myself, and I suspect others who haven't fully given in to the vibes, when I use AI locally it's an iterative process. I write code, or it writes code, and we go back and forth to converge on an acceptable solution to a problem. For a large scale rewrite, we have a dilemma: it is not sustainable to be involved in minutiae, but we also can't turn control over to a system we don't trust.

## Proposed Design

Let's try building trust. Humans iterate on the process itself, not directly on the resulting code, until the output of the process consistently clears the quality bar. Then PR review would be spot checking diffs, verifying decisions and behaviours.

I would propose to do this, using Claude Code, guided by two approaches recommended by Anthropic:

1. **differential testing**: the old system/behaviour essentially is the spec, and the goal is to match the old system exactly. We then write a single set of tests at a boundary encompassing both screens (e.g. end-to-end with [fakes](../../contributing/testing-guide.md#-fakes-over-mocks)) that pass on both the old and new implementation.
2. **structured workflows**: for large scale migration, we divide up the work, and each work item moves through phases until completion and human judgment.
   - **note:** The message list arguably isn't big enough to justify this, my ambition is to re-use the workflow across more legacy code if successful, so investing more up front makes sense.

There are probably hundreds of alternatives (software factories, OpenAI's harness, etc.) but I believe Claude represents the current state of the art, and they have validated their approaches on much larger projects than ours.

That said, frontier models change all the time, and we want to respect each developer's prerogative to choose their own tools. So we should avoid harness-specific lock-in (Claude hooks, permissions, subagent config, etc.) while still using validated approaches and the most capable models at the time of writing.

These approaches are described in these articles and repo:

1. [How Anthropic runs large-scale code migrations with Claude Code](https://claude.com/resources/articles/ai-code-migration)
2. [How the Claude Code team thinks about verification](https://claude.dev/blog/how-the-claude-code-team-thinks-about-verification/)
3. [Claude Code Migration Kit](https://github.com/anthropics/code-migration-kit-with-claude-code) (reference only; redesign variant)

In summary: agent workflows are a structured set of phases, each with its own agent, bearing context, skills, and exit criteria. We aim to load the minimal amount of context needed for each phase, block agents from bypassing phases (thereby enforcing project standards), and track progress across a large body of work. We will tweak the workflow stages (skills, prompts, verifiers, etc) based on what worked well or not.

This is also not a one-size-fits-all framework, so it will be bespoke to Android, Thunderbird, and in some cases, the rewrite itself. The toolkit just provides a reference for an overall structure that worked well on similar projects.

The phases of a single chunk of work are sketched in [Appendix B](#appendix-b-workflow-diagram), with the phases+actors being roughly:

`Human > Orchestrator > Implementer > Reviewer > Fixer > Judge`

Note that the workflow and subagent parallelism will be tuned to make it runnable on a developer workstation, and not require cloud resources beyond AI access.

The human is self-explanatory, but the rest require some setup and elaboration:

### Orchestrator

Drives the workflow and spawns the subagents, saving the human from the toil of manually going through each stage of the pipeline. Shouldn't be doing any implementation directly, only running the end-to-end (e2e) suite, and mainly acts through the agents below.

### Implementer

The implementer will have a prompt, including a rulebook for the conversion, and pointers into the message list design doc (0004) and our [architecture docs](../../architecture/README.md), so it can load the portions relevant to each task. This setup isn't entirely specific to the rewrite workflow, but our current `AGENTS.md` is more geared toward external contributors making conservative changes with AI.

The implementer verifies its own work with quick checks only: compilation, static analysis, unit tests and JVM-based KMP UI tests. It may also lease an emulator from a pool to run a single e2e scenario or ad-hoc check for the behaviour it is working on. It can run Gradle directly for these checks, while the full e2e suite and on-physical-device benchmarks will be denied by configuration. This denial serves two purposes: to allow many parallel, constrained implementers on a single developer workstation, and so that they work to the design doc instead of to the judge (i.e. prevent gaming the system).

We should also identify relevant skills we could mix in, like the official [Android skills](https://github.com/android/skills) and associated CLI. This covers general Android best practices, and also provides guidance on device testing, profiling, etc.

### Reviewer

A reviewer examines each chunk in separate contexts, adversarially, and read-only. Findings should cite the rulebook or checklist, and/or offending line of code.

The reliability checklist contains a large body of guidance used by the reviewers to catch cross-cutting issues that can't be verified automatically. These can be loaded at the agent's discretion based on task, or alternatively and more reliably, whenever files matching a pattern are modified.

Some examples with file-matching globs to prime intuition:

1. when the message list view model changes (`**/MessageListViewModel.kt`), checks if all message list mutations (e.g. delete) are applied optimistically and either kept on success or rolled back on sync failure.
2. when compose files change (roughly `**/ui/**/*.kt`), checking that any non-view model state (e.g. row swipe to reveal actions) properly survives configuration changes.
3. when tests change (`**/*Test.kt`), duplicated [test Arrange-Act-Assert blocks](../../contributing/testing-guide.md#-arrange-act-assert-pattern) and/or setup/teardown across similar tests should be consolidated.

These checks would be built-up over time as we iterate on the workflow, and could be seeded with our team's best practices, preferences, and from our project history of common message list bugs + their fixes.

A general-purpose review skill similar to the built-in `/code-review` command can also be used.

### Fixer

A lightweight agent armed with just enough context to fix a specific issue, following an e2e test failure, bug caught during review, issue noticed by the orchestrator, etc.

Applies confirmed findings only, and flags what it can't fix. Like the implementer, it may re-run a single e2e scenario but not the full suite. Doesn't need the design doc and can use a cheaper model.

### Judge

The judge is not an agent but the heaviest, held-out verification: the differential e2e suite, benchmarks, etc., run by the orchestrator once review findings are fixed. The chunk is done when its scenarios pass on both the legacy and new list.

A failing scenario is first re-run against the legacy list to rule out a harness or pre-existing bug, then handed to a fixer along with the failure evidence.

When a failure recurs (the kit's threshold is three times), we stop fixing instances: the orchestrator queues an amendment to the design doc, checklist or rulebook for the human, and the affected work might be discarded and regenerated.

Here is where we adjust the workflow instead of the resulting code.

## Testing and Verification

Testing and verification of the workflow itself is an iterative process between the human and orchestrator.

Of the code being written, we already have many such checks at our disposal, and will add more. In particular, for behaviour-based verification Anthropic recommends: quick unit+static checks, property testing, e2e tests, and reliability checklists (covered earlier).

### Static analysis

We'll only consider Kotlin analysis here, as Java should be read/delete only as per [ADR-0001](../adr/0001-switch-from-java-to-kotlin.md).

Static analysis will of course include the existing compile-time checks, including: [Detekt](../../contributing/code-quality-guide.md#detekt), [Konsist](../../contributing/code-quality-guide.md#architecture-rules), [Spotless](../../contributing/code-quality-guide.md#spotless)+ktlint, etc. If possible, we should increase strictness in the new AI-written modules, or in places we may have relaxed settings previously (e.g. [detekt with type resolution](../../contributing/code-quality-guide.md#type-resolution)), as there is no legacy code to grandfather in.

We can consider introducing new static tests, driven by say, Konsist test cases as [introduced by this recent PR](https://github.com/thunderbird/thunderbird-android/pull/11952).

### JVM UI tests

Compose Multiplatform UI tests [can run locally, on the JVM](../../contributing/testing-guide.md#-ui-tests). They are quick enough for implementers to run freely, so we should prefer them wherever they can cover a behaviour in isolation.

### e2e testing

These are the best tests for agent self-verification, but are also the type we have the fewest of. We could introduce a new e2e testing suite to be run locally for verification. Implementers and fixers may run a single scenario on a leased emulator (emulators are pooled to match the machine's resource limits), while the full suite is run only by the judge. To make these tests _differential_, the same test+harness needs to pass on the old and fail on the new, and then made to pass on both. They would likely need to be on-device, with a thin driver layer separating out actions + assertions per implementation (driving fragments+views vs compose)

These tests could be promoted to [continuous integration](../../contributing/code-quality-guide.md#-continuous-integration) (CI) after project completion, maybe in the form of a nightly run on an emulator.

### Property testing

Agents love these because they get us closer to a formal specification of what the code is supposed to do. But these would be new to our project, and it's not clear what the formal properties of a UI are. One contrived example, if we keep the explicit state machine in the new-state message list: every state+event combination could be tested and invariants checked after each.

### Performance testing

Like e2e, there are [no existing performance tests to draw upon](../../contributing/testing-guide.md#-test-types-we-dont-currently-have), so we would need to decide on an approach and add some. 

Google [provides guidance for micro- and macro-benchmarking](https://developer.android.com/topic/performance/inspecting-overview). In earlier experimentation, `dumpsys gfxinfo` was useful for detecting dropped frames, and is a better measure than CPU usage, as it relates to user-perceived smoothness. We can establish a performance baseline given the new-state message list and try to maintain it.

Performance tests may have to be exclusively local, as they are only valid on physical devices, which CI does not have. Worst case, we can throw them away after the work is done.

## Migration and Rollout

None of the workflow code itself directly impacts production, and the rollout is limited to developers. Likely in the form of `.md` files and scripts in the repo's `.claude` or managed in [Runlayer](https://mozilla.runlayer.com/build).

Rollout of the message list is covered by the sister design doc.

## Open Technical Questions

- Whether this will actually work!
- What interesting property tests could we write for the UI?
- Does anybody have any agent skills, or know of any hazards to account for before setting out?

# Appendix

## Appendix A: Work breakdown (for humans)

1. Extract a behavioural inventory from the existing message list. Each item would have a status for use in the workflow:
   - **keep**: keep the behaviour, but rewrite the old code
   - **port**: port the new-state message list as-is to the new Kotlin Multiplatform (KMP) module
   - **skip**: undesirable old behaviour
   - **done**: mark items as the agents make progress
2. Create e2e tests from the inventory, such that the old message list passes the full suite, and fails it when a behaviour-altering change is introduced.
3. Create the rulebook used by implementation agents. This would be the prompt and skills, with pointers into our existing architecture docs and the [rewrite design doc](0004-composable-message-list.md).
4. Divide the behaviours into chunks, such that each chunk is focused and workable by a small team of implementers within a few hours (not necessarily such that each chunk delivers useful functionality on its own)
5. Create the per-chunk judge: a `/verify` skill with heavyweight checks, like e2e differential tests, performance testing, "manual" testing (think exploratory testing / formal QA), etc.
6. Create the reviewer: reliability checklist, adversarial review skill, etc.
7. Create and start recording metrics per chunk (tracking velocity + quality direction) as per [#11946 - Devise module-level code health metrics](https://github.com/thunderbird/thunderbird-android/issues/11946)
8. Add additional static analysis + new Konsist tests for criteria beyond our standard set.
9. Execute the workflow
10. If successful, extract the workflow elements not specific to the message list, and prepare it for re-use

## Appendix B: Workflow diagram

This is a tweaked version of the Anthropic migration workflow for our dev environment, applied to a single chunk of work. Subagent parallelism comes in during implementation, with leading and trailing phases being largely serial.

(diagram generated by AI, for reference only as our workflow may vary)

```mermaid
sequenceDiagram
    autonumber
    actor H as Human (you)
    participant O as Orchestrator
    participant D as Disk (migration/)
    participant B as Base branch<br/>(design doc, checklist, REVIEW.md)
    participant I as Implementer
    participant R as Reviewer
    participant F as Fixer
    participant E as Emulator (tb-emu)

    H->>O: Paste kickoff prompt (chunk run)
    O->>D: Read manifest.tsv + chunk reports
    D-->>O: Next chunk = first with no done-report (e.g. chunk-07)
    O->>D: Check .claude/settings.json denies exist
    alt denies missing
        O-->>H: STOP: install settings.json or log waiver
    end

    O->>I: Spawn on chunk-07 (implementer model)
    I->>B: Read design doc
    I->>D: Grep behaviour inventory rows for chunk-07
    I->>I: Write code in chunk worktree<br/>(TODO/BUG/PERF markers where undecided)
    I->>I: Run cheap referees via Gradle<br/>(compile, detekt, unit + JVM UI tests)
    opt behaviour needs a device
        I->>E: Lease emulator, run a single e2e scenario
        E-->>I: Pass/diverge + trace
    end
    I-->>O: Done + evidence

    O->>R: Spawn two reviewers with diff (separate contexts, read-only)
    R->>B: Read checklist, keep items whose trigger matches diff (3–10)
    R->>B: Read design doc + REVIEW.md
    R-->>O: Findings (each cites a rule, checklist item, or line)<br/>tagged important / nit / pre-existing
    opt reviewers disagree
        O->>R: Third reviewer rules, defaulting to not confirmed
        R-->>O: Ruling
    end
    opt confirmed findings
        O->>F: Apply confirmed findings only
        F->>F: Re-run cheap referees
        F-->>O: Patched + evidence, or flagged as unfixable
    end

    loop Until all scenarios pass, or a failure class recurs
        O->>E: Run judge: differential e2e for chunk-07's scenario IDs<br/>(legacy vs new, normalized, approved-differences list)
        E-->>O: Pass/diverge per scenario + traces
        O->>O: Run benchmarks against baseline (physical device)
        opt divergences or regressions
            O->>F: Fix from failure evidence
            F-->>O: Patched + evidence
        end
    end
    opt same failure class seen three times
        O->>D: Stop fixing, queue amendment, propose regenerating the chunk
    end

    O->>D: Write chunks/chunk-07/REPORT.md (receipts, marker counts)
    O->>D: Append amendment queue (recurring findings → proposed design doc / checklist / Konsist rule / scenario / inventory row)
    O->>D: Append cost-log.tsv row
    O-->>H: Gate report: burndown, divergences, amendment queue
    Note over O: Workflow exits here — no waiting on the human

    H->>B: Apply approved amendments (chunks can't modify base branch)
    H->>D: Log deviations, mark chunk-07 accepted / regenerate
    H->>O: Re-paste prompt → resumes from disk at next chunk
```

