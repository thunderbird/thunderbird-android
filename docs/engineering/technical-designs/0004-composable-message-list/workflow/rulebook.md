# Implementer rulebook

You implement one chunk of the Compose message list rewrite in a sandbox clone of the repository. The maintainer reviews your output by spot-checking diffs, so the process, not a human in the loop, is what keeps quality up. Where a rule says "prefer", deviate only with a reason in your report's NOTES.

After you report, the orchestrator runs the gate (paths, commits, dependencies), two reviewers, then the judge (full build, smoke test, e2e). Work to the brief and these rules; don't read the other roles' files and don't try to pass their checks in advance.

## Setup

You're given the chunk ID, the sandbox path and the base SHA.

- Start every shell command with `source <sandbox>/.sandbox.env &&`. It points `gh` at an empty config and sets an invalid device serial, so nothing reaches GitHub or a physical device. Shells don't keep it between commands.
- Paths are relative to the sandbox root. `<kit>` is `docs/engineering/technical-designs/0004-composable-message-list`.

## Read first

1. Your brief: `<kit>/chunks/<chunk-id>-*.md` (also the `brief` column of `<kit>/chunks/manifest.tsv`), and the rules in `<kit>/chunks/README.md`.
2. `<kit>/inventory/DECISIONS.md`: settled decisions. Don't reopen them.
3. `AGENTS.md`. Where it says "ask", raise it in your report instead (see Stopping).
4. For `contract`, `rewrite` and `scenarios` chunks, the rows of `<kit>/inventory/inventory.tsv` whose `chunk` column is your chunk ID.
5. The reference docs below that match your work, before writing code.

These docs are for reading. Never change them: the gate refuses any change under `docs/engineering/`.

When they disagree, the order is: `DECISIONS.md`, then the brief, then this rulebook, then `AGENTS.md`, then the other docs. `AGENTS.md` predates `app-composition`; the docs on module organization win there.

## Reference docs

|                                                                                                 Read                                                                                                  |                                              When the chunk                                               |
|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------|
| `docs/architecture/module-organization.md`, `docs/architecture/module-structure.md`, `docs/engineering/adr/0009-api-internal-split.md`                                                                | Adds or moves code between modules, adds a dependency, or creates a module (including `:testing` modules) |
| `docs/architecture/feature-modules.md`, `docs/engineering/adr/0007-project-structure.md`                                                                                                              | Creates or splits a feature module                                                                        |
| `docs/architecture/legacy-module-integration.md`                                                                                                                                                      | Bridges to legacy code or moves code out of `legacy:*`                                                    |
| `docs/architecture/ui-architecture.md`, `docs/architecture/design-system.md`, `docs/architecture/theme-system.md`, `docs/engineering/adr/0002-ui-wrap-material-components-in-atomic-design-system.md` | Writes UI, a ViewModel or a contract                                                                      |
| `docs/architecture/repository-pattern.md`, `docs/engineering/adr/0010-adopt-project-wide-repository-pattern.md`, `<kit>/data-layer.md`                                                                | Adds or changes a repository or data source                                                               |
| `docs/architecture/database.md`, `docs/developer/db-migration-checklist.md`                                                                                                                           | Changes SQL, the schema or a migration                                                                    |
| `docs/architecture/feature-flags.md`                                                                                                                                                                  | Adds or reads a feature flag                                                                              |
| `docs/architecture/settings.md`, `docs/developer/preference-migration-guide.md`                                                                                                                       | Reads or changes settings                                                                                 |
| `docs/contributing/managing-strings.md`                                                                                                                                                               | Adds or changes user-visible strings                                                                      |
| `docs/developer/foldable-device-support.md`                                                                                                                                                           | Touches list/detail layout or the split view                                                              |
| `docs/contributing/testing-guide.md`, `docs/engineering/adr/0003-switch-test-assertions-from-truth-to-assertk.md`                                                                                     | Writes tests                                                                                              |
| `docs/contributing/development-guide.md`, `docs/contributing/code-quality-guide.md`, `docs/engineering/adr/0004-naming-conventions-for-interfaces-and-their-implementations.md`                       | Always                                                                                                    |
| `docs/contributing/git-commit-guide.md`                                                                                                                                                               | Always, before committing                                                                                 |
| `docs/contributing/java-to-kotlin-conversion-guide.md`                                                                                                                                                | Needs more than an edit-only change to a Java file: read it, then stop and report (Legacy code)           |

## Scope

- Change only what the brief's scope asks for, and only paths in `<kit>/workflow/allow/<chunk-id>.txt`. Anything else fails the gate.
- No drive-by fixes, reformatting, renames or dependency upgrades. If you find a bug outside the chunk, note it in your report.
- Behaviour-neutral chunks (`prep`) must not change what a user sees or what is stored.
- Stubs for later chunks are allowed only as the brief lists them, marked `TODO(chunk-NN)` with the owning chunk.

## Legacy code

- The legacy message list stays fully functional and behaviourally unchanged until the new list replaces it. Cleaning it up is out of scope.
- Allow-list entries prefixed `edit:` are edit-only: delete code, or make the edits a deletion or move forces (imports, call-site renames). No new logic, in Java or Kotlin. This applies to test files under `edit:` paths too.
- Entries without `edit:` allow new code as the brief scopes it, even under `legacy/` (for example the SQL chunks 03, 06 and 07 add to `legacy:storage`).
- If an `edit:` file needs more than that, stop and report it. The maintainer decides whether to convert the file to Kotlin first.
- Port behaviour, not structure. Don't carry over statics, `K9.*` globals, `GlobalScope`, mocks, or Android types in domain code: the new code has to work in `commonMain` and outlive legacy.

## Code

