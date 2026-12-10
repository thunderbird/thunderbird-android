# Extract: one area of the behaviour inventory

> Adapted from `prompts/02-gap-inventory.md` ("work the list") in Anthropic's
> [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code) at `cf91c9d`
> (Apache 2.0). Changes: rows describe user-observable behaviour instead of language constructs;
> defects are split into their own rows and triaged by `TRIAGE.md`; one agent per area instead of
> one proposer for the whole inventory.

**Placeholders:** `[area]`, `[shard]` (the area's file name in `inventory/`, e.g. `swipe`), `[prefix]` (from `PREFIXES` in `merge.py`), `[sha]` (the commit `sites.tsv` was generated at).

---

You are extracting the `[area]` area of the behaviour inventory for the legacy message list in Thunderbird for Android. The inventory is the spec for a Compose rewrite: every row becomes an e2e scenario that must pass against the legacy list.

Work in `docs/engineering/technical-designs/0004-composable-message-list/inventory/`. Read these first: `README.md` (columns, file layout), `DECISIONS.md` (scope and settled decisions), `TRIAGE.md` (triage rules). Line references are pinned to `[sha]`; don't edit source code, and don't run Gradle or git commands that change state.

**Your list.** Run `python3 coverage.py sites.tsv inventory/[shard].tsv not-behaviour/[shard].tsv --area [area]`. Every uncovered site it prints is yours. The area is done when that command reports every site covered, and not before. Existing rows in your shard have passed review: extend or cite them, don't rewrite them.

**Work the list, complex sites first.** For each site, read the code and follow its calls (into the adapter, view holders, `MessageHomeActivity`, the controller, settings) until you know what the user can observe. Then write rows:

- One row per user-observable behaviour, specific enough for one e2e assertion or one parameterised scenario. Several sites usually share a row; one site may need several rows.
- `behaviour` states what the user sees or what changes in the data, with its conditions. Not how the code is structured.
- `evidence` lists `File.ext:start-end` ranges separated by `; `. The ranges must contain the code that proves the claim; they also count as coverage for the sites inside them that belong to your area. You may cite code from other areas as evidence, but it won't cover their sites. Cite tightly: a range covering a whole file proves nothing.
- `observable_via` says how a test would see it (UI element, dialog text, DB state, host callback).
- `decision_sensitive` names an open design decision (`B` for pagination), `host`, `animation`, or a feature flag the row depends on; `-` otherwise.
- `new_state_status` is `unchecked`. `status` is `proposed`.
- IDs are `ML-[prefix]-NNN`, continuing after the highest number in your shard. Never reuse an ID.

**Defects get their own row.** When the code does something wrong (wrong text or count, a control that does nothing, lost or stale state, a crash or leak), describe the correct-looking part in the behaviour row and the defect in a separate row that says exactly what the user sees. Point the two at each other in `notes`.

**Unknown is an answer.** If you can't tell from code what the user sees, don't guess: write the row with your best reading and put `UNKNOWN: <the question>` in `notes`, including what would settle it (usually a device check). An unconfirmed defect stays a note and doesn't get its own row.

**Not behaviour.** A site with no user-observable effect (an interface declaration, a resource loader, a lifecycle no-op) goes in `not-behaviour/[shard].tsv` as `site_id<TAB>reason`. The reason must say why nothing is observable, not just "plumbing".

**Triage.** Fill `proposed_triage`, `triage` and `triaged_by` by applying `TRIAGE.md`: the first matching rule wins, and `triaged_by` is its ID. If no rule decides the row, use `unknown`. Don't invent triage values.

**Files.** Write only `inventory/[shard].tsv` and `not-behaviour/[shard].tsv`. Other agents are writing the other shards at the same time. Keep the header row unchanged, tab-separated, no tabs or newlines inside fields. Write rows to disk as you go, so a retry loses nothing.

**Stop and report** when your area's coverage is complete:

- the last line of the `coverage.py --area [area]` output, verbatim;
- the number of rows you added, by `triage` value;
- every row with `UNKNOWN` in its notes or `unknown` triage, with its question;
- every defect row;
- sites you think `areas.tsv` assigned to the wrong area (don't fix them; list them).

