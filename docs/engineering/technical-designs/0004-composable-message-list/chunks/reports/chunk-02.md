# chunk-02 report

- **Status:** passed judge, with one waiver (no e2e suite yet). Awaiting maintainer acceptance.
- **Base:** `059a8688a4` (workflow kit and reviewer, on `main` at `fb74f0127d`; the run itself used an earlier kit commit) · **Head:** `519cf5c3df` before the maintainer follow-up · **Branch:** `message-list-chunk-02-prep` (local; fetched from the sandbox)
- **Run:** 2026-12-18, about 45 minutes of agent time (13:06 to 13:50). First run of the workflow. Agents: implementer (Opus), two reviewers (Opus), tie-breaking reviewer (Sonnet), fixer (Sonnet), smoke tester (android-tester agent). The orchestrator ran the gate and the judge itself.

## Commits

|     SHA      |                                                Subject                                                |
|--------------|-------------------------------------------------------------------------------------------------------|
| `c3cec51e14` | refactor: include the drawer DI module from app-common instead of the message list DI module          |
| `d79767c552` | refactor: expose the recent changes ViewModel contract through feature:changelog:api                  |
| `49c8cc1ad7` | refactor: move DefaultFolderProvider to feature:mail:folder:api with its implementation in app-common |
| `d4c43f5d76` | fixup! (KDoc for `DefaultFolderProvider.getDefaultFolder`, R-2)                                       |
| `519cf5c3df` | fixup! (KDoc for `RecentChangesContract`, R-3)                                                        |

The commits come in the order 2, 3, 1 because item 1 was blocked partway through the run (see Proposed amendments). Squash the fixups with `git rebase --autosquash 059a8688a4`.

Summary of the change: 20 files changed, 77 insertions and 56 deletions. `legacy:ui:legacy` no longer depends on `feature:changelog:internal`. `app-common` now includes the drawer and changelog DI modules and binds `DefaultFolderProvider`. `feature:changelog:api` gains `api(core:ui:contract)` because `RecentChangesContract.ViewModel` extends `BaseViewModel`. `legacy:ui:legacy` keeps its dependency on `feature:navigation:drawer:dropdown`, but only for the host's `DropDownDrawer`.

## Gate

The gate passed twice, after the implementer and after the fixer: 5 commits, 21 paths, no markers.

## Review

| ID  |            Raised by            |   Severity   |                                    Outcome                                     |                                                                 Summary                                                                 |
|-----|---------------------------------|--------------|--------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| R-1 | B (important), A (pre-existing) | disputed     | Ruled pre-existing by the third reviewer; test added afterwards (`c1e53fa8e7`) | `LegacyDefaultFolderProvider` has no unit test, before or after the move. The brief wrongly said widget and notification tests cover it |
| R-2 | A, B                            | nit          | Fixed (`d4c43f5d76`)                                                           | KDoc on `getDefaultFolder`, including that it throws for an unknown account                                                             |
| R-3 | A, B                            | nit          | Fixed (`519cf5c3df`)                                                           | KDoc on `RecentChangesContract` and its ViewModel                                                                                       |
| R-4 | B                               | nit          | Not sent to the fixer (only one reviewer raised it)                            | `RecentChangesViewModel` could be `internal`                                                                                            |
| R-5 | A, B                            | pre-existing | Report only                                                                    | The unread widget test mocks `DefaultFolderProvider` instead of using a fake                                                            |
| R-6 | B                               | pre-existing | Report only                                                                    | `feature:mail:folder:api` exposes `AccountId` but declares `feature:account:api` as `implementation`                                    |

Reviewer A's verdict was accept and reviewer B's was fix, the only reason being R-1. Both reviewers left the sandbox unchanged.

## Judge

|                                     Step                                     |                               Command or method                                |                         Result                         |
|------------------------------------------------------------------------------|--------------------------------------------------------------------------------|--------------------------------------------------------|
| Gate                                                                         | `scripts/gate.py`                                                              | Pass                                                   |
| Full build (both apps, all tests, lint, detekt, spotless, `dependencyGuard`) | `./gradlew build :quality:konsist:test --continue`, run in a separate worktree | Pass, 8m47s; `dependencyGuard` unchanged for both apps |
| Konsist                                                                      | `:quality:konsist:test`                                                        | Pass                                                   |
| Smoke test (prep kind), base vs chunk                                        | Leased emulator (API 37), Thunderbird foss debug, fresh install each run       | Pass: no differences in 6 steps; 1 skipped on both     |

Smoke test steps, identical on both builds:

1. Account setup opens on the Inbox.
2. The drawer lists the folders, and switching account opens that account's Inbox.
3. Rotating keeps the folder.
4. Compose, then Up and Discard, returns to the Inbox.
5. Tapping the unread widget opens the account's Inbox.
6. Skipped: the recent-changes hint couldn't be triggered on either build.
7. Relaunching opens the same folder: the Unified Inbox with two accounts.

Logcat showed no `FATAL`, no Koin `NoDefinitionFound` and no `InstanceCreationException` on either build.

