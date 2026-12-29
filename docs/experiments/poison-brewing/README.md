# Brewing with a Poison partner

[Enable field work](../../field-utilities.md#using-it), send out a Poison partner such as Grimer and drop plain glass bottles or regular arrows on a clear patch of ground. Aim at the ground under the stack and press **G** or say `trabalha`. The partner uses Sludge Bomb and fetches the result. You decide when to use it.

| Drop | Result per ingredient | Maximum per order |
|---|---|---:|
| Empty glass bottle | Splash Potion of Poison | 1 |
| Regular arrow | Arrow of Poison | 8 |

Each order has at least ten seconds of rest. If both ingredients are in reach, bottles take priority. Keep stacks apart to pick the recipe. Extra ingredients are left intact and can come back with the delivery. Named items and arrows that already carry an effect are excluded.

The [Poison recipe](../../../src/main/resources/data/companions/companions/field_work/poison.json) uses the existing server conversion at contact and vanilla potion components. Removing either conversion in a data pack disables that recipe.

## Automated comparison

| Before | After | Bottles |
|---|---|---|
| ![Grimer has no work for loose arrows](before.png) | ![Sludge Bomb tips eight arrows](arrows.png) | ![Grimer brews a splash potion](potion.png) |

A disposable client ran the same two scenes with level 75 Grimer in Minecraft 1.21.1 and Cobblemon 1.8.4. A local variant of the work probe aimed at a stack on grass six blocks away, pressed G at tick 80 and read the trainer inventory and ground items at tick 260. The baseline used the same build with the three Poison resources restored from `5b48e2e`. The second run used the resources from `95b2ae2`.

| Input | Baseline | After delivery |
|---|---|---|
| 10 arrows | 10 ordinary arrows on the ground | 8 tipped arrows and 2 ordinary arrows in inventory |
| 2 empty bottles | 2 bottles on the ground | 1 splash potion and 1 empty bottle in inventory |

The integrated server recorded a single contact per order. Both products carried `minecraft:poison` in the vanilla `minecraft:potion_contents` component. The probe never fired an arrow or threw a potion.
