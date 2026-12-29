# ADR 002 · Composition on the client

**Status:** accepted for the prototype.

**Decision.** Add an original clip over the existing rig, emit from the `special` or `mouth` locator and end the effect at the point validated by the server. Do not replace the global poser or geometry.

**Why.** The base model's six clips do not cover the desired gesture, and the default particle handler may aim at the feet of a vanilla target.

**Rollback.** Disable the additional clip per rig family. Reconsider an extra mesh only if E2 shows a loss of readability and there is processing headroom.

**Details:** [GDD](../GDD-Cobblemon-Companions-M0.md) sections 5.1 (visual recipe) and 5.2 (A/B trial and acceptance).