## Waivers

|               Step               |                                          Why it couldn't run                                           |                               What stood in for it                                |
|----------------------------------|--------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------|
| Legacy list e2e scenarios (prep) | The e2e suite doesn't exist yet (#12061)                                                               | The emulator smoke test above                                                     |
| Recent-changes hint on device    | It shows only after an upgrade with unseen changelog entries; a fresh debug install doesn't trigger it | `RecentChangesViewModelTest` (unchanged assertions) and both apps' DI graph tests |

## Maintainer follow-up

After the run, at the maintainer's request, on the same branch:

|     SHA      |                                        Subject                                         |
|--------------|----------------------------------------------------------------------------------------|
| `87f1146293` | refactor: share FakeOutboxFolderManager through feature:mail:folder:testing            |
| `c1e53fa8e7` | test: cover the LegacyDefaultFolderProvider fallback order                             |
| `963d5475e4` | refactor: bind DefaultFolderProvider and RecentChangesViewModel by implementation type |

- The fake was in `legacy:core`'s tests, and `legacy:mailstore` had two private copies; all now use the shared one.
- `963d5475e4` came out of a spike: with `factory<DefaultFolderProvider> { … }`, an unbound constructor dependency still passed `ThunderbirdDiModuleTest`; with `factory { … } bind DefaultFolderProvider::class` it fails with `MissingKoinDefinitionException`. A smoke test on a leased emulator (Inbox, Unified Inbox, drawer, compose, relaunch) showed both bindings resolve, with no Koin errors in logcat.
- `allow/chunk-02.txt` gained the new module, `settings.gradle.kts` and the `legacy:core` and `legacy:mailstore` test paths. The gate passes on the branch: 8 commits, 40 files.

## Blocks

|             Step              |                                                                                         What stopped it                                                                                          |                                                                                                                                                    Resolution                                                                                                                                                     |
|-------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `legacy:ui:legacy` unit tests | They don't compile on `main` since #12141: `MessageViewContainerFragmentTest.kt:14` passes `1L` where `MessageReference` now takes a `FolderId`. `main` CI has failed since 2026-12-18 17:10 UTC | Open: needs the one-line fix on `main`. During the run, the judge patched it locally (not committed) and the tests then passed. The prompt audit that followed made this a block: the judge no longer changes code, and the orchestrator's base health check would now stop the run before the implementer starts |

The cost-log row counts subagent tokens only; the orchestrator's own session wasn't measured. It will be re-measured when the costs are summed for #12068.

## Open questions for the maintainer

- Accept chunk-02? Before it can go up as a PR, `main` needs the `MessageViewContainerFragmentTest` fix, and the branch needs rebasing onto the updated #12116 and #12122 stack. The local kit branch rebased that stack onto the current `main`.
- The implementer went one step beyond the brief's wording: it moved the `featureChangelogDiModule` include from `LegacyUiDiModule` to `app-common`, so that `legacy:ui:legacy` can drop `feature:changelog:internal` completely. Both reviewers checked it and found it sound.

## Proposed amendments

Status: the maintainer accepted 1 to 5; they are in the kit (5 as `c1e53fa8e7`, done in this chunk rather than later). 6 is recorded in `DECISIONS.md` as a requirement for the e2e harness (#12061). The maintainer's review also added rules on legacy code, Koin bindings, shared fakes, tests and commits (rulebook, reviewer, checklist CL-013 to CL-017).

1. **Allow-list pre-flight (orchestrator).** The brief's `DefaultFolderProvider` callers were stale: `K9NotificationActionCreator` no longer uses it, and `MessageCompose.java` was missing. The implementer stopped correctly, but this cost a round trip. Before spawning the implementer, the orchestrator should grep every symbol the brief moves and check each hit against the allow list. The brief and allow list were corrected during the run.
2. **Base health check (orchestrator and judge).** Build the base, including test compilation of the modules in the allow list, before spawning the implementer. A broken `main` was found only partway through the run.
3. **Reviewer severity for untested moved code (`reviewer.md`).** Change "missing or weak tests for moved code" to "missing or weak tests for moved code that had tests before the move; untested moved code is pre-existing unless the brief requires a new test". This is the tie-breaker's suggestion, and it would have prevented the R-1 dispute.
4. **Quick-check task names (`rulebook.md`).** The app modules have flavours, so `testDebugUnitTest` is ambiguous there and `testFullDebugUnitTest` must be used. Some KMP `:api` modules report `NO-SOURCE` for `allTests` and `detekt`; the per-source-set detekt tasks are the ones that run. List the right tasks per module type.
5. **R-1 follow-up.** Add a `LegacyDefaultFolderProvider` test with fakes in the chunk that implements ML-VIEW-024, where the fallback order starts to matter.
6. **E2e harness (#12061).** The harness needs a way to show the recent-changes hint on demand, such as seeding the last-seen changelog version.

## Markers

`TODO(chunk-NN)`: 0 · `BUG(port)`: 0
