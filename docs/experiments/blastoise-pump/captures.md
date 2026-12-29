# Hydro Pump on Blastoise

Equip Hydro Pump and aim at a surface or a hostile mob. The capture used `/companions order usa hydropump` in a disposable Minecraft 1.21.1 client with Cobblemon 1.8.4.

![Daytime cast before and after, six ticks after the contact packet](comparison.jpg)

Left shows main at 80802e6. Right shows the revised cast. The first run showed the splash before the old stream reached it. The new jets start at tick 25 and converge on the server contact at tick 31. Only Blastoise's field cast replaces the two native source emitters. The target effects, audio, damage rules and HydroSpray surface response stay in place.

![Barrels charging, firing, losing pressure and dripping](barrels.jpg)

The two origins come from the animated cannon1 and cannon2 locators. Each ray stops at its first obstruction. After cutoff the water already in flight travels on, while drops fall independently from the tips.

![Cropped side view of the falling drops](drips.jpg)

![Water Gun control with its single stream](watergun.jpg)

![Ground, oblique view, night wall, husk, cancellation](sequence.jpg)

Rows show a daytime ground cast, a view facing the barrels, a brick wall at midnight, a stationary husk at dusk and a canceled charge. The local FlameProbe adaptation equipped a level 65 Blastoise, slowed the client to 14 ticks per second and logged the charge and contact packets. The last row used `/companions stop` 15 ticks after charge began.

![Splash, wet face, drying and clean bricks](wet.jpg)

The wall frames are 5, 25, 53 and 76 ticks after the contact packet. The mark is drawn on the surface only.

![Side and front poses at ticks 0, 9, 24, 31, 39, 48 and 56](poses.jpg)

## Rebuild the animation

After preparing the local JAR, capture a trace with `-Dcompanions.trace=true`. The reference line was `official start move=hydropump impact=31 end=56 target=true`. In a fresh Python environment with bpy 5.3.1 run the following from the project root.

```sh
python tools/hydropump/blastoise_pump.py /tmp/pump-poses /path/to/latest.log
```

The source imports the shared Blender tools, reads the rig and ground idle locally and exports only the additive motion. The shoulders and torso take the recoil while the feet stay planted. All 14 animated bones return to neutral.
