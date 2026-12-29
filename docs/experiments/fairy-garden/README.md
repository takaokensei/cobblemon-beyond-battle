# Fairy Wind in the field

With [field work enabled](../../field-utilities.md#using-it), send out a Fairy partner, aim at the plant or the ground by a dropped item and press **G**. The spoken and typed field order works through the same planner. A Fairy Feather or Fairy Gem gives Fairy priority on a dual-type partner.

| Target | Result |
| --- | --- |
| Short grass or ferns | A patch of pink tulips or alliums. Stronger partners reach more connected plants of the same kind. |
| Pink petals | One vanilla growth step on each eligible patch. |
| Glass bottle | One potion of Healing |
| Plain book | One enchanted book with Unbreaking II |
| Unused plain iron pickaxe | One iron pickaxe with Efficiency II |
| Eight golden apples in one stack | One enchanted golden apple, then 1,200 ticks of rest |

Aim near one ingredient at a time. Crafting takes priority over planting. If several drops are within 2.5 blocks, the [recipe order](../../../src/main/resources/data/companions/companions/field_work/fairy.json) decides. The partner returns with the result. Named, modified and worn gear stays out of the recipe. Limiting the apple conversion to one batch keeps the cost within the smallest partner’s capacity.

## Disposable client

After the regular build, run these commands from the root on Linux.

```sh
lab=$(python3 -c 'from tools import lab; print(lab.run("probe"))' | tail -1)
./gradlew -I tools/fairy-field/scene.gradle fairyClient -PprobeDir="$lab"
```

The separate Clefable scene uses G. It checks a flower and four inventory results on the integrated server, including the potion type and both enchantment levels. The snapshots in `$lab/fairy-run/screenshots` show the same camera before the order, during Fairy Wind and after the change. No probe code ships in the mod.

## In-game evidence

The disposable client on `0d2c622` produced 117 frames in five scenes. The camera stays fixed within each scene. The comparison shows the world before and after G in the same build. The original branch had no Fairy recipe.

[Before G](fairy_garden_before.png) · [After impact](fairy_garden_result.png)

![Clefable turns toward the short grass and grows 15 pink tulips with Fairy Wind](wind.jpg)

From top to bottom, a bottle, a book, an iron pickaxe and a stack of eight golden apples. The integrated server found exactly one matching output in the trainer's inventory each time. The four rows show the ingredient, impact, return and handoff. The existing fetch messages mix Portuguese and English, and the partner can come very close to the camera.

![Four orders, with their ingredients on the left and the results in the hotbar on the right](deliveries.jpg)

The log shows five native Fairy Wind impacts at effect age 33, with a field contact and a normal end for each. The moves use the installed Cobblemon timeline, including its pose and target particles. Field work adds the vanilla petal and chime cues. No body clip, renderer, packet or sound asset changed. Sound not heard. No manual or multiplayer run.
