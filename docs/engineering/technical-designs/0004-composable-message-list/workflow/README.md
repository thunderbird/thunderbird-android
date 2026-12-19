# Rewrite workflow

The agent workflow from design doc 0005 ([#12032](https://github.com/thunderbird/thunderbird-android/pull/12032)), applied one chunk at a time to the chunks in `../chunks/`. It runs on a developer workstation with any agent harness: nothing here depends on hooks, permission settings or subagent configuration of a particular tool.

## Roles

|     Role     |                                       Instructions                                       |                       Can change                       |
|--------------|------------------------------------------------------------------------------------------|--------------------------------------------------------|
| Orchestrator | [orchestrator.md](orchestrator.md)                                                       | Run reports, cost log; never product code              |
| Implementer  | [rulebook.md](rulebook.md) + the chunk brief                                             | Its sandbox clone, within the chunk's allowed paths    |
| Reviewer     | [reviewer.md](reviewer.md) + [checklist.md](checklist.md)                                | Nothing                                                |
| Fixer        | [fixer.md](fixer.md)                                                                     | Its sandbox clone, only for the findings it was handed |
| Judge        | [judge.md](judge.md), run by the orchestrator or a fresh agent                           | Nothing; builds in its own worktrees                   |
| Maintainer   | Decides open questions, accepts or rejects each chunk, amends these files and the briefs | Everything                                             |

## Safeguards

Instructions alone don't stop an agent, so each rule is backed by the environment or by a check that runs afterwards:

|                               Rule                                |                                                                                     Backed by                                                                                      |
|-------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Implementers and fixers can't push, open PRs or comment on GitHub | `sandbox.sh`: a clone with no remotes and no credential helper; `.sandbox.env` points `gh` at an empty config. Agents source it in every command, or are launched with it exported |
| No physical devices                                               | `.sandbox.env` sets `ANDROID_SERIAL` to an invalid serial; only the judge leases an emulator                                                                                       |
| Stay inside the chunk; never edit the design docs, briefs or kit  | `gate.py`: changed paths must match `allow/<chunk>.txt`, and `docs/engineering/**` is always refused                                                                               |
| Module boundaries (ADR-0009), no new code in `legacy:*`           | `gate.py` dependency checks, Konsist, and the reviewer checklist                                                                                                                   |
| Legacy code is edit-only and the legacy list unchanged            | `allow/<chunk>.txt` `edit:` entries; `gate.py` notes added non-import lines there; reviewer CL-008, CL-013; judge's base-against-chunk smoke test                                  |
| Koin resolves at runtime                                          | Implementation-typed definitions with `bind` so `verify()` checks them; module DI tests resolve injected types; `gate.py` notes new injection sites; judge's smoke test            |
| No LiveData in new code                                           | `gate.py` fails added LiveData imports                                                                                                                                             |
| Agents get a healthy base and a complete allow list               | Orchestrator's base health check and allow-list pre-flight                                                                                                                         |
| Conventional Commits, one concern per commit                      | `gate.py` subject check, reviewer                                                                                                                                                  |
| Work to the brief, not to the judge                               | Implementers run quick checks only; the judge's full run happens after review, by the orchestrator                                                                                 |
| Reviewers don't change code                                       | The orchestrator checks the sandbox `HEAD` and status are unchanged after each review                                                                                              |

| The orchestrator doesn't write to GitHub | Instruction only: it runs with the maintainer's credentials, and the maintainer is present and runs every write |

A harness may add its own guards (deny rules, hooks), but the workflow must not depend on them.

## Running a chunk

The maintainer starts one agent session in the repository, with any harness, and asks it to act as the orchestrator: "Follow `<kit>/workflow/orchestrator.md` for chunk-NN" (or for the next chunk). The orchestrator starts every other agent. Its outputs:

|               Output                |                                                          Where                                                          |
|-------------------------------------|-------------------------------------------------------------------------------------------------------------------------|
| The chunk's commits                 | Branch `<chunk-id>` in the sandbox, `../msglist-sandbox/<chunk-id>` from the repository root; the maintainer fetches it |
| Run report                          | `<kit>/chunks/reports/<chunk-id>.md`                                                                                    |
| Cost row                            | `<kit>/inventory/cost-log.tsv`, plus a drafted #12068 row and `gh` command, not run                                     |
| Proposed amendments, open questions | In the report, for the maintainer                                                                                       |

## Run order for one chunk

1. Orchestrator: `scripts/sandbox.sh <chunk> <base-ref> <dir>` creates the sandbox; the base must build, and the allow list must cover every file using a symbol the brief moves.
2. Implementer works in the sandbox and commits.
3. Orchestrator runs `scripts/gate.py`. A failure goes back to the implementer once, then to the maintainer.
4. Two reviewers, in separate contexts. Disagreements go to a third reviewer, which defaults to "not confirmed".
5. Fixer applies confirmed findings. Gate again, with one retry.
6. Judge (`judge.md`). Failures go to the fixer with the evidence; a failure class coming back a third time, or a third round, stops the chunk and queues an amendment. Blocks go to the maintainer.
7. Orchestrator writes `../chunks/reports/<chunk>.md` from [report-template.md](report-template.md), records the run's cost in the report and `cost-log.tsv`, drafts the #12068 cost row, and stops. The maintainer reviews and accepts, or asks for a regeneration.

## After the workflow

Once every chunk is accepted and merged, the maintainer:

1. Measures code health per chunk (#12066) on each chunk's merged commits: the reports' SHAs change when branches are squashed or rebased.
2. Sums the per-chunk costs from `cost-log.tsv` into #12068's row of the "AI usage" table on #12013.
3. Deletes the e2e harness's state-seeding hooks along with the harness, if the harness isn't kept (#12061).
4. Extracts the workflow for reuse (#12069).

