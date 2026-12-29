# Shadow Ball in the field

Select **Shadow Ball**, aim at a block or hostile monster and press **G**. The dark center grows in front of the partner. On release it swings across the line of flight, trailing purple fragments. On contact the fragments fold back in. On a solid face the last flecks of shadow shrink away. **Backspace** during charge cancels the shot.

## Before and after

Left is the unmodified mod at `bd260e0`. Right is this change. The same film ran with each JAR in separate disposable worlds. The rows compare shots at grass in daylight, a brick wall at night and a husk in daylight.

![Original and revised Shadow Ball](comparison.jpg)

## Gengar's body

![Gengar gathers the ball between its hands, leans back with it and hurls it](body.jpg)

Gengar closes both arms around the ball, strains and leans back as it swells, then lunges with its mouth open. The clip is made in Blender by `tools/blender/gengar_shadowball.py` and plays on top of the idle pose. Other species keep Cobblemon's own attack pose. The older sheets below were filmed before this clip.

## Timing

Read each row from left to right. The last row shows the canceled cast. The bright core disappears while the original charge particles finish fading.

![Charging, flying, hitting and fading](sequence.jpg)

The first version dipped below the grass on shallow shots. The core now keeps one radius of clearance from a solid face. A ragged trail joins it to the slower original particles.

The server logs contact at cast tick 40 in the pinned timeline. The order can take a different number of ticks to turn the partner first. The camera records one image per tick, so the frame numbers differ between runs.

The effect uses the installed particle clips and sound events. A new pixel core and fragments follow the current locator during charge. The launch point stays fixed once the ball leaves. Only the server contact signal starts the collapse. The surface flecks are client drawings and last at most 48 ticks. A hit in midair has no surface mark.

## Reproduce

Run `python3 tools/shadowball/film.py` after the build. It uses the flame camera in a disposable client, sets the starting position once just before the key press and leaves turning and casting to the game. It also cancels a fourth cast with Backspace. The output lists the screenshots directory. The original Cobblemon particles already emitted during charge can finish fading after cancellation.

Use `python tools/blender/shadow_ball.py -- /tmp/shadow` with bpy 5.3.1 for the original volume and timing study. It renders side and front views at nine points in the cast. No game models are needed.

![Side and front study of the original effect](study.jpg)
