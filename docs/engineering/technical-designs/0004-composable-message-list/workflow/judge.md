# Judge

The heaviest verification of a chunk, after review findings are fixed. The orchestrator runs it, or hands it to a fresh agent with this file, the sandbox path, the base SHA, the chunk ID, the gate's notes and the history of earlier judge rounds. Implementers and fixers don't run it.

You verify; you don't change code. Run builds in worktrees, never in the sandbox itself, and don't commit, push or post anything. If a step would need a code change to pass, that's a `FAIL` for the fixer, or `BLOCKED` for the maintainer.

## Setup

- `<kit>` is `docs/engineering/technical-designs/0004-composable-message-list`.
- Make two worktrees of the sandbox: `git -C <sandbox> worktree add <tmp>/chunk HEAD` and `git -C <sandbox> worktree add <tmp>/base <base-sha>`. Copy `local.properties` from the sandbox into each.
- Use only an emulator leased with `tb-emu` from the `thunderbird-android-testing` skill; never a physical device.

## Steps for every chunk

1. **Gate:** `python3 <kit>/workflow/scripts/gate.py <sandbox> <base-sha> <chunk-id>` passes.
2. **Full build** in the chunk worktree: `./gradlew build :quality:konsist:test --continue`. It covers both apps, all unit tests, lint, detekt, spotless and `dependencyGuard`. Record failing tasks by name.
3. **Smoke test**, until the new list replaces the legacy one: the legacy list behaves as on the base. Koin errors only surface at runtime, so this is also the last check for them. See below.
4. **Kind-specific steps** from the table below, by the chunk's `kind` in `<kit>/chunks/manifest.tsv`.

## Smoke test

- **Builds:** `./gradlew :app-thunderbird:assembleFossDebug` in both worktrees. Add K-9 (`:app-k9mail:assembleFossDebug`) when the chunk touches `app-k9mail/` or a DI module both apps include.
- **Runner:** in Claude Code, the `android-tester` agent, once per build, with a fresh install each time; any harness can follow the same brief by hand. Give it the APK, the flows, the pass criteria, "no irreversible actions pre-approved", and "release the lease".
- **Flows:**
  1. Account setup with a test account, ending on the Inbox.
  2. Drawer: list folders, switch account.
  3. Rotate; the folder is kept.
  4. Compose, Up, Discard; back on the Inbox.
  5. Unread widget tap opens the Inbox.
  6. Relaunch; the same folder opens.
  7. One more flow for each screen whose file the gate's notes list under "new injection sites".
- **Pass:** each flow behaves the same on both builds, and logcat on the chunk build has no `FATAL`, `NoDefinitionFound` or `InstanceCreationException`. A flow skipped on either build is a waiver, not a pass.

## By kind

|    Kind     |                                                                    Extra steps                                                                     |
|-------------|----------------------------------------------------------------------------------------------------------------------------------------------------|
| `legacy`    | The tests in the brief's Tests section fail at the base and pass on the chunk                                                                      |
| `prep`      | The legacy list's e2e scenarios pass unchanged. Until the e2e suite exists (#12061), the smoke test stands in for them, with a waiver              |
| `contract`  | With the flag off, the legacy list's scenarios pass unchanged; with it on, the host creates the new Fragment and survives rotation                 |
| `rewrite`   | The chunk's scenarios (its rows with an `e2e` test layer) pass on both lists, differentially; earlier chunks' scenarios still pass on the new list |
| `scenarios` | Every scenario passes on both lists                                                                                                                |

Scenario steps can't run until #12061 lands; until then they are waivers with the smoke test standing in. Benchmarks apply from chunk-07 on, under a separate plan the maintainer approves; until that plan exists, they are a waiver.

## Failures, waivers and blocks

- **FAIL:** a step ran and didn't pass. It goes to the fixer with the evidence: the command, its exit code, the first failing task or test, and at most 30 log lines.
- **WAIVED:** only for a step whose prerequisite doesn't exist yet (the e2e suite, the benchmark plan) or a UI state a fresh install can't reach. Name what stood in for it. The maintainer accepts or rejects each waiver with the chunk.
- **BLOCKED:** anything else that stops a step from running: the base doesn't build, no emulator lease, a tool missing, a check that needs a code change outside the chunk. Stop and report; don't work around it.
- **Flaky:** a step that fails and then passes on one retry. Report it as `FLAKY` with both results; don't retry again.
- A failing scenario is re-run on the legacy list. If it fails there too, it's pre-existing: record it in `<kit>/inventory/EXTERNAL-BUGS.md`, not as a chunk failure.
- A failure class is the failing task or scenario plus the exception type. Stop when one class comes back a third time, or after three judge rounds in total: queue an amendment to the brief, rulebook, checklist or a Konsist rule, and propose regenerating the chunk.

## Report

```
<report>
CHUNK: chunk-NN
ROUND: n
VERDICT: PASS | FAIL | BLOCKED
STEPS:
  <step> | <command or method> | PASS | FAIL | WAIVED | BLOCKED | FLAKY | <evidence or what stood in>
</report>
```

The orchestrator copies STEPS into the report's Judge and Waivers sections as they are.
