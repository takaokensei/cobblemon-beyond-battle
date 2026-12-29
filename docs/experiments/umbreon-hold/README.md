# Umbreon charge body

Holding G now gives Umbreon a low, tense charge pose. Its back lowers, shoulders rise, ears flatten, and the tail curls upward while the head stays on its target. The pose reaches full strength at 2 seconds, remains animated through 5.6 seconds, and unwinds over 0.35 seconds as the move begins.

`ChargeUp.kt` already resolves `hold` and `release` by name, so no Kotlin changed. The new clips use the pinned Cobblemon 1.8.4 Umbreon model, texture and `ground_idle` through `tools/blender/pokemon.py`; no Cobblemon asset was copied into the repository.

![Before, one-second half charge, two-second full charge and release at 0.175 seconds](umbreon-hold-review.jpg)

## Blender review

Rendered with the machine's existing Blender 4.3.2. The four review poses use the same camera and floor plane. The animation was sampled at each tick from 0 through 5.6 seconds, plus every release tick. The lowest model cube stayed 0.0133 m above the plane during hold and 0.0034 m above it during release. The untouched `ground_idle` baseline measures 0.0028 m below the plane in the reference render; the charge and release clips lift that edge clear while active.

Half charge at 1 second and full charge at 2 seconds have different shoulder, ear and tail positions. The final hold key at 5.6 seconds matches the release's first key; neither clip adds scale channels. No real-game capture or manual in-game review is included here.
