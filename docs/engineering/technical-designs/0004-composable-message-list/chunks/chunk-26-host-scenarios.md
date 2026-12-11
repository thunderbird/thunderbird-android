# chunk-26: Host scenarios

**Kind:** scenarios · **Depends on:** chunk-01, chunk-07, chunk-21, chunk-25 · **Rows:** 11 (ML-HOST-001, 002, 006, 007, 008, 009, 013, 015, 016, 018, 019)

## Goal

Run the host scenarios against the new list once every area exists. Rows are `keep`; nothing is ported.

## Scope

- **List creation and state:** the three inputs and recreation (ML-HOST-001); the host's copy of the search and the drawer (ML-HOST-002); notification clearing from that copy (ML-HOST-016).
- **Account indicator:** the list tells the host whether to show it (ML-HOST-006). Reader paging and the active-message relay (ML-HOST-003, 005) are chunk-15's.
- **Opening and navigation:** open a message or draft, show a thread, Back from the list (ML-HOST-007, 008, 015); search submit (ML-HOST-013).
- **Toolbar:** title, subtitle, progress level and re-sending the title (ML-HOST-009).
- **T0b `JVM (bridge)`:** the lost account on unified folders (ML-HOST-018) and the stale drawer (ML-HOST-019): JVM check that the new list makes the same bridge calls as legacy, no e2e.
- **Re-run ML-HOST-017** (chunk-01's scenario: split view after a Draft opens): run it against the new list and confirm it asserts the fixed behaviour.

## Builds on

- Chunks 1 to 23 supply the effects these rows cite. Most scenarios exercise paths already tested at unit level in chunk-05 and per area.
- chunk-07: paging, so the scenarios run on the final data path.

## Stubs allowed

None. Remove every `TODO(chunk-26)` left by earlier chunks. A scenario that fails for a reason owned by an earlier chunk is a bug in that chunk.

## Tests

- e2e scenarios for 11 rows, plus ML-HOST-017, on phone and split-view layouts and across rotation, run against both lists.
- JVM bridge checks for ML-HOST-018 and 019.

## Done when

All 11 rows and ML-HOST-017 pass against the new list; no `TODO(chunk-NN)` stubs remain.

## Open questions (maintainer decides)

- Reader paging stays only if the RFC question settles that way (DECISIONS). If it's dropped, ML-HOST-003 (chunk-15) and ML-KEY-009 to 011 (chunk-25) need re-triage.

