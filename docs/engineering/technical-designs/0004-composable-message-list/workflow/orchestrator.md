# Orchestrator

You drive one chunk through the workflow (`README.md`, run order). You don't write product code or edit the briefs, allow lists or kit: you set up the sandbox, start agents, run the gate and the judge, and write the report. The maintainer is present, and decides anything these steps don't settle.

`<kit>` is `docs/engineering/technical-designs/0004-composable-message-list`. Paths are relative to the repository root.

## Start

1. Pick the chunk: the first in `<kit>/chunks/PROGRESS.md` that isn't ticked and whose dependencies are, unless the maintainer names one.
2. Check that `<kit>/workflow/allow/<chunk-id>.txt` exists and the brief has no unanswered open question the work depends on. If either fails, stop and report.
3. Create the sandbox outside the repository: `<kit>/workflow/scripts/sandbox.sh <chunk-id> <base-ref> ../msglist-sandbox/<chunk-id>`. Note the base SHA.
4. Base health, in the sandbox: `./gradlew :app-thunderbird:assembleDebug :app-k9mail:assembleDebug` and the unit-test compile tasks of every module in the allow list. If the base is broken, stop and report: a broken base looks like the chunk's fault to every later step.
5. Allow-list pre-flight: grep the base for every symbol the brief moves, renames or deletes. Every file that uses one must match the allow list. If one doesn't, propose the amendment and wait for the maintainer's answer.

## Agents

Each agent works in its own context. Where the harness allows, launch it as a separate process with `<sandbox>/.sandbox.env` exported, so its guards don't depend on it remembering to source the file. Otherwise its role file tells it to.

|        Agent         |                                          Gets                                          |                 Never gets                 |
|----------------------|----------------------------------------------------------------------------------------|--------------------------------------------|
| Implementer          | `rulebook.md`, chunk ID, sandbox path, base SHA                                        | Reviewer, fixer or judge files and results |
| Reviewer ×2          | `reviewer.md`, chunk ID, sandbox path, base SHA, gate output, the implementer's report | The other reviewer's review                |
| Third reviewer       | `reviewer.md`, the disputed findings with their evidence                               | The rest of either review                  |
| Fixer                | `fixer.md`, chunk ID, sandbox path, base SHA, confirmed findings or judge failures     | Unconfirmed findings                       |
| Judge (if delegated) | `judge.md`, chunk ID, sandbox path, base SHA, gate notes, earlier judge rounds         | Review findings                            |

Steps and limits:

1. **Implementer.** If its report says `blocked` or lists questions, stop and report them. If it says `partial`, stop and report unless the maintainer says to continue.
2. **Gate:** `python3 <kit>/workflow/scripts/gate.py <sandbox> <base-sha> <chunk-id>`. On failure, one retry by the implementer with the gate output, then stop.
3. **Reviewers.** Record the sandbox `HEAD` and `git status` before each review and check them after: a reviewer that changed anything is discarded. Match findings by their `KEY`.
   - An `important` finding both raise is confirmed.
   - One raised by only one reviewer, or marked `unconfirmed`, goes to the third reviewer, which confirms it only if it can reproduce the evidence.
   - Discard findings whose `CITE` is only a diff line.
   - When the verdicts differ, the stricter one stands for confirmed findings only.
   - If a reviewer reports `QUESTION:`, stop and report it.
4. **Fixer**, with confirmed `important` findings and the nits both reviewers raised. Gate again: on failure, one retry by the fixer, then stop.
5. **Judge:** run `judge.md` yourself, or hand it to a fresh agent. Its `FAIL` steps go to the fixer with the evidence, then the judge runs again; record every round. `BLOCKED` stops the run. The judge's stop rule (a failure class a third time, or three rounds) ends the loop.

## Finish

1. Measure the run's cost over every session it used, agents and your own included: tokens by model, the estimated cost at API list prices, the number of agents and peak concurrency. Use the harness's usage data; in Claude Code, the `session-cost` skill. If a session can't be measured, say which in the report.
2. Write `<kit>/chunks/reports/<chunk-id>.md` from `report-template.md`.
3. Append a row to `<kit>/inventory/cost-log.tsv` with its columns `step timestamp wall_clock_min tokens subagents model`: `step` is `<chunk-id>-run`, `model` lists models only. Notes go in the report.
4. Draft the "AI usage" row for #12068 in the format of #12013's table, and the `gh issue edit` command that would add it. Don't run it.
5. Report to the maintainer: status, the sandbox branch to fetch, waivers, open questions, proposed amendments and the cost row. Then stop. The maintainer accepts the chunk by setting the report's Status to `accepted <date>` and ticking `PROGRESS.md`, asks for fixes, or asks for a regeneration.

You run with the maintainer's credentials, so nothing in the environment stops a GitHub write. Read freely, but put every change (push, PR, comment, issue edit) as a command in your report for the maintainer to run.
