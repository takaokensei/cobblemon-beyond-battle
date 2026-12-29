# Flight archetypes for all 279 `canFly` species

Extends `Trip.kt` beyond the 3 bespoke flyers (`charizard`, `pidgeot`, `dragonite`) with **7 Blender-authored reusable flight archetypes** (`21` clips in `companions_flight.animation.json`) and matched particles/sounds so wingless levitators like **Mew**, **Haunter**, and **Magnemite** never flap or spawn wind gusts.

| Archetype | Coverage in Cobblemon 1.8.4 | Animation | Particles | Sound |
| --- | --- | --- | --- | --- |
| `winged_bird` | Bird `wing_open_*` rigs (40, `dragonair` moved to float) | `body` + `wing_open_*` + `wing_closed_*` + `tail` | `GUST` + `POOF` | `plumage.wing_flap` (or `steel.wing_flap`) |
| `winged_membrane` | Segmented membrane rigs (4: `charizard` bespoke, `latias`, `vibrava`, `volcarona`) | `body` + `wing_*_base` / `wing_base_*` | `GUST` + `POOF` | `leather.wing_flap` (or `chitin.wing_flap`) |
| `winged_simple` | Simple `wing_left`/`wing_right` rigs (64, `chandelure`/`lampent` moved to ghost) | `body` + pure-Y `wing_*` / `wing_*2` | `GUST` + `POOF` | `leather`/`chitin`/`steel.wing_flap` |
| `levitate_psychic` | Wingless Psychic flyers (`mew`, `mewtwo`, `abra`, `unown`, `metagross`…) | `body` upright lift & telekinetic lean | `END_ROD` + `PORTAL` | `cobblemon:impact.psychic` (18-tick cadence) |
| `levitate_ghost` | Wingless Ghost flyers (`gastly`, `haunter`, `gengar`, `chandelure`, `drifblim`…) | `body` eerie sink & rolling swoop | `SOUL_FIRE_FLAME` + `SMOKE` | `cobblemon:impact.ghost` (18-tick cadence) |
| `levitate_tech` | Wingless Electric/Steel flyers (`magnemite`, `magneton`, `magnezone`, `klinklang`…) | `body` taut thruster lift & bank | `ELECTRIC_SPARK` | `minecraft:item.trident.return` (20-tick cadence) |
| `levitate_float` | Remaining wingless floaters (`weezing`, `koffing`, `porygon`, `dragonair`, `rayquaza`…) | `body` buoyant dip & smooth drift | `CLOUD` | `cobblemon:move.gust.actor` (18-tick cadence) |

## Evidence

- **Blender (`bpy 5.3.1`):**
  - ![Levitator archetypes in Blender](blender-levitators.jpg)
  - ![Winged archetypes in Blender](blender-winged.jpg)
- **Real client (`archetypeClient`):**
  - ![Mew, Haunter, and Magnemite in-game](ingame-levitators.jpg)
  - ![Noctowl, Salamence, Togekiss and Latios taking off in the real client](ingame-winged.jpg)
  - Verified logs: `ARCH delivered mew items=5 after=191` (`END_ROD`+`PORTAL`), `ARCH delivered haunter items=5 after=481` (`SOUL_FIRE_FLAME`+`SMOKE`), `ARCH delivered magnemite items=4 after=411` (`ELECTRIC_SPARK`). Noctowl (`winged_bird`) navigated to tree #3 and chopped `7` logs (`event=contact ... work chop fell done=7`) as the 600-tick probe window ended (its hillside spawn clipped the chase camera at `f012`/`f024`).

## Reused vs built
- **Reused:** `Trip.kt` flight loop, `tools/blender/pokemon.py`, Cobblemon 1.8.4 `plumage`/`leather`/`chitin`/`steel` wing flaps, `impact.psychic`, `impact.ghost`, `move.gust.actor`, and bespoke `charizard`/`pidgeot`/`dragonite` clips.
- **Built:** `FlightArchetype.kt`, `tools/blender/flight_archetypes.py`, `companions_flight.animation.json` (21 clips), `FlightArchetypeTest.kt` (verifies all 279 `canFly` species against `local/cobblemon.jar`), disposable probe in `tools/flight-archetypes/`, and this report.

Known scope limits: `froslass` and `combee` lack a `body` bone (`combee` still gets `wing_*` motion; `froslass` still gets Ghost particles/sound). Land runners (Arcanine/Rapidash) and swimmers (Blastoise/Lapras) are separate future PRs. Manual play, shaders, 2+ players, and audio (**not heard**) were not tested.
