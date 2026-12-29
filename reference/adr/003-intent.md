# ADR 003 · Local language

**Status:** M0 decision.

**Decision.** The fast path is a local grammar with aliases and negation. Voice is push-to-talk with local transcription. An LLM with constrained output is only an experiment for paraphrases the grammar misses.

**Why.** Negation, doubt and "para" ("stop") must be resolved locally and never get another chance to fire through a model. For "nele" ("on it"), the aim token matters more than a larger model.

**Rollback.** Keep text and shortcut without an auxiliary process. Reconsider models if error analysis points to a language failure, separate from aim or transcription errors.

**Details:** [GDD](../GDD-Cobblemon-Companions-M0.md) section 6 (model comparison, evaluation and privacy).
