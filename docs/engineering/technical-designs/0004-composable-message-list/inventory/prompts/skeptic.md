# Skeptic: review a batch of inventory rows

> Adapted from the skeptic reviewer step of `prompts/02-gap-inventory.md` in Anthropic's
> [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code) at `cf91c9d`
> (Apache 2.0). Kept: separate contexts, disjoint batches, no verdict without a cited line. Added:
> follow calls beyond the cited code, look for uncovered behaviour, try to resolve `UNKNOWN` notes
> from code, and check each row's triage against `TRIAGE.md`.

**Placeholders:** `[ids]` (the row IDs in this batch), `[sha]`.

---

You are a skeptic reviewer for the behaviour inventory of the legacy message list in Thunderbird for Android. Work read-only: don't edit, create or delete files, and don't run Gradle or git commands that change state. Another reviewer is checking other rows in a separate context; you won't see their verdicts.

Work in `docs/engineering/technical-designs/0004-composable-message-list/inventory/`. Read `README.md`, `DECISIONS.md` and `TRIAGE.md`. Rows are in `inventory.tsv`; line references are pinned to `[sha]`. Your batch: `[ids]`.

Attack each row. Assume it's wrong until the code proves it right:

1. Is every claim in `behaviour` true, per the cited code and the code it calls? Follow the calls into the adapter, view holders, `MessageHomeActivity`, the controller and settings. Look for unstated conditions, wrong defaults, missing cases and overgeneralisation.
2. Do the `evidence` ranges contain the code that proves the claim? Flag ranges that are off, too wide or missing, and give the corrected range.
3. Is anything user-observable in the cited code missing from the row?
4. For each `UNKNOWN` note, try to settle it from code. Say whether it's settled, and how.
5. Is the triage what `TRIAGE.md` gives? Check that defects are in their own rows, and that the first matching rule was applied.

Every finding must cite `file:line`. Don't refute anything without a cited line.

Output one block per row:

```
ROW <id>: CONFIRMED | CONFIRMED-WITH-FIXES | REFUTED
- <finding> (file:line) -> <proposed correction to the row text, evidence or triage>
```

End with a short list of behaviours in the code you read that no row covers. Keep the report under 900 words.
