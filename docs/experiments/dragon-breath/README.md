# Dragonair uses Dragon Breath

Equip Dragon Breath, aim and use the wheel or `/companions order usa dragonbreath`. Dragonair draws its head back into an S, then drives it forward. The wings flare and a wave travels through eleven tail segments. The jet follows the live mouth locator. Other partners keep their own attack poses.

![Dragonair before and after adding the clip](comparison.jpg)

Left shows the jet on the previous pose at 9fa5432. Right shows the same ground order with the new motion. Both frames come from the real client one capture after the contact packet.

![Day, night wall, husk and canceled cast](sequence.jpg)

Read each row left to right. The first three show gathering, travel, contact, burst and decay. The fourth interrupts the charge with `/companions stop`. A disposable adaptation of FlameProbe ran with a level 65 Dragonair at 14 ticks per second. A CastFrame observer recorded charge and contact and scheduled stop 15 ticks after charge began in the final scene.

The jet uses Cobblemon's cloudy fire sprite and the four color steps of its Dragon Breath effect. Only confirmed contact triggers the burst. A block face gets three fading cuts. The existing server reported `block dry-run` for both surfaces and `husk damage=9.575` for the stationary husk. The canceled cast ended with `cancelado` and no contact. This client change leaves the server rules untouched.

![Marks cooling on the wall](wall.jpg)

## Blender timing

The Cobblemon 1.8.4 trace read `official start move=dragonbreath impact=30 end=44 target=true`. The jet starts five ticks before impact. The neck reaches full extension at tick 30, the tail follows and the animation returns to idle at tick 44.

![Side and front, ticks 0, 23, 26, 30, 36 and 44](coil.jpg)

Run `python tools/blender/dragon_breath.py /tmp/coil /path/to/trace.log` from the project root in a fresh process with bpy 5.3.1 and the prepared local Cobblemon JAR. It reads the rig and idle pose locally, checks the timing, exports the Bedrock clip and renders both views. Only the animation deltas ship.
