# Revise: apply skeptic reviews to an area

> Adapted from the "revise once" step of `prompts/02-gap-inventory.md` in Anthropic's
> [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code) at `cf91c9d`
> (Apache 2.0). Run by the area's extractor, which already knows its rows; the kit leaves this to the
> orchestrator.

**Placeholders:** `[area]`, `[shard]`, `[reviews]` (paths to the two skeptic reports).

---

Two skeptics, one Opus and one Sonnet, reviewed your `[area]` rows independently. Their reports are in `[reviews]`. Apply them to `inventory/[shard].tsv` and `not-behaviour/[shard].tsv`; write no other file.

For each finding:

1. **Check it against the code yourself.** A finding is confirmed only if the cited lines show what it claims. Reviewers can be wrong.
2. **Confirmed:** apply it to the row's text, evidence, preconditions or notes. A confirmed defect gets its own row, triaged by `TRIAGE.md`. A settled `UNKNOWN` comes out of `notes`; an unverified suspicion goes in as `UNKNOWN: <question>`.
3. **Not confirmed:** leave the row as it is and list the finding in your report with the line that contradicts it.
4. **Uncovered behaviour** a reviewer lists: add rows for it if it belongs to your area; otherwise list it in your report for the owning area.

Revise each row once. Then set `status` to `confirmed` on every row that has no open dispute. If a reviewer refuted a row with evidence and you still disagree after re-reading the code, set `status` to `unknown` and put both positions in `notes`.

Triage questions are not yours to settle against `TRIAGE.md`. If the reviewers disagree about which rule applies, keep the current triage and list the row for the maintainer.

Afterwards, run `python3 coverage.py sites.tsv inventory/[shard].tsv not-behaviour/[shard].tsv --area [area]` and report:

- its summary line, verbatim;
- rows added, and rows whose triage changed (old → new, with the rule);
- findings you rejected, with the contradicting line;
- rows left `unknown`, and triage questions for the maintainer;
- uncovered behaviour for other areas.

