# 18-Type Wind-Ups & Element × Material Impacts

## What Changed
Previously, `ElementCharge.kt` covered only 5 elemental types (25 hard-coded moves), leaving 69 of the 94 eligible official moves with zero wind-up aura or sound cue. `SurfaceImpact.kt` chose only the block's surface burst (`impact_rock`, `impact_ground`, `impact_ice`, `impact_steel`), ignoring the move's element for 16 of 18 types and applying no distance-based pitch darkening or gain taper to the primary impact hit.

Now:
- `ElementCharge.kt` resolves all **18 Cobblemon elemental types** dynamically when `OfficialEffect.kt` passes `Moves.getByName(spec.id)?.elementalType?.name` (retaining the 25-move fallback when `typeName` is null). Signature moves with custom charges stay protected (`shadowball` returns `null`; `thunderbolt`, `sludgebomb`, `psychic` stay `soundOnly = true`).
- `SurfaceImpact.kt` plans all **18 verified Cobblemon `impact_<type>.particle.json` bursts** (preserving Fire+Snow steam and Water splash), element × material particle flecks, elemental dust accents, element × material close-layer detail sounds, and listener-relative distance-scaled pitch darkening and volume taper (`impactPitch`, `impactGain`, plus `closeGain` fading to `0f` at 8 blocks).
- Visual/audio only: zero block changes and zero damage changes.

## Before / After (`tools/impacts` disposable probe)
5 non-signature moves across distinct elements and block materials:
| Scene | Before (`4k598s_k`) | After (`ocd_hgsh`) |
|---|---|---|
| `sludge` (Poison → `stone_bricks`) | No wind-up; `impact_rock` + `stone.fall` | `el=poison ticks=25`; `impact_poison`, `SLIME`, `slime.squish_small`, `pitch=0.94` |
| `dragonrage` (Dragon → `stone_bricks`) | No wind-up; `impact_rock` + `stone.fall` | `el=dragon ticks=25`; `impact_dragon`, `SOUL`, `note_block.basedrum`, `pitch=0.99` |
| `fairywind` (Fairy → `oak_planks`) | No wind-up; `impact_ground` + `wood.fall` | `el=fairy ticks=25`; `impact_fairy`, `END_ROD`, `amethyst_block.chime`, `pitch=1.23` |
| `psybeam` (Psychic → `glass`) | No wind-up; `impact_ice` + `amethyst_block.chime` | `el=psychic ticks=16`; `impact_psychic`, `PORTAL`, `amethyst_block.chime`, `pitch=1.06` |
| `nightshade` (Ghost → `iron_block`) | No wind-up; `impact_steel` + `anvil.hit` | `el=ghost ticks=25`; `impact_ghost`, `SOUL`, `amethyst_block.resonate`, `pitch=1.61` |

![Wind-ups before and after](windups-before-after.jpg)
![Impacts before and after](impacts-before-after.jpg)
![Psychic and Ghost after](psychic-ghost-after.jpg)

## Limitations & Untested
- Sound variants and distance pitch/gain curves are **not heard** (headless VM).
- Tested on 5 non-signature moves in `tools/impacts`; the remaining 13 types are covered by unit tests checking real `local/cobblemon.jar` `impact_<type>.particle.json` entries and pure plan contracts.
- Manual playtesting (multiplayer distance attenuation feel, uneven terrain, rapid repeat casts) was not run.
