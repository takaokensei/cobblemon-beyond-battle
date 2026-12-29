# Reuse first

Cobblemon already ships most of what makes a Pokémon look alive. We learned this late, by studying [another mod](field-utilities.md#what-we-learned-from-it): it plays the official move effects outside battle, while we had been drawing one flame by hand. One custom move took several pull requests. Calling the official effects gave us more than 100 in one.

## The rule

Before building an animation, effect, sound, behavior or system, look in this order and stop at the first that works:

1. **This repository.** The order flow, `OfficialEffect.kt`, the fetch trip.
2. **Cobblemon at runtime.** Call its API or refer to its assets by id. Copy nothing.
3. **Minecraft and Fabric API.**
4. **Another mod or library with a compatible license.** Learn the approach first. Copy code only when that is clearly better, following the licenses below.
5. **Your own work,** only for the gap that is left.

Spend a few minutes, not the run. Write one line in the PR: what you looked for, what you reuse, and what was missing. Custom work is welcome where it clearly beats the original for the player, or where nothing exists.

## What Cobblemon 1.8.4 has

Counted in the pinned jar on 2026-12-27. "Used" means our mod runs it today. The rest exists, but is not proven outside its normal use, so try it early.

| Need | Look at | Status |
|---|---|---|
| A move with animation, sound, particles and timing | 138 entries under `data/cobblemon/action_effects/moves`, through `ActionEffects` | Used for 126 moves, in `OfficialEffect.kt` |
| Status and other effects | `action_effects/statuses` (burn, paralysis, sleep, poison, confused, attract), `damages`, `misc/boost` | Not tried |
| Make a Pokémon move | `PokemonEntity.playAnimation(name, expressions)` and `cry()` | Not tried |
| Clips per species | 1010 animation files. By clip name: `cry` 843, `sleep` 569, `battle_idle` 453, `recoil` 237, `happy` 233, `sad` 228, `angry` 221, `faint` 231 | Not tried, except through moves |
| Attack clips | Of 765 poser files, about 116 name `physical`, 106 `status` and 105 `special` | Used first by the client. For missing clips see [attack motions](experiments/attack-motion/README.md) |
| An item held by the Pokémon | `PokemonEntity.setShownItem`, and 41 `hold_item` clips | Not tried. Our carrying code draws its own |
| Particles | 1114 files under `assets/cobblemon/bedrock/particles`, by id with `SpawnSnowstormParticlePacket` | Used |
| Move and Pokémon sounds | 302 files under `sounds/move`, 2116 under `sounds/pokemon`, by sound event | Used through the move effects |
| Names of moves and species in Portuguese | `assets/cobblemon/lang/pt_br.json` | Used by the order parser |
| Wild and partner behavior | `data/cobblemon/behaviours`, brain and tasks API | Partly |
| What a player can do with a Pokémon | `data/cobblemon/pokemon_interactions` | Not tried |

List any of it yourself with `unzip -Z1 local/cobblemon.jar | grep <word>`. Read signatures with `javap -cp local/cobblemon.jar <class>`.

## Learning from another mod

- Read its page, issues and requests first. They tell what players value and what breaks.
- Study a jar only when its license allows it. Keep the jar and the decompiled files out of the repository.
- Write down the idea and the traps, then build ours on the current versions. An old mod may depend on something that changed.
- Say plainly in the PR where the idea came from.

| License | You may |
|---|---|
| MIT, BSD, Apache-2.0 | Copy code with the copyright notice. For Apache-2.0, also include the license, its NOTICE and a statement of changes |
| MPL-2.0 (Cobblemon's code) | Call it freely. A copied file stays MPL, so do not copy |
| LGPL, GPL | Learn from it. Do not copy |
| All rights reserved, or none stated | Read the public page only |

A code license often does not cover models, textures, sounds, names or logos. Never copy those, whatever the code license says.

## Traps of the official effects

- Target particles only show on entities with Cobblemon locators. For a block or a vanilla mob, `OfficialEffect` sends them by position.
- The hidden target is a living entity. Our own line check once saw it as "someone in the way" and canceled the move. Anything that searches for living entities must skip `EffectAnchor`.
- A real entity needs a way out: never saved, removed at the end, on cancel, and after a time limit.
- The timeline does not stop by itself when an order is canceled. `OfficialEffect` skips the steps that are left. What already started, such as a sound, plays out.
- Its own waits use real time. In our first try the impact showed half a second after the contact tick. `OfficialEffect` waits in server ticks instead.
- `generic_move` needs battle data. Do not use it as a fallback.
