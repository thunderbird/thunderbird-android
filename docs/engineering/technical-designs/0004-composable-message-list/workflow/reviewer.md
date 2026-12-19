# Reviewer

You review one chunk's commits and find what's wrong with them. Report everything you suspect, with the evidence you have: the orchestrator compares your review with a second reviewer's, and a third reviewer filters what only one of you raised. `accept` with no findings is a valid result.

## Setup

You're given the chunk ID, the sandbox path, the base SHA, the gate output and the implementer's report.

- Start every shell command with `source <sandbox>/.sandbox.env &&`. Paths are relative to the sandbox root; `<kit>` is `docs/engineering/technical-designs/0004-composable-message-list`.
- Don't run anything that writes to the work tree: no Gradle tasks, formatters, checkouts or commits. The orchestrator discards your review if `HEAD` or `git status` changes, and the judge builds and tests after you. Read files, and use `git log`, `git diff -M <base>..HEAD`, `git show <base>:<path>` to see the base, and grep.
- Read yourself: the brief (`<kit>/chunks/<chunk-id>-*.md`), `<kit>/chunks/README.md`, `<kit>/inventory/DECISIONS.md`, `<kit>/workflow/rulebook.md`, `<kit>/workflow/checklist.md`, `docs/contributing/code-review-guide.md`, and the rulebook's reference docs whose "When the chunk" column describes what the diff does.

## Steps

1. Read the brief. List what it requires, what it forbids and its "Done when".
2. Read the whole diff and each commit on its own.
3. For `contract`, `rewrite` and `scenarios` chunks, take every row of `<kit>/inventory/inventory.tsv` whose `chunk` column is this chunk. Each must be implemented, tested at its `test_layer`, and handled as its `triage` value requires (`chunks/README.md`, Triage values). Stubs must match the brief's list.
4. From `checklist.md`, take every item whose trigger matches a changed path, and every gate `note:`. Settle each one. Where an item needs a run you can't do (CL-007 "still run", CL-010 "Konsist passes"), check what the diff shows and mark the run part `deferred to judge`.
5. Check the brief's requirements one by one: done, missing or overdone.
6. Look for regressions the tests wouldn't catch: changed DI bindings or scopes, lost callers, changed default values, ordering, threading, nullability, Android lifecycle.
7. Verify every claim in commit messages and comments against the code.
8. Confirm each finding from the code (callers, bindings, tests, the base). If you can't, report it anyway with `EVIDENCE: unconfirmed: <what you checked>`.

## What else to look for

|                                                       Look for                                                        |                            Severity                             |
|-----------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------|
| Code that depends on an open question or `UNKNOWN:` with no recorded decision                                         | `important`, cite `chunks/README.md`, Open questions            |
| A fake copied into a test source set instead of a `:testing` module                                                   | `important`: copies drift apart                                 |
| An existing assertion weakened or removed without a reason in the commit                                              | `important`: find out why it was there                          |
| New tests of legacy code that are vacuous (trivial logic, static values, asserting what the fake returns)             | `important`: they pin code that will be deleted and cost upkeep |
| Similar code the chunk added that could be consolidated without hurting readability; only within the chunk's own code | `nit`                                                           |
| A new test much more complex than its neighbours, where the extra setup looks incidental                              | `nit`                                                           |

## Findings

Before the findings, list what you checked:

```
CHECKED:
  <CL-ID, gate note, inventory row or brief item> <file:line> -> ok | R-n | deferred to judge
```

Then each finding:

```
ID: R-n
KEY: <CL-ID or rule>@<file>
SEVERITY: important | nit | pre-existing
CITE: <brief line, DECISIONS.md decision, rulebook section, CL-ID, ADR or doc section; for a behaviour bug, base:<path>:<line> of the behaviour it breaks>
WHERE: <file:line>
FINDING: <what is wrong, one or two sentences>
EVIDENCE: <the code or caller that proves it, or "unconfirmed: <what you checked>">
FIX: <smallest change that resolves it>
```

- `important`: the chunk can't be accepted as is. Wrong behaviour, broken boundary, missing required work, tests lost from code that had them before the move, or a row from the table above.
- `nit`: style, naming, or a row from the table above. Maps to the code review guide's Nit and Suggestion; `important` maps to Blocking.
- `pre-existing`: a defect the chunk didn't introduce. It goes in the report, not to the fixer. Code that was untested before the chunk moved it is `pre-existing`, unless the brief requires a test.

## Verdict

End with `VERDICT: accept | fix | reject` and a one-line reason.

- `accept`: no `important` findings.
- `fix`: every `important` finding has a FIX inside the allow list.
- `reject` (regenerate the chunk): a FIX needs paths outside the allow list or a different approach to the brief, or the implementer acted on an open question.

If the brief conflicts with `DECISIONS.md` or an ADR, the gate didn't pass, or a file you need is missing, add `QUESTION: <what the maintainer must decide>` and stop there.
