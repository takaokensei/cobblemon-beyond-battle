# What did the move hit?

With monster damage enabled, send out a partner with Water Gun. Aim at a hostile mob and press the order key (G by default). Compare an iron chestplate with a bare skeleton, a slime and an unarmored husk. Walk back eight blocks to drop the close sound layer. The game still plays its normal move sounds.

![Same attack on iron before and after](armor.jpg)

The left frame is the base version at bd260e0. The other frames show the new response to a hit. The images are crops from separate runs in disposable worlds.

![Armor, bone, slime and an unarmored monster](materials.jpg)

| Target, top to bottom | Impact | Detail within eight blocks | Visible response |
| --- | --- | --- | --- |
| Hard armor | Anvil | Chain | Sparks and metallic fragments |
| Bare skeleton | Bone block | Skeleton step | White flash and bone chips |
| Slime | Slime block | Small squish | Green spray |
| Other hostile body | Strong strike | Knockback thud | Critical flecks and a punch burst |

Hard armor includes chain, iron, gold, diamond and netherite. It takes priority over bone. A heavier incoming hit lowers pitch and raises volume. Fatal hits use full strength. The detail fades to zero at eight blocks. Minecraft positions both layers at the target. All sounds and particles come from the installed game and Cobblemon.

## Reproduce the check

- Use a disposable world, normal difficulty and a level 32 partner. The local test used the FlameProbe scene loop at 12 ticks per second with the camera kept on the target. Enable the JVM property `companions.trace`.
- Spawn a stationary husk four blocks ahead. Equip it with an iron chestplate. Place the partner three blocks to the side and three forward. Press G at scene tick 58 with Water Gun in slot one.
- Repeat with a skeleton, an unarmored husk and a size 3 slime. Remove other mobs between runs. For a fatal contact use Quick Attack on a husk with one health point.
- Repeat Water Gun with `/companions stop` at tick 66. Then let a full cast finish with `/gamerule companionsFightMonsters false`. Neither should produce a material response.
- Count `FieldLab monster material=` lines per scene in the server trace. There should be one for each successful hit, including the fatal one. Check the recorded event IDs against the table. Logged events alone do not establish audio quality.

The reaction observes direct mob-attack damage from an owned partner outside battle. This also covers a partner's direct hit from another mod when it meets the same conditions. The listener never requests a new attack, modifies damage or changes the target's equipment.

All seven scenes passed the trace check. The four Water Gun hits produced one response each. The lethal Quick Attack produced one response. Cancellation at order age 7 and a contact logged as `damage=none` produced zero. The items visible behind the armor were on the ground before contact in that world. Sound was not heard.
