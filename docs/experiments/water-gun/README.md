# Water Gun

In the baseline the moving water is a string of dots, particularly hard to see against stone at night. A field order now adds a core with two traveling crests. It starts narrow and thickens on the way to the target. The stream breaks away from the mouth as the shot ends.

## Study

![Side and front silhouettes of the stream](blender.jpg)

This original water study was rendered through MCP for Blender in Blender 5.3.1. Read each row from left to right at ticks 3, 7, 10, 13 and 17 after release. Run `blender -b -P tools/blender/water_gun.py` in a fresh process to reproduce the frames in `/tmp`.

Cobblemon still supplies the body movement, audio, fine spray and target foam. The pinned Water Gun action starts releasing at tick 24 and reaches contact at 31. A short server cue renews the stream every two ticks while the action is live, for at most ten updates per viewer. The client reads the current mouth locator on every draw and clips the line against terrain. A block hit reuses Hydro Pump's existing splash and drying overlay. A mob keeps its own target effect. No water blocks are placed.

## Real client

Run `python3 tools/watergun/film.py` from the repository root after an assemble. For the baseline, build the mod from `b44b7fba79b5f2810a1fba2ffbcd755e75fbb548` and use the same film script. The script specializes the existing Hydro Pump camera in a disposable build directory. It presses the order key in three new scenes and checks the log for contact.

Each pair of rows shows the ground by day and the wall at night, respectively. The bottom row shows a husk at dusk. The worlds have different scenery outside the camera rig. These are automated captures. Sound not heard.

### Before

![Water Gun before](before.jpg)

### After

![Water Gun after](after.jpg)

### Surface lifetime

![The mark after impact, fading and gone](drying.jpg)

Frames 82, 110 and 134 of the daytime and night casts. The mark follows solid block faces and expires without editing the world.
