# Post-parity backlog

Work deliberately left out of the MVP rewrite, to pick up once the new list reaches parity. `bug-port` rows (`BUG(port)` in code) are tracked by their triage and aren't repeated here.

|                 Item                 |               Source                |                                                                                                                            What                                                                                                                             |
|--------------------------------------|-------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| In-drag swipe visuals                | ML-SWIPE-004, ML-SWIPE-021          | Decide whether to match the legacy mid-drag layout and threshold colour swap, or adopt a new design (RFC 0010 swipe question)                                                                                                                               |
| Capabilities across all accounts     | DECISIONS 2026-12-10 (capabilities) | Replace the first-message-account capability check with one over every account the selected messages belong to (ML-OP-009, ML-SEL-017, ML-SEL-024). Decide then whether an action is offered when all accounts support it or applied per supporting account |
| Remove the legacy search SQL builder | DECISIONS 2026-12-10 (query type)   | Move the remaining users of `SearchConditionTreeNode` → `SqlWhereClause` (both widget loaders, `DefaultMessageCountsProvider`, `RetrieveFolderOperations`, `LocalStore`, `MessageStore`) to typed queries, then delete it                                   |

