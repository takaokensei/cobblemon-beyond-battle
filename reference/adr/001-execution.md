# ADR 001 · Execution on the server

**Status:** accepted for the prototype.

**Decision.** The server coordinates each action and the client presents it with Cobblemon's native primitives. The server owns the target, clock, validation, cancellation and the single impact attempt.

**Why.** Reproducing the battle timeline depends on battle context and does not guarantee stopping callbacks. No combat mod examined has a contract covering selection, interruption and single damage together. A fully custom engine costs too much to maintain.

**Consequences.** Internal Cobblemon interfaces need a versioned adapter. No Mixin is planned for M1.

**Rollback.** Disable execution through configuration, keeping diagnostics and training presentation. Reopen if E1 shows an unavoidable native conflict, or if another API shows cancellation by ID and a single impact in E3.

**Details:** [GDD](../GDD-Cobblemon-Companions-M0.md) sections 3.4 (alternatives and scores), 4.1 to 4.4 (packages, network flow, hooks and timing).
