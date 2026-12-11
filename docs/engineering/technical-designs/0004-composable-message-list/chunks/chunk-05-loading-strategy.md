# chunk-05: Loading strategy (Decision B)

**Kind:** placeholder · **Depends on:** chunk-04 · **Rows:** 1 (ML-VIEW-016, `blocked`)

## Waiting on

Decision B in design doc 0004: pagination, or keep the in-memory list. Once it's made, re-run the triage rules on ML-VIEW-016 and cut this chunk.

## Goal

Implement the loading strategy that Decision B picks, behind the data interface from chunk-04.

## Constraints already decided

- Whatever B picks must reproduce the in-memory sort orders (ML-SORT-007, ML-SORT-014..017, ML-VIEW-014). These rows are owned by chunks 11 and 13, and their tests must pass unchanged under either outcome.
- Any DB schema change must be minimal and escalated to a maintainer.

## Scope

- **In-memory:** this chunk shrinks to confirming that chunk-04's full load matches ML-VIEW-016.
- **Pagination:** the paging source across account databases, and a replacement for the remote 'load more' footer interaction (ML-REFRESH-008/010, chunk-10).

## Done when

ML-VIEW-016 is re-triaged and passes, and the tests of chunks 10, 11 and 13 still pass.
