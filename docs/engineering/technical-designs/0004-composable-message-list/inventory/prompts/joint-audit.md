# Joint audit: inventory against the rules and decisions

> Adapted from the joint audit in `prompts/02-gap-inventory.md` of Anthropic's
> [code migration kit](https://github.com/anthropics/code-migration-kit-with-claude-code) at `cf91c9d`
> (Apache 2.0). The kit audits the inventory against its rulebook; here the rulebook role is played by
> `TRIAGE.md`, `DECISIONS.md` and the design docs.

**Placeholders:** `[scope]` (an area list, or `all`).

---

Run this once every area's coverage is complete. You audit the inventory as a whole for contradictions that per-row review can't see. Work read-only, apart from writing your report to `audit.md` in `docs/engineering/technical-designs/0004-composable-message-list/inventory/`.

Read `inventory.tsv`, `TRIAGE.md`, `DECISIONS.md`, and the design docs:
- [RFC 0010](https://github.com/thunderbird/thunderbird-android/pull/12032)
- technical designs 0004 (Composable Message List) and 0005 (AI Rewrite Workflow), in the same PR

Hunt for:

1. **Row vs rule.** A row whose triage the rules would decide differently, or a defect still inside a behaviour row.
2. **Rule vs nothing.** A rule no row exercises, or a group of rows that keep needing the same `human` decision and should become a rule.
3. **Row vs decision.** A row that contradicts a settled decision or depends on an open one without being `blocked`.
4. **Row vs row.** Two rows, usually in different areas, that describe the same behaviour differently, overlap, or contradict each other.
5. **Area vs area.** Areas are extraction shards; implementation chunks are cut from this audit later. List each area's dependencies on other areas' rows (for example, hotkeys toggling star/read relies on the click and selection rows), and flag any cycle, or any row whose implementation would need a later area to exist first.

Each conflict must name the rows, the rule or decision involved, and the concrete outcome that goes wrong: what an implementer or a test would do wrongly because of it. No conflict without an example.

Write `audit.md` with one section per conflict and a proposed fix. Mark each fix as inventory-side (the orchestrator applies it after confirming) or rule/decision-side (queued for a maintainer, never applied by an agent). End with an area dependency table (area → areas it depends on, with the rows that cause each edge) and the counts: conflicts by kind, and fixes by side.
