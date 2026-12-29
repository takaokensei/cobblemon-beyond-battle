# A chorus garden with a Dragon partner

On the starting revision, a pure Dragon has no field recipe. With this pack, try a Dratini, a small cobblestone pad and four alliums.

1. [Enable field work](../../field-utilities.md#using-it). Aim at the pad and press **G** or say `trabalha`. Dragon Breath turns the exposed cobblestone into End Stone. Strong partners can cover a larger connected patch.
2. Drop a stack of four alliums on the pad. Aim at the stack and give the same order once the partner rests.
3. Plant the returned Chorus Flower on the End Stone. Leave room above it to grow.

## What to drop

The first matching stack type takes priority over the terrain. Keep each ingredient together in one stack. Placed obsidian stays intact so a portal frame is safe.

| Input per craft | Result | Max results per order | Minimum rest |
|---|---|---:|---:|
| 1 glass bottle | Dragon's Breath | 1 | 20 s |
| 1 obsidian | Crying Obsidian | 4 | 10 s |
| 4 alliums | Chorus Flower | 1 | 20 s |
| 4 glow berries | Chorus Fruit | 2 | 10 s |
| 8 amethyst shards | Ender Pearl | 1 | 20 s |
| 2 nautilus shells | Shulker Shell | 1 | 30 s |

The limits count ingredients. Nine amethyst shards yield one pearl and leave one shard. A Dragon Fang or Dragon Gem favors Dragon work on a dual-type partner. A server pack can remove individual steps from [dragon.json](../../../src/main/resources/data/companions/companions/field_work/dragon.json).

## Automated client evidence

These frames come from a disposable Minecraft 1.21.1 demo world with Cobblemon 1.8.4. The local run used the CI build of `fe1fea2` with the three resource files from `ad1c3ed` added to that copy. A temporary variant of the work probe used level 80 Dratini and pressed G at tick 80. The regular CI scenes are separate. Sound was not heard.

| Before contact | Dragon Breath at impact |
|---|---|
| ![Dratini aiming at a cobblestone pad](before.png) | ![Dragon Breath turns the center nine blocks into End Stone](after.png) |

![A pearl appears beside the remaining shard](pearl.png)

| Scene | Observation |
|---|---|
| Five by five cobblestone pad | The server logged one contact at age 57 and nine changed blocks. |
| Nine loose amethyst shards | One contact made one pearl. At tick 250 the trainer held one shard and one pearl, with no drops left. |
| Same nine shards, field work switched off at tick 82 | The order ended at age 2. At tick 250 all nine shards were on the ground and the inventory was empty. |

## Reproduction checks

- Start on grass with nine amethyst shards. Cancel before contact. All nine should remain. Repeat to completion and check the inventory and ground together for one pearl and one shard.
- Try the same order on a protected pad and with a drop restricted to a different player. Both must remain unchanged.
- Recall during wind-up, then try a bottle with a full inventory. Check that the total number of bottles plus bottled breath stays constant.
