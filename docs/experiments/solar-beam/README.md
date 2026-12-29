# Solar Beam in the field

Equip Solar Beam on the active partner. Aim at a surface or a hostile monster and select the move on the wheel or enter `/companions order usa raio solar`. Use `/companions stop` to interrupt. The default key binding is unchanged.

## Before and after

The same text order on base b44b7fb (left) and with this change (right), capture 28. The base had no field action for this move. These were separate runs in disposable worlds, with slightly different camera framing.

![Daylight ground target before and after](comparison.jpg)

## Real game

The rows show grass at midday, a stone brick wall at midnight and a stationary husk at dusk. Read each row from left to right at capture numbers 19, 25, 28, 32, 44 and 64. The last two columns show the diminishing surface mark. No blocks are placed. The husk gets a burst without a floating mark.

![Charge, launch, impact, sustained beam and fade](sequence.jpg)

The local client probe used the existing FlameProbe scene loop with a level 65 partner, Solar Beam equipped, 10 ticks per second and the text order at scene tick 58. Capture 1 starts at tick 61. The three contacts each occurred once at action age 29. The server reported two block dry runs and one hostile hit (19.4 damage). A fourth run sent the stop command at scene tick 70. It ended at age 12 with no contact. The trace confirmed clip attachment at age 1 in all four scenes.

## Movement

Run `python tools/blender/solar_beam.py /tmp/solar` with Blender's bpy 5.3.1. The original mechanical stand shows side and front poses at ticks 0, 20, 22, 26, 34 and 48. The body leans back to gather light, lunges at release and recoils through first contact. The upper collector and extremities follow late. The exporter writes an additive clip. Each model uses the channels it has, so the silhouette varies. These previews demonstrate the timing, not the fit of every model.

![Blender motion study](motion.jpg)

The effect samples the live flower, special or mouth locator with an eye-position fallback. It uses Cobblemon's puff sprite, the existing painter and local light system. After the first capture I replaced the ember-like spray with lime, lemon and white flecks, lit the beam path and kept the surface mark fading past a completed recovery. The sounds use Minecraft events. Sound was not heard.
