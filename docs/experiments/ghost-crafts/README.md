# Ghost field work

On the original base (`fe1fea27`), neither of Gengar's types had a field recipe. A Ghost partner can now use Shadow Ball for three jobs. Use the [usual field controls](../../field-utilities.md#using-it). With the world and player switches on, send out a Ghost partner, aim and press **G**.

| Aim at | Result |
| --- | --- |
| Exposed moss blocks or deepslate | Sculk spreads across connected eligible surfaces. Power determines the radius. |
| Dropped pumpkins or carved pumpkins | Up to eight of one kind become jack o'lanterns. Placed pumpkins stay in place. |
| A dropped stack of at least eight amethyst shards | Eight become one echo shard per order. The trainer then rests for 600 ticks (30 seconds at 20 TPS). |

The partner brings crafted items back. Aim at the ground by the drops. Keep ingredients separate if you want a specific result, since eligible amethyst takes priority within 2.5 blocks, followed by pumpkins and then terrain. A Spell Tag or Ghost Gem gives Ghost priority for a dual-type partner.

Only ordinary drops qualify. Item conversion uses the existing server check at contact, preserves the leftover stack and carries any owner restriction over to the output. The pumpkin recipe works on drops so it cannot complete a golem structure. The sculk recipe only replaces the two named blocks, leaving ores alone.

Pack authors can override [ghost.json](../../../src/main/resources/data/companions/companions/field_work/ghost.json) and remove individual steps or supply an empty steps list.

## Reproduce

Run `python3 tools/lab.py prepare`, `./gradlew build` and `python3 tools/lab.py work` on a Linux machine set up for the [automated client](../../test-plan.md). The disposable Ghost scene uses Gengar at level 80, clears the inventory between orders and checks the targeted block or inventory on the integrated server. Look for `GHOST` in the work log and `ghost_*.png` in the screenshots directory.

## Automated captures

Run 52162659211 on `a381f766` recorded these unedited frames. Each row shows the same camera before **G**, during the cast and after the server check. These are stages of a single order in the new build. The final two inventory shots show the returned items in slot one. Gengar comes very close to the camera at handoff.

| Before G | Shadow Ball | Result |
| --- | --- | --- |
| ![Moss](ghost_sculk_before.png) | ![Shadow Ball in flight](ghost_sculk_156.png) | ![Sculk](ghost_sculk_result.png) |
| ![Pumpkins](ghost_haunt_before.png) | ![Pumpkin impact](ghost_haunt_156.png) | ![Three jack o'lanterns](ghost_haunt_result.png) |
| ![Amethyst](ghost_echo_before.png) | ![Condensation](ghost_echo_156.png) | ![One echo shard](ghost_echo_result.png) |

The log reported 20 sculk block changes, three lanterns and one echo shard. All three casts reached the native impact and ended without cancellation. The shared GameTests cover cancellation, recall and protection. The Ghost scenes exercise normal completion on an integrated server. No manual play, multiplayer session or listening test was performed.