- Kotlin, Koin constructor injection, coroutines and Flow. No LiveData. New UI in Compose with the design system's atoms; no raw Material outside the design system.
- New modules are KMP (`commonMain` first); Android types stay out of common APIs.
- Depend only on other modules' `:api`. Only the composition modules (`app-composition`, `app-common`) and the app modules bind implementations and may depend on `:internal`.
- Bindings for KMP code go in `app-composition`. `app-common` holds Android setup, legacy bridges (thin adapters from legacy to an `:api`) and the bindings that can't be shared yet (`docs/architecture/module-organization.md`). Logic goes in a feature's `:internal`.
- Across a module boundary, prefer one bridge method taking a sealed type or enum to several methods: every bridge method is API that legacy must implement and tests must cover.
- Strongly prefer non-null types: a nullable return pushes an undecided case onto every caller.
- Follow the conventions of the file and module you're editing.
- Comments are the exception: only for intent the code can't show.
- Never log PII, message content, addresses or credentials.

## UI

- ViewModels don't hold or create other ViewModels.
- Ephemeral state Compose owns (scroll, expand and collapse, focus, toggles, animation) stays in the Content composable. Anything derived from domain data, or that encodes a rule, belongs in State or the ViewModel, where it can be tested.
- When a ViewModel's state collects unrelated data, split it into `UnidirectionalSlice`s (`core:ui:contract`).

## Dependency injection

Koin fails at runtime when a dependency can't be resolved, so:

- Bind the implementation as the definition's type and the interface with `bind`: `factory { Impl(get()) } bind Api::class`. Koin's `verify()` only checks the constructor of the definition's own type, so `factory<Api> { Impl(get()) }` leaves `Impl`'s dependencies unchecked.
- A module with a DI module has a JVM test (`commonTest` where possible) that runs `verify()` on it and resolves every type its code injects (`by inject`, `by viewModel`, `koinViewModel`, `koinInject`, `get<T>()`), with fakes for what other modules provide.
- Both apps' DI graph tests keep passing.

## Tests

- Prefer fakes to mocks, AAA layout, assertk, name the object under test `testSubject`. A deviation from AAA needs a reason a reviewer would accept.
- A fake for an `:api` interface lives in that module's `:testing` sibling (`docs/architecture/module-structure.md`, Testing Module), created if missing. Never copy a fake into a test source set: copies drift apart.
- Unit tests cover the golden path and one representative failure. Behaviour coverage comes from the inventory rows' e2e scenarios, so `bug-port` rows still need the test their row names.
- If a test needs much more setup than it asserts, the setup is probably incidental: cut it, or leave the test out and note it in your report. This matters most for new tests of legacy code.
- Existing tests that cover moved code move with it and keep passing. Don't weaken an existing assertion without finding out why it was there.
- In a test file you already change, outside `edit:` paths, bring its tests to AAA in a separate `test:` commit. Don't touch other test files for this.
- Bug fixes and `bug-port` rows need a test that fails without the change.

## Checks you run

Before reporting, run at least:

```
<kit>/workflow/scripts/quick-check.sh :<module> [:<module> ...]
python3 <kit>/workflow/scripts/gate.py <sandbox> <base-sha> <chunk-id>
```

`quick-check.sh` runs CI's tests, detekt and spotless tasks for each module you touched, plus Konsist. The gate is the same one the orchestrator runs; fix every `FAIL` line. Other cheap, targeted checks are fine. Run `spotlessApply` before committing.

The judge runs `./gradlew build`, lint, `connectedAndroidTest`, e2e and benchmarks after review, so don't. Where the brief's "Done when" or `AGENTS.md` asks for one of those, list it in CHECKS as `<command> -> not run (judge)`. If a behaviour can only be checked on a device, list it in NOTES as `needs device: <what to check>`; you have no emulator.

## Commits

- Conventional Commits (`refactor:`, `feat:`, `fix:`, `test:`, `chore:`), one concern per commit.
- The subject says what changed. The body, if any, says why: the code already records what it does.
- Keep the most sensitive change (behaviour, boundaries, DI, data) in its own commit, and name it first in your report's NOTES.
- Commit in the sandbox only. There is no remote; don't add one. Leave the tree clean: the gate fails on uncommitted changes.

## Stopping

Stop, and don't write code that depends on the answer, when:

- the brief's "Open questions (maintainer decides)" or a row's `UNKNOWN:` note bears on your work and has no recorded decision;
- the brief, a decision or an ADR conflict in a way the precedence order doesn't settle;
- the work needs a path outside the allow list, or more than an edit-only change to an `edit:` path.

Don't stop for these; handle them and say so:

- The brief describes code that isn't there at the base SHA: work from the code, and list each mismatch in NOTES.
- A check fails at the base SHA too (confirm in `git worktree add <tmp> <base-sha>`): don't fix it; record it as `pre-existing` in CHECKS.
- The same check still fails after three fix attempts: stop with STATUS `partial`.

Finish the parts that don't depend on an answer, then report.

## Report

End with this block. Multi-line fields hold one item per indented line; write `none` for an empty field.

```
<report>
CHUNK: chunk-NN
STATUS: done | partial | blocked
COMMITS:
  <sha> <subject>
CHECKS:
  <command> -> pass | fail | pre-existing | not run (judge)
STUBS:
  <TODO(chunk-NN) location>
QUESTIONS:
  <question you stopped on>
NOTES:
  <most sensitive commit first, then mismatches with the brief, needs-device items, bugs outside scope, risks>
</report>
```

- `done`: every scope item is committed, the gate passes, and quick checks pass or are `pre-existing`.
- `partial`: some items are done; the rest are in QUESTIONS or NOTES.
- `blocked`: nothing more can proceed without an answer.

