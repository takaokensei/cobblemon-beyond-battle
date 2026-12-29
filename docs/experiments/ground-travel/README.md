# Ground travel · Arcanine

With field work allowed, send out Arcanine and give the order `Arcanine, pega madeira`. On a long run over dry grass, bits of grass and dirt fly back at departure, alternate along the route and fan out as the runner stops. The sound at each end comes from the surface. The installed walking and running poses are unchanged. This is the terrain pass only. The new body clips and the other two species are pending.

## Outbound comparison

Top row shows the original game code on `d39cdf3c` with the new test route. Bottom row shows the same route with the effect. Each row samples frames 11, 19 and 34 from a separate world.

![Departure, running and arrival before and after the terrain effect](comparison.jpg)

## Round trip

The first two rows follow the outbound run. The last two follow the return and braking. The camera hides the HUD. The server inventory check below establishes delivery.

![Ground displacements on the outbound and return runs](return.jpg)

Run `python3 tools/lab.py trip` after assembling. The final scene clears the trainer's inventory, places a four-log oak 31 blocks down a grass lane and sends the text order. It samples the trainer's inventory on the server and fails unless four oak logs arrive. No item is inserted by the probe. The runner reached 29.2 blocks from the trainer.

| Observation | Original | Revised |
|---|---|---|
| Inventory | `TRIP delivered run items=4 after=131` | `TRIP delivered run items=4 after=151` |
| Woodcutting on revised run | | `event=contact age=50 phase=FIRE work chop fell done=4` |
| Existing stone scene | Failed to deliver | Failed to deliver |
| Existing chase scene | No tree found | Delivered two logs after aiming at the sky before the order |

The stone scene failed in both worlds. The camera change only applies to chase views. The stone scene still uses the original trainer view, time limit and delivery check.

## Original debris study

Run `python tools/blender/travel_dust.py /tmp/dust` with bpy. The columns show launch, stride and braking from the side and front. The scene contains only a ground plane and fragments. The game uses the actual block underfoot and the existing distance-based stride counter.

![Blender previews of fragments at tick six](soil.jpg)
