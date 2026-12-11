# Implementation chunks

The Compose message list rewrite cut into chunks (issue [#12063](https://github.com/thunderbird/thunderbird-android/issues/12063)), following design doc 0005, Appendix A, step 4. A small team of implementer agents should be able to finish each chunk in a few hours. A chunk doesn't have to deliver useful functionality on its own.

## Files

|             File             |                                                What                                                 |
|------------------------------|-----------------------------------------------------------------------------------------------------|
| `manifest.tsv`               | One row per chunk, in implementation order: `id`, `title`, `kind`, `depends_on`, `brief`            |
| `chunk-NN-*.md`              | Brief per chunk: goal, what it builds on, scope, allowed stubs, tests, done-when and open questions |
| `../data-layer.md`           | Data-layer design that chunks 03, 04, 06 and 07 are cut from                                        |
| `PROGRESS.md`                | Checklist of chunks, ticked as their PRs merge                                                      |
| `check.py`                   | Checks the manifest against the inventory and prints rows per chunk                                 |
| `../inventory/inventory.tsv` | The `chunk` column assigns each live row to exactly one chunk (`-` for retired rows)                |

Run `python3 check.py` after changing the manifest or the `chunk` column. It fails if a live row has no chunk or a chunk that isn't in the manifest, if a retired or skipped row has a chunk, if a brief is missing, or if a chunk depends on a later one.

## Tracking

`PROGRESS.md` is the checklist of chunks; tick a chunk when its PR merges. [#12068](https://github.com/thunderbird/thunderbird-android/issues/12068) tracks the rewrite as a whole. A chunk gets its own issue only when it starts or needs discussion. The workflow reads its state from `manifest.tsv` and the per-chunk reports, not from issues.

## Kinds

- `legacy`: a fix in legacy code, before any rewrite chunk.
- `prep`: a preparatory move in existing code, with no inventory rows.
- `contract`: the module, the bridge contract and the Fragment shell.
- `rewrite`: implements its rows in the new module.
- `scenarios`: runs the host scenarios once every area exists.

## Rules for every chunk

- **Rows are the spec.** A chunk is done when every row with its `chunk` value is implemented and tested at the row's `test_layer`. Briefs point at rows and don't restate them.
- **Triage values** (`../inventory/TRIAGE.md`):
  - `keep`: written fresh in the new module.
  - `port`: start from the new-state list's UI code. All of the row's logic is still implemented in the new ViewModel.
  - `bug-port`: reproduce the defect, mark it `BUG(port)` in code, and assert the defect in the test.
  - `skip`: not implemented; the row has no chunk.
  - `accepted-difference`: don't reproduce the defect. Test the fixed behaviour where the row describes one; animation rows assert start and end states only.
  - T0b rows (`test_layer` = `JVM (bridge)`): plumb the events through as-is, with a JVM check that the new list makes the same bridge calls as legacy. No e2e scenario.
- **Independently testable:** everything a row needs to be implemented and tested comes from rows in the same or an earlier chunk, from code the rewrite keeps (host, reader, backend), or from the contract (chunk-05). Implementers never have to judge whether a row is testable yet.
- **Open questions are not decisions.** A brief's "Open questions (maintainer decides)" section and any `UNKNOWN:` in a row's notes are for a maintainer. The recommendations are input for that decision, not defaults. An implementer must not act on one. Stop, and raise it in the chunk report before writing code that depends on it. A maintainer records the decision in the brief or the row, and only then is it in scope.
- **Stubs:** a chunk may stub behaviour that a later chunk owns, marked `TODO(chunk-NN)` with the owning chunk. Each brief lists the stubs it expects. No row of the current or an earlier chunk may depend on a stub.
- **Scenario IDs:** a row's e2e scenario ID is its inventory ID. The chunk's scenarios are its rows with an `e2e` test layer.
- **Feature flag:** all new code is behind the rewrite's feature flag (chunk-05) until rollout.
- **Base:** new code lives outside `legacy:*`, in the new KMP module (`../inventory/DECISIONS.md`, Architecture).

