# Technical Design: AI Rewrite Workflow

- Issue: [#11929](https://github.com/thunderbird/thunderbird-android/issues/11929)
- RFC: [RFC 0010: Composable Message List](../rfcs/0010-composable-message-list.md)
- Related design: [Composable Message List](0004-composable-message-list.md)
- Status: **Proposed**

## Summary

The secondary goal of the message list rewrite is to validate a workflow where large scale work like this is conducted primarily by AI with human oversight.

## Current State

Why we can't just say, _claude, rewrite the message list_, because any of us could do that today.

For myself, and I suspect others who haven't fully given in to the vibes, when I use AI locally it's an iterative process. I write code, or it writes code, and we go back and forth to converge on an acceptable solution to a problem. For a large scale rewrite, we have a dilemma: it is not sustainable to be involved in minutiae, but we also can't turn control over to a system we don't trust.

## Proposed Design

Let's try building trust. Humans iterate on the process itself, not the resulting code, until we are confident the output of the process clears the quality bar, then we only verify decisions and behaviours.

So I would propose to do this, using Claude Code, guided by two approaches recommended from Anthropic:
1. **differential testing**: the old system/behaviour essentially is the spec, and the goal is to match the old system exactly
2. **structured workflows**: for large scale migration, we divide up the work, and each work item moves through phases until requiring human judgment.

The approaches are described in these articles and repo:

1. [How Anthropic runs large-scale code migrations with Claude Code](https://claude.com/resources/articles/ai-code-migration)
2. [How the Claude Code team thinks about verification](https://claude.dev/blog/how-the-claude-code-team-thinks-about-verification/)
3. [Claude Code Migration Kit](https://github.com/anthropics/code-migration-kit-with-claude-code)

Agent workflows are a structured set of phases, each with its own context, skills, and exit criteria/verification. We aim to load the minimal amount of context needed for each phase, block agents from bypassing phases (i.e. making decisions that go against project standards), and track progress across a large body of work. We will tweak the workflow stages (skills, prompts, verifiers, etc) based on what worked well or not. This is also not a one-size-fits-all scenario, so it will be bespoke to this project and in some cases, the rewrite itself. Although the toolkit prescribes an overall structure that worked well on similar projects.

The phases of a single chunk of work are sketched in [Appendix A](#appendix-a-workflow-diagram).

### Addressing quality gaps

Three phases of the workflow have quality  addressing quality: th

Because it is not possible to distill all good practices and patterns that we follow into our architecture docs, AI will require extra nudging to maintain high quality. However, dumping all the architecture and supplementary docs into every agent's context lowers the odds of it following each directive. So we need in effect a router that indicates the skills and docs to read based on the task at hand.

### Reliability checklists

These are checks used in adversarial review used to catch cross-cutting issues that can't be verified automatically.

Some examples with globs to prime intuition:
1. for any change to the message list view model (`**/MessageListViewModel.kt`), checks if all message list mutations (e.g. delete) are applied optimistically and either kept on success or rolled back on sync failure.
2. if compose files are modified (roughly `**/ui/**/*.kt`), checking that any non-VM state (e.g. a collapsed section) properly survives configuration changes.
3. if tests are modified (`**/*Test.kt`), duplicated test AAA blocks and/or setup/teardown across similar tests should be consolidated

These checklists would be built-up over time as we iterate on the workflow, and could be seeded with our team's best practices or even preferences, and by taking inventory of common bugs + their fixes.

## Migration and Rollout

### Work breakdown

1. Extract behavioural inventory from the existing message list. Each item would have a status for use in the workflow:
    - **keep**: from-scratch rewrite 
    - **port**: from previous rewrite
    - **skip**: undesirable old behaviour
    - **done**: as the agent makes progress
2. Divide the behaviours into chunks, such that each chunk is focused and workable by a small team of agents within a few hours (not necessarily such that each chunk delivers useful functionality on its own)
3. Create the rulebook used by implementation agents. This would be skills and/or prompts with pointers into our existing architecture docs and the [rewrite design doc](0004-composable-message-list.md).
4. Create a per-chunk judge: a verification skill involving e2e tests, static analysis
5. Create a reviewer: using the reliability checklist 
4. Create and start recording per-module code quality metric (tracking velocity)
5. Do the thing
6. Extract the workflow elements not specific to the message list for re-use

## Testing and Verification

In particular, for behaviour-based verification Anthropic recommends: e2e tests, property testing, and reliability checklists (above).

### Static analysis

We'll only consider Kotlin analysis here, as Java should be read/delete only.

* Static analysis and compile-time checks, including: Detekt, Konsist, Spotless+ktlint, etc.
    * If possible, we should increase strictness in places we may have relaxed settings previously (e.g. detekt w/ type resolution) specifically on new AI-written modules as there is no legacy code to grandfather in

* We can introduce new static tests, driven by say, Konsist test cases as [introduced by this recent PR](https://github.com/thunderbird/thunderbird-android/pull/11952).

### e2e testing

These are the best tests for agent self-verification, and also the type we have the fewest of. We could introduce a new e2e testing suite to be run locally for verification. To make these differential tests, the same test+harness needs to pass on both the old and new list, meaning they would likely need to be on-device, with a thin driver layer separating out actions + assertions per implementation.  

### Property testing

Would be new to the project. One potential application, if we keep the explicit state message in the new-state message list: every state+event combination could be tested.

### Performance testing

`glxinfo` was useful for detecting dropped frames, and is a better target than CPU measurements, as it relates to user-perceived smoothness.

## Open Technical Questions

TBD

# Appendix

Everything generated by AI has been stuffed into this appendix and can be skimmed or skipped.

## Appendix A: Workflow diagram

This is the default Anthropic migration workflow applied to a single chunk of work. Subagent parallelism comes in during implementation, with leading and trailing phases being serial.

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
    participant BD as Build daemon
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
    I->>BD: Request cheap referees (compile, detekt, unit tests)
    BD-->>I: Results file (agents never run Gradle directly)
    I->>E: verify skill: boot, open list, drive chunk flows
    E-->>I: Screenshots + step trace
    I-->>O: Done + evidence

    loop Up to 3 review rounds
        O->>R: Spawn with diff + previous rounds' findings
        R->>B: Read checklist, keep items whose trigger matches diff (3–10)
        R->>B: Read design doc + REVIEW.md
        R-->>O: Findings (each cites a rule, checklist item, or line)<br/>tagged important / nit / pre-existing
        alt no important findings
            O->>O: Exit loop
        else findings
            O->>F: Apply confirmed findings only
            F->>BD: Re-run cheap referees
            BD-->>F: Results
            F-->>O: Patched + evidence
        end
    end
    alt still failing after round 3
        O->>D: Record escalation in chunk report
    end

    O->>BD: Run judge: differential E2E for chunk-07's scenario IDs<br/>(legacy vs new, normalized, approved-differences list)
    BD->>E: Run scenarios on both screens
    E-->>BD: Traces
    BD-->>O: Pass/diverge per scenario

    O->>D: Write chunks/chunk-07/REPORT.md (receipts, marker counts)
    O->>D: Append amendment queue (recurring findings → proposed design doc / checklist / Konsist rule / scenario / inventory row)
    O->>D: Append cost-log.tsv row
    O-->>H: Gate report: burndown, divergences, escalations, amendment queue
    Note over O: Workflow exits here — no waiting on the human

    H->>B: Apply approved amendments (chunks can't modify base branch)
    H->>D: Log deviations, mark chunk-07 accepted / regenerate
    H->>O: Re-paste prompt → resumes from disk at next chunk
```
