# Ground partners in the garden

[Enable field work](../../field-utilities.md#using-it), send out a Ground partner and press **G** while aiming at the middle of the patch. The usual field order, `trabalha`, selects the same job. The partner uses Bulldoze. Blocks change at contact.

| Aim at | Result |
|---|---|
| Dirt or grass blocks | A bed of farmland. Paths and coarse dirt stay intact. Plant promptly or keep water nearby, as with a hoe. |
| Sand or red sand | Sandstone of the same color |
| Mud | Packed mud |
| Loose sand, red sand or mud | One building block per item. The partner fetches the output. |

Loose materials take priority over the ground below them. Keep different materials separate to choose what to make. The [Ground recipe](../../../src/main/resources/data/companions/companions/field_work/ground.json) uses the standard power radius for compaction and adds one block of reach for tilling. This lets even a starter till a 3×3 plot. Soft Sand and Ground Gem boost the partner's power. Each spreading step checks for a solid opaque block or fluid immediately above the target.

## Disposable client comparison

An automated variant of [WorkProbe](../../../tools/work/WorkProbe.java) pressed G with a level 100 Sandslash. A plank border isolated a 5×5 bed with a dirt row across the middle, grass elsewhere and stone on both back corners. Random ticks were paused to isolate the order from soil drying. The camera, bed and G input were the same for both builds.

| Main at 9e86e86 | Bulldoze at contact | After the dust clears |
|---|---|---|
| ![Order refused](before.png) | ![Bulldoze tilling the bed](till.png) | ![The finished bed](bed.png) |

The original order changed zero blocks. The new order tilled all 23 exposed blocks and left the two covered ones alone. Canceling five ticks after G produced no contact and changed zero blocks.

| Compaction in place | Delivery from a loose stack |
|---|---|
| ![Red sand becoming red sandstone](pack.png) | ![Twelve red sandstone in the hotbar](delivery.png) |

For the building checks, replace the bed with one material at a time. Both sand colors produced 23 matching sandstone blocks each. An off-center mud order packed 20 blocks. Aiming at the center packed all 23 exposed blocks. For delivery, drop 12 red sand on planks and aim under the stack. The integrated server recorded one conversion and 12 red sandstone in inventory slot zero.
