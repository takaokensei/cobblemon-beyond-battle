# Elemental wind-ups

Aim at a nearby block and give a partner that knows one of these moves its usual order. Watch the flanks during the opening pose. Two arcs of colour gather towards the front, with bubbles, sparks, embers, snow or green glints and a short positional sound. No new control is needed.

| Move family | Moves |
| --- | --- |
| Water | Water Gun, Hydro Pump, Bubble, Bubble Beam, Water Pulse |
| Fire | Ember, Fire Blast, Flame Burst, Fire Spin, Eruption, Lava Plume |
| Ice | Blizzard, Ice Beam, Icy Wind, Powder Snow, Frost Breath |
| Grass | Razor Leaf, Leafage, Leaf Storm, Seed Bomb, Leech Seed |
| Electric | Thunderbolt, Thunder, Thunder Shock, Thunder Wave |

Cobblemon still supplies the animated pose, release and impact. The active server timeline supplies the opening delay. This mod adds at most twelve pairs of dust bursts, alternating accents and one spatial sound at the partner. All use the installed Minecraft assets. Each cast owns its timer. Canceling removes the effect anchor, so nothing new emits. Already visible particles can fade and an existing sound can finish.

## Real client comparison

The original screenshots below use the same probe frame number in different disposable worlds. Before ran on the exact Git tree of the starting main commit `9960db7` (tree `26486b313cc83a7c8baa770614ef2b6ce8c183ec`). After ran on `eca3957`. The probe counts client frames independently of server ticks, so these are visual comparisons, not timing measurements.

| Before | After |
| --- | --- |
| ![Water Gun 21 before](watergun_21_before.png) | ![Water Gun 21 after](watergun_21_after.png) |
| ![Thunderbolt 07 before](thunderbolt_07_before.png) | ![Thunderbolt 07 after](thunderbolt_07_after.png) |
| ![Razor Leaf 14 before](razorleaf_14_before.png) | ![Razor Leaf 14 after](razorleaf_14_after.png) |

- Domain — 27 tests passed, including membership and timing. The intent benchmark matched 343/347 with identical results to the baseline.
- Server — all 27 GameTests passed in each of A, C1 and C2. These cover gameplay and cancellation. They do not judge effects.
- Automated client — 25 checks passed. The log records 24, 11 and 8 ticks of wind-up respectively. The official impact ticks stayed at 31, 26 and 30. Shadow Ball and Quick Attack have no added wind-up. The canceled Thunderbolt did not reach the target.
- Manual — no play session, multiplayer, shaders or custom packs. Sound not heard. The pinned timelines were inspected for all 25 moves. Fire and Ice were not captured in game.

The [Blender study](../../art/element-charge/preview.py) uses a simple proxy to compare the two arcs from the front and side. Run it in an empty output directory with Blender in background mode. The game uses its own particle physics.
