# Running the inventory

These prompts are adapted from `prompts/02-gap-inventory.md` in Anthropic's [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code) at `cf91c9d` (Apache 2.0). Each prompt says what it changes.

## Steps

1. **Sweep.** `python3 sweep.py <repo-root> > sites.tsv`. Commit `sites.tsv` together with the commit it was generated at; every agent cites lines at that commit.
2. **Extract** (`extract.md`), one agent per area, in waves. Each writes only its own shards: `inventory/<area>.tsv` and `not-behaviour/<area>.tsv`.
3. **Merge.** `python3 merge.py`, then `python3 coverage.py sites.tsv inventory.tsv not-behaviour.tsv`. The receipt is the printed counts, not a narrated total.
4. **Skeptics** (`skeptic.md`): two per area, each given a disjoint half of the area's rows.
5. **Revise once.** The orchestrator applies confirmed findings to the area's shard and sets `status` to `confirmed`. A row a skeptic refutes with evidence is revised once and re-reviewed. If it's still contested, it becomes `status` `unknown` with the question in `notes`.
6. **Maintainer gate,** once per wave:
   - rows with `unknown` triage, `UNKNOWN` notes or disputed triage;
   - proposed changes to `TRIAGE.md`, `DECISIONS.md` or `areas.tsv`;
   - a random sample of about 10 rows per area, weighted towards T9 `keep`. If more than one is wrong, the area goes back for rework, and the error becomes a rule change.
7. **Joint audit** (`joint-audit.md`), once all areas are complete.

Agents never edit `TRIAGE.md`, `DECISIONS.md` or `areas.tsv`; they propose changes for a maintainer.

## Model plan

Proposed, pending maintainer sign-off: Opus for extractors and skeptics, as in the pilot. A cheaper skeptic model would roughly halve the review cost; try it on one area and compare findings before switching.

## Cost log

Append one line per gate to `cost-log.tsv`: `step<TAB>timestamp<TAB>wall_clock_min<TAB>tokens<TAB>subagents<TAB>model`, using `unknown` where a value isn't available.
