# Rock Slide

The original order showed dirt chips or a flashing target well before the first visible rocks came down. The new foreground fall starts ten ticks before contact. A large stone accelerates into the target, then four smaller ones follow at offsets of 4, 8, 13 and 18 ticks. Cobblemon's shower continues behind them.

## Timing

![Two views of the fall and rebound](blender.jpg)

The disposable client reported `official start move=rockslide impact=21 end=58 target=true` with Cobblemon 1.8.4. The Blender 5.3.1 study shows ticks 15, 19, 21, 25, 32 and 49 from the front and side. Run `blender -b -P tools/blender/rock_slide.py` in a new process to reproduce the images in `/tmp`. The study covers the rocks only. This change retains the installed body animation. The requested custom crouch, stomp, lift and slam remain outstanding.

Only a confirmed contact starts the bounce, camera movement and expanding dust. Rocks query terrain on the client and leave no entities or blocks. The pieces settle and fade by 72 ticks after contact. Steep overhangs and moving terrain can clip the geometry. The underside of a ceiling gets dust only.

## Automated game captures

Run `python3 tools/lab.py prepare`, `./gradlew assemble` and `python3 tools/rockslide/film.py`. The script uses the existing disposable Hydro camera, presses G and verifies three contacts and a fourth order canceled with Backspace during charge. To compare with main, run the same film script against a build of `d39cdf3ce0055eff27f5fc92d1efed8a983a9a4d`.

Read across each row. The scenes are daylight grass, stone bricks at night, a husk at dusk and cancellation in daylight. Separate worlds have different backgrounds. Sound not heard.

### Before

![Original timing and particles](before.jpg)

### After

![Leading stones and the burst of dust](after.jpg)

### Settling

![Rubble fading on grass and at the base of a wall](settling.jpg)
