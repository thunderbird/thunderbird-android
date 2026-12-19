# Post-parity backlog

Work deliberately left out of the MVP rewrite, to pick up once the new list reaches parity. `bug-port` rows (`BUG(port)` in code) are tracked by their triage and aren't repeated here.

|                 Item                 |              Source               |                                                                                                           What                                                                                                            |
|--------------------------------------|-----------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| In-drag swipe visuals                | ML-SWIPE-004, ML-SWIPE-021        | Decide whether to match the legacy mid-drag layout and threshold colour swap, or adopt a new design (RFC 0010 swipe question)                                                                                             |
| Remove the legacy search SQL builder | DECISIONS 2026-12-10 (query type) | Move the remaining users of `SearchConditionTreeNode` → `SqlWhereClause` (both widget loaders, `DefaultMessageCountsProvider`, `RetrieveFolderOperations`, `LocalStore`, `MessageStore`) to typed queries, then delete it |

